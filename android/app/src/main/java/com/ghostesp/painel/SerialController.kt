package com.ghostesp.painel

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.hoho.android.usbserial.driver.CdcAcmSerialDriver
import com.hoho.android.usbserial.driver.ProbeTable
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Trata de toda a ligação USB-série ao ESP32-C3 com o firmware Ghost ESP:
 * deteção da placa, pedido de permissão, abertura da porta, leitura numa thread
 * e escrita de comandos.
 */
class SerialController(
    private val context: Context,
    private val state: ConsoleState,
) : SerialInputOutputManager.Listener {

    companion object {
        private const val ACTION_USB_PERMISSION = "com.ghostesp.painel.USB_PERMISSION"
        private const val WRITE_TIMEOUT_MS = 2000

        // ESP32-C3 USB nativo (CDC-ACM).
        private const val VID_ESPRESSIF = 0x303a
        private const val PID_ESP32C3_A = 0x1001
        private const val PID_ESP32C3_B = 0x1000
    }

    private val main = Handler(Looper.getMainLooper())
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager

    private var port: UsbSerialPort? = null
    private var ioManager: SerialInputOutputManager? = null
    private var writeExecutor: ExecutorService? = null

    private var baudRate: Int = 115200

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val device = intent.getUsbDevice()
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        openDevice(device)
                    } else {
                        post { state.addSystem("Permissão USB recusada.") }
                        setStatus(ConnectionStatus.DISCONNECTED)
                    }
                }

                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    post { state.addSystem("Placa ligada ao cabo USB.") }
                    if (state.status == ConnectionStatus.DISCONNECTED) connect()
                }

                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = intent.getUsbDevice()
                    if (device == null || device == port?.driver?.device) {
                        post { state.addSystem("Placa desligada do cabo USB.") }
                        disconnect()
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ ciclo de vida

    fun register() {
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(usbReceiver, filter)
        }
    }

    fun unregister() {
        runCatching { context.unregisterReceiver(usbReceiver) }
        disconnect()
    }

    // ------------------------------------------------------------------ ligação

    fun setBaud(baud: Int) {
        baudRate = baud
    }

    /** Procura a placa, pede permissão se preciso e abre a ligação. */
    fun connect() {
        if (state.status != ConnectionStatus.DISCONNECTED) return

        val driver = findDriver()
        if (driver == null) {
            state.addSystem("Nenhuma placa encontrada. Liga o ESP32-C3 por USB-C.")
            return
        }

        setStatus(ConnectionStatus.CONNECTING)
        val device = driver.device
        if (usbManager.hasPermission(device)) {
            openDevice(device)
        } else {
            state.addSystem("A pedir permissão USB…")
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
            val pi = PendingIntent.getBroadcast(context, 0, intent, flags)
            usbManager.requestPermission(device, pi)
        }
    }

    fun disconnect() {
        ioManager?.listener = null
        ioManager?.stop()
        ioManager = null
        writeExecutor?.shutdownNow()
        writeExecutor = null
        runCatching { port?.close() }
        port = null
        setStatus(ConnectionStatus.DISCONNECTED)
        post {
            state.deviceName = null
            state.boardConfirmed = false
            state.boardModel = null
            state.freeHeap = null
            state.scanning = false
            state.clearAps()
        }
    }

    private fun findDriver(): UsbSerialDriver? {
        // 1) prober por omissão
        val defaultDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
        if (defaultDrivers.isNotEmpty()) return defaultDrivers.first()

        // 2) tabela própria para o ESP32-C3
        val table = ProbeTable().apply {
            addProduct(VID_ESPRESSIF, PID_ESP32C3_A, CdcAcmSerialDriver::class.java)
            addProduct(VID_ESPRESSIF, PID_ESP32C3_B, CdcAcmSerialDriver::class.java)
        }
        val customDrivers = UsbSerialProber(table).findAllDrivers(usbManager)
        return customDrivers.firstOrNull()
    }

    private fun openDevice(device: UsbDevice) {
        val driver = findDriver()?.takeIf { it.device == device }
            ?: run {
                state.addSystem("A placa deixou de estar disponível.")
                setStatus(ConnectionStatus.DISCONNECTED)
                return
            }

        val connection = usbManager.openDevice(device)
        if (connection == null) {
            state.addSystem("Não foi possível abrir a porta USB.")
            setStatus(ConnectionStatus.DISCONNECTED)
            return
        }

        val p = driver.ports.firstOrNull()
        if (p == null) {
            state.addSystem("A placa não tem portas série.")
            setStatus(ConnectionStatus.DISCONNECTED)
            return
        }

        try {
            p.open(connection)
            p.setParameters(baudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            runCatching { p.dtr = true }
            runCatching { p.rts = true }
        } catch (e: Exception) {
            runCatching { p.close() }
            state.addSystem("Erro ao abrir a porta: ${e.message}")
            setStatus(ConnectionStatus.DISCONNECTED)
            return
        }

        port = p
        writeExecutor = Executors.newSingleThreadExecutor()
        ioManager = SerialInputOutputManager(p, this).also { it.start() }

        setStatus(ConnectionStatus.CONNECTED)
        post {
            state.deviceName = device.productName ?: "ESP32-C3"
            state.addSystem("Ligado a ${state.deviceName} · $baudRate baud.")
        }

        // Deteta a placa automaticamente pouco depois de ligar.
        main.postDelayed({ send("identify") }, 700)
        main.postDelayed({ send("version") }, 1400)
        main.postDelayed({ send("status") }, 2100)
    }

    // ------------------------------------------------------------------ automação

    /** Corre uma sequência de comandos com temporização (macros). */
    fun runSequence(steps: List<MacroStep>) {
        if (state.status != ConnectionStatus.CONNECTED) {
            state.addSystem("Não ligado. Carrega em Ligar primeiro.")
            return
        }
        var acc = 0L
        for (step in steps) {
            val cmd = step.command
            main.postDelayed({ send(cmd) }, acc)
            acc += step.delayMsAfter
        }
    }

    /** Procura redes e preenche a lista tocável (scanap → stopscan → list -a). */
    fun scanNetworks() {
        if (state.status != ConnectionStatus.CONNECTED) {
            state.addSystem("Não ligado. Carrega em Ligar primeiro.")
            return
        }
        state.clearAps()
        state.scanning = true
        runSequence(GhostEspCommands.scanSteps)
        // Termina o indicador de scan um pouco depois do list -a.
        main.postDelayed({ state.scanning = false }, 7200)
    }

    /** Seleciona uma rede pelo índice do firmware (select -a N). */
    fun selectAp(index: Int) {
        send("select -a $index")
        post { state.selectedAp = index }
    }

    // ------------------------------------------------------------------ escrita

    /** Envia um comando já formado, acrescentando "\r\n". */
    fun send(command: String) {
        val p = port
        if (p == null || state.status != ConnectionStatus.CONNECTED) {
            state.addSystem("Não ligado. Carrega em Ligar primeiro.")
            return
        }
        state.addSent(command)
        state.addHistory(command)
        val payload = (command + "\r\n").toByteArray(Charsets.UTF_8)
        writeExecutor?.execute {
            try {
                p.write(payload, WRITE_TIMEOUT_MS)
            } catch (e: Exception) {
                post { state.addSystem("Erro ao enviar: ${e.message}") }
            }
        }
    }

    // ------------------------------------------------------------------ leitura

    private val flushRunnable = Runnable { state.flushReceived() }

    override fun onNewData(data: ByteArray) {
        val text = String(data, Charsets.UTF_8)
        post {
            state.addReceived(text)
            // Só despeja a linha parcial (ex.: um prompt) após um curto silêncio;
            // assim não parte linhas/tokens que chegam em vários pacotes USB.
            main.removeCallbacks(flushRunnable)
            main.postDelayed(flushRunnable, 180)
        }
    }

    override fun onRunError(e: Exception) {
        post {
            state.addSystem("Ligação perdida: ${e.message}")
            disconnect()
        }
    }

    // ------------------------------------------------------------------ util

    private fun setStatus(s: ConnectionStatus) = post { state.status = s }

    private fun post(block: () -> Unit) = main.post(block)

    private fun Intent.getUsbDevice(): UsbDevice? {
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }
}
