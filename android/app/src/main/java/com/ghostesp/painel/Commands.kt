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
 * @param note    Aviso curto associado (ex.: "só autorizados").
 * @param danger  Se verdadeiro, a categoria é desenhada em cor de aviso.
 */
data class CommandCategory(
    val title: String,
    val commands: List<CommandSpec>,
    val note: String? = null,
    val danger: Boolean = false,
)

object GhostEspCommands {
    val categories: List<CommandCategory> = listOf(
        CommandCategory(
            title = "Básicos",
            commands = listOf(
                CommandSpec("help", "help", "Lista todos os comandos da tua versão. Começa por aqui."),
                CommandSpec("stopscan", "stopscan", "Pára scans, ataques ou capturas em curso."),
                CommandSpec("reboot", "reboot", "Reinicia a placa."),
            ),
        ),
        CommandCategory(
            title = "Procurar WiFi",
            commands = listOf(
                CommandSpec("scanap", "scanap", "Procura redes WiFi à volta (só 2,4 GHz)."),
                CommandSpec("scansta", "scansta", "Procura dispositivos ligados às redes."),
                CommandSpec("list -a", "list -a", "Mostra as redes encontradas."),
                CommandSpec("list -s", "list -s", "Mostra os dispositivos encontrados."),
                CommandSpec("select -a", "select -a", "Escolhe uma rede da lista pelo número.", argHint = "número"),
            ),
        ),
        CommandCategory(
            title = "Bluetooth",
            commands = listOf(
                CommandSpec("blescan", "blescan", "Procura aparelhos Bluetooth. Pára com stopscan."),
            ),
        ),
        CommandCategory(
            title = "Rede e portais",
            commands = listOf(
                CommandSpec("connect", "connect", "Liga a placa a uma rede WiFi tua.", argHint = "nome senha"),
                CommandSpec("webui", "webui", "Arranca a interface web da placa."),
            ),
        ),
        CommandCategory(
            title = "Ataques",
            note = "só autorizados",
            danger = true,
            commands = listOf(
                CommandSpec("attack -d", "attack -d", "Deauth: expulsa aparelhos da rede selecionada. Só em redes tuas."),
                CommandSpec("beaconspam -r", "beaconspam -r", "Cria redes WiFi falsas com nomes aleatórios."),
                CommandSpec("beaconspam -rr", "beaconspam -rr", "Igual, em modo rickroll."),
                CommandSpec("startportal", "startportal", "Cria um portal falso (evil portal). Só para testes autorizados.", argHint = "nome"),
            ),
        ),
        CommandCategory(
            title = "Captura",
            note = "precisa de cartão SD",
            commands = listOf(
                CommandSpec("capture -eapol", "capture -eapol", "Grava handshakes WPA. Precisa de SD."),
                CommandSpec("capture -raw", "capture -raw", "Grava todo o tráfego. Precisa de SD."),
                CommandSpec("capture -stop", "capture -stop", "Termina a captura."),
            ),
        ),
    )

    val bauds: List<Int> = listOf(115200, 921600, 460800, 230400)
}
