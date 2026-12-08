package com.ghostesp.painel

/**
 * Um comando do Ghost ESP apresentado na lista.
 *
 * @param label     Nome/rótulo mostrado ao utilizador.
 * @param command   O comando-base enviado à placa.
 * @param help      Explicação curta em português.
 * @param argHint   Se não for nulo, mostra um campo de input com esta dica;
 *                  o valor escrito é acrescentado ao comando (base + " " + arg).
 */
data class CommandSpec(
    val label: String,
    val command: String,
    val help: String,
    val argHint: String? = null,
) {
    val needsArg: Boolean get() = argHint != null

    /** Comando final a enviar, juntando o argumento quando existe. */
    fun build(arg: String): String {
        val a = arg.trim()
        return if (needsArg && a.isNotEmpty()) "$command $a" else command
    }
}

/**
 * Categoria de comandos.
 *
 * @param note     Aviso curto (ex.: "só autorizados").
 * @param danger   Se verdadeiro, desenha-se em cor de aviso.
 * @param requires Se não for nulo, a categoria está indisponível neste hardware
 *                 (texto explicativo) e os botões ficam desativados.
 */
data class CommandCategory(
    val title: String,
    val commands: List<CommandSpec>,
    val note: String? = null,
    val danger: Boolean = false,
    val requires: String? = null,
)

/** Um passo de uma macro: comando + espera (ms) antes do passo seguinte. */
data class MacroStep(val command: String, val delayMsAfter: Long = 500)

/** Uma sequência de comandos de 1 toque. */
data class MacroSpec(
    val label: String,
    val help: String,
    val steps: List<MacroStep>,
    val danger: Boolean = false,
    val needsSelection: Boolean = false,
)

object GhostEspCommands {

    val bauds: List<Int> = listOf(115200, 921600, 460800, 230400)

    /**
     * Sequência de scan que alimenta a lista de redes tocável.
     * O próprio `scanap` imprime a lista ao fim de ~5s; NÃO se usa `stopscan`
     * nem `list -a` depois, porque `stopscan` apaga os resultados do scan.
     */
    val scanSteps: List<MacroStep> = listOf(
        MacroStep("scanap", 0),
    )

