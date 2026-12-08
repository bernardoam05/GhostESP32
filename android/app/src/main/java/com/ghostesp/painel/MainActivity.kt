package com.ghostesp.painel

import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ghostesp.painel.ui.ConsoleScreen
import com.ghostesp.painel.ui.PainelTheme

class MainActivity : ComponentActivity() {

    private val state = ConsoleState()
    private lateinit var controller: SerialController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = SerialController(this, state)
        controller.register()

        val store = Store(this)
        state.primePrefs(store.loadHistory(), store.loadFavorites())
        state.persistHistory = { store.saveHistory(it) }
        state.persistFavorites = { store.saveFavorites(it) }

        setContent {
            PainelTheme {
                var baud by remember { mutableIntStateOf(115200) }
                ConsoleScreen(
                    state = state,
                    baud = baud,
                    onBaudChange = {
                        baud = it
                        controller.setBaud(it)
                    },
                    onConnectToggle = {
                        if (state.status == ConnectionStatus.CONNECTED) {
                            controller.disconnect()
                        } else {
                            controller.connect()
                        }
                    },
                    onSend = { controller.send(it) },
                    onClear = { state.clear() },
                    onScan = { controller.scanNetworks() },
                    onSelectAp = { controller.selectAp(it) },
                    onRunMacro = { controller.runSequence(it) },
                )
            }
        }

        maybeAutoConnect(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        maybeAutoConnect(intent)
    }

    /** Se a app foi aberta por ligação da placa, liga automaticamente. */
    private fun maybeAutoConnect(intent: Intent?) {
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            controller.connect()
        }
    }

    override fun onDestroy() {
        controller.unregister()
        super.onDestroy()
    }
}