    val categories: List<CommandCategory> = listOf(
        CommandCategory(
            title = "Básicos",
            commands = listOf(
                CommandSpec("help", "help", "Lista todos os comandos da tua versão. Começa por aqui."),
                CommandSpec("stop", "stop", "Pára TUDO: scans, ataques, capturas e tarefas de fundo."),
                CommandSpec("stopscan", "stopscan", "Pára só o scan de redes em curso."),
                CommandSpec("reboot", "reboot", "Reinicia a placa."),
                CommandSpec("version", "version", "Mostra o nome e a versão do firmware."),
                CommandSpec("chipinfo", "chipinfo", "Mostra o modelo do chip e as funcionalidades ativas."),
                CommandSpec("status", "status", "Resumo do sistema: uptime, memória, WiFi, SD, portal."),
                CommandSpec("identify", "identify", "Confirma que é Ghost ESP (responde GHOSTESP_OK)."),
            ),
        ),
        CommandCategory(
            title = "Rede e ligação",
            commands = listOf(
                CommandSpec("wifistatus", "wifistatus", "Estado da ligação WiFi: SSID, sinal, IP, rede guardada."),
                CommandSpec("connect", "connect", "Liga a placa a uma rede WiFi tua.", argHint = "nome senha"),
                CommandSpec("disconnect", "disconnect", "Desliga a placa da rede WiFi."),
                CommandSpec("ifconfig", "ifconfig", "Mostra IP, máscara, gateway e MAC das interfaces."),
                CommandSpec("ping", "ping", "Envia pings a um host (1-20).", argHint = "host [nº]"),
                CommandSpec("scanlocal", "scanlocal", "Procura aparelhos na tua rede local (precisa de estar ligado)."),
                CommandSpec("scanports", "scanports", "Faz scan de portas a um IP.", argHint = "ip"),
                CommandSpec("webuiap", "webuiap", "Restringe a WebUI aos clientes do AP da placa.", argHint = "on|off"),
                CommandSpec("webauth", "webauth", "Exige login na WebUI.", argHint = "on|off"),
            ),
        ),
        CommandCategory(
            title = "Procurar WiFi",
            commands = listOf(
                CommandSpec("scanap", "scanap", "Procura redes WiFi à volta (só 2,4 GHz)."),
                CommandSpec("scansta", "scansta", "Procura dispositivos ligados às redes."),
                CommandSpec("scanall", "scanall", "Scan completo: redes + dispositivos, com resumo."),
                CommandSpec("list -a", "list -a", "Mostra as redes encontradas."),
                CommandSpec("list -s", "list -s", "Mostra os dispositivos encontrados."),
                CommandSpec("select -a", "select -a", "Escolhe uma rede da lista pelo número.", argHint = "número"),
                CommandSpec("wpa3check", "wpa3check", "Verifica WPA3/PMF da rede selecionada (ou de todas)."),
                CommandSpec("trackap", "trackap", "Segue o sinal (RSSI) da rede selecionada em tempo real."),
                CommandSpec("tracksta", "tracksta", "Segue o sinal (RSSI) do dispositivo selecionado."),
            ),
        ),
        CommandCategory(
            title = "Bluetooth",
            commands = listOf(
                CommandSpec("blescan", "blescan", "Procura aparelhos Bluetooth. Pára com 'blescan -s' ou stop."),
                CommandSpec("blescan -s", "blescan -s", "Pára o scan Bluetooth."),
                CommandSpec("bledetect", "bledetect", "Deteta trackers e skimmers (AirTags, Flippers, Tiles...)."),
                CommandSpec("bledetect -l", "bledetect -l", "Lista o que o bledetect encontrou."),
                CommandSpec("listairtags", "listairtags", "Procura AirTags por perto."),
            ),
        ),
        CommandCategory(
            title = "Ataques WiFi",
            note = "só autorizados",
            danger = true,
            commands = listOf(
                CommandSpec("attack -d", "attack -d", "Deauth: expulsa aparelhos da rede selecionada. Só em redes tuas."),
                CommandSpec("attack -c", "attack -c", "CSA: força os clientes a mudar de canal, desligando-os."),
                CommandSpec("attack -a", "attack -a", "Authentication flood: enche o AP de pedidos de autenticação."),
                CommandSpec("attack -p", "attack -p", "Probe flood: difunde pedidos de probe forjados."),
                CommandSpec("attack -e", "attack -e", "EAPOL logoff: desassocia clientes via EAPOL."),
                CommandSpec("attack -hsd", "attack -hsd", "Deauth + captura de handshake (handshake precisa de SD)."),
                CommandSpec("beaconspam -r", "beaconspam -r", "Cria redes WiFi falsas com nomes aleatórios."),
                CommandSpec("beaconspam -rr", "beaconspam -rr", "Igual, em modo rickroll."),
                CommandSpec("karma start", "karma start", "Responde aos probes dos clientes com SSIDs."),
                CommandSpec("pineap -s", "pineap -s", "Pára a deteção de WiFi Pineapple."),
                CommandSpec("pineap", "pineap", "Deteta beacons de WiFi Pineapple à volta."),
            ),
        ),
        CommandCategory(
            title = "Ataques Bluetooth",
            note = "só autorizados",
            danger = true,
            commands = listOf(
                CommandSpec("blespam -apple", "blespam -apple", "Spam de popups de emparelhamento Apple."),
                CommandSpec("blespam -google", "blespam -google", "Spam de Google Fast Pair."),
                CommandSpec("blespam -samsung", "blespam -samsung", "Spam de emparelhamento Samsung."),
                CommandSpec("blespam -random", "blespam -random", "Spam BLE aleatório."),
                CommandSpec("blespam -s", "blespam -s", "Pára o spam Bluetooth."),
                CommandSpec("spoofairtag", "spoofairtag", "Finge ser um AirTag (pára com stopspoof)."),
                CommandSpec("stopspoof", "stopspoof", "Pára o spoofing de AirTag."),
            ),
        ),
        CommandCategory(
            title = "Portais e DNS",
            note = "só testes autorizados",
            danger = true,
            commands = listOf(
                CommandSpec("startportal", "startportal default", "Cria um portal falso (evil portal) com o portal interno.", argHint = "nome do AP"),
                CommandSpec("stopportal", "stopportal", "Desliga o portal ativo."),
                CommandSpec("listportals", "listportals", "Lista os portais na flash ou no SD."),
                CommandSpec("sinkhole start", "sinkhole start", "Arranca o DNS sinkhole (bloqueia domínios)."),
                CommandSpec("sinkhole status", "sinkhole status", "Estado e estatísticas do sinkhole."),
                CommandSpec("sinkhole stop", "sinkhole stop", "Pára o DNS sinkhole."),
            ),
        ),
        CommandCategory(
            title = "Captura de pacotes",
            requires = "Precisa de cartão SD — o ESP32-C3 Super Mini não tem, por isso estes comandos não gravam nada.",
            commands = listOf(
                CommandSpec("capture -eapol", "capture -eapol", "Grava handshakes WPA (EAPOL)."),
                CommandSpec("capture -raw", "capture -raw", "Grava todo o tráfego em bruto."),
                CommandSpec("capture -wps", "capture -wps", "Grava tráfego WPS."),
                CommandSpec("capture -pwn", "capture -pwn", "Grava pacotes estilo pwnagotchi."),
                CommandSpec("capture -stop", "capture -stop", "Termina a captura."),
            ),
        ),
        CommandCategory(
            title = "IR · SubGHz · NFC · LoRa · BadUSB · Câmara",
            requires = "Precisa de hardware extra (emissor IR, CC1101, PN532, SX1262, etc.) que o ESP32-C3 Super Mini não tem. Indisponível nesta placa.",
            commands = emptyList(),
        ),
    )

    val macros: List<MacroSpec> = listOf(
        MacroSpec(
            label = "Parar tudo",
            help = "Envia 'stop': pára scans, ataques, capturas e spam.",
            steps = listOf(MacroStep("stop")),
        ),
        MacroSpec(
            label = "Scan BLE 12s",
            help = "Procura Bluetooth durante 12 segundos e pára sozinho.",
            steps = listOf(MacroStep("blescan", 12000), MacroStep("blescan -s")),
        ),
        MacroSpec(
            label = "Deauth da selecionada",
            help = "Faz deauth à rede escolhida. Seleciona uma rede primeiro (stop apagaria a seleção).",
            steps = listOf(MacroStep("attack -d")),
            danger = true,
            needsSelection = true,
        ),
        MacroSpec(
            label = "Rede falsa (rickroll)",
            help = "Arranca beaconspam rickroll. Pára com 'Parar tudo'.",
            steps = listOf(MacroStep("beaconspam -rr")),
            danger = true,
        ),
    )
}
