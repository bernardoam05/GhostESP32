package com.ghostesp.painel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList

enum class LineType { SENT, RECEIVED, SYSTEM }

data class ConsoleLine(val text: String, val type: LineType)

enum class ConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED }

/** Uma rede WiFi encontrada, extraída do output de `list -a` / `scanap`. */
data class ApEntry(
    val index: Int,
    val ssid: String,
    val bssid: String = "",
    val rssi: Int? = null,
    val channel: Int? = null,
)

/**
 * Estado observável da consola, da ligação e dos dados extraídos do output
 * (redes encontradas, placa detetada). Alterações sempre na thread principal.
 */
class ConsoleState {
    val lines = mutableListOf<ConsoleLine>().toMutableStateList()

    var status by mutableStateOf(ConnectionStatus.DISCONNECTED)
    var deviceName by mutableStateOf<String?>(null)

    // Deteção da placa (via identify / chipinfo).
    var boardConfirmed by mutableStateOf(false)
    var boardModel by mutableStateOf<String?>(null)

    // RAM livre reportada pela placa (status / avisos do firmware), em bytes.
    var freeHeap by mutableStateOf<Int?>(null)

    // Redes encontradas e rede selecionada (índice do firmware).
    val aps = mutableStateListOf<ApEntry>()
    var selectedAp by mutableStateOf<Int?>(null)
    var scanning by mutableStateOf(false)

    // Histórico de comandos enviados e favoritos (persistidos).
    val history = mutableStateListOf<String>()
    val favorites = mutableStateListOf<String>()
    var persistHistory: ((List<String>) -> Unit)? = null
    var persistFavorites: ((List<String>) -> Unit)? = null
    private val historyDenylist = setOf("identify", "version", "status")
    private val maxHistory = 20

    private val maxLines = 2000
    private var rxPending = StringBuilder()
    private var inChipInfo = false
    private var cursor = -1

    fun addSent(text: String) = add(ConsoleLine(text, LineType.SENT))

    fun addSystem(text: String) = add(ConsoleLine(text, LineType.SYSTEM))

    /** Junta texto recebido, separando por linhas e mantendo linhas parciais. */
    fun addReceived(chunk: String) {
        rxPending.append(chunk.replace(reAnsi, "").replace("\r", ""))
        var idx = rxPending.indexOf("\n")
        while (idx >= 0) {
            val line = rxPending.substring(0, idx)
            add(ConsoleLine(line, LineType.RECEIVED))
            parse(line)
            rxPending.delete(0, idx + 1)
            idx = rxPending.indexOf("\n")
        }
    }

    /** Despeja qualquer linha recebida ainda sem fim de linha (ex.: um prompt). */
    fun flushReceived() {
        if (rxPending.isNotEmpty()) {
            val line = rxPending.toString()
            add(ConsoleLine(line, LineType.RECEIVED))
            parse(line)
            rxPending = StringBuilder()
        }
    }

    fun clear() {
        lines.clear()
        rxPending = StringBuilder()
    }

    fun clearAps() {
        aps.clear()
        selectedAp = null
        cursor = -1
    }

    // ------------------------------------------------------- histórico/favoritos

    /** Carrega os valores guardados ao arrancar. */
    fun primePrefs(hist: List<String>, favs: List<String>) {
        history.clear(); history.addAll(hist)
        favorites.clear(); favorites.addAll(favs)
    }

    /** Regista um comando enviado (mais recente primeiro, sem repetir). */
    fun addHistory(command: String) {
        val c = command.trim()
        if (c.isEmpty() || c in historyDenylist) return
        history.remove(c)
        history.add(0, c)
        while (history.size > maxHistory) history.removeAt(history.size - 1)
        persistHistory?.invoke(history.toList())
    }

    fun clearHistory() {
        history.clear()
        persistHistory?.invoke(emptyList())
    }

    fun toggleFavorite(command: String) {
        val c = command.trim()
        if (c.isEmpty()) return
        if (!favorites.remove(c)) favorites.add(c)
        persistFavorites?.invoke(favorites.toList())
    }

    private fun add(line: ConsoleLine) {
        lines.add(line)
        if (lines.size > maxLines) {
            lines.removeAll(lines.take(lines.size - maxLines))
        }
    }

    // ------------------------------------------------------------- parsing

    private val reAnsi = Regex("""\u001B\[[0-9;?]*[ -/]*[@-~]""")
    private val reVersion = Regex("""^GhostESP\s+v\S+""", RegexOption.IGNORE_CASE)
    private val reHeap = Regex("""heap:\s*(\d+)\s*bytes free""", RegexOption.IGNORE_CASE)
    private val reRamWarn = Regex("""free RAM available\s*\((\d+)\s*bytes\)""", RegexOption.IGNORE_CASE)
    private val reHeader = Regex("""^\[(\d+)]\s+SSID:\s*(.*)$""")
    private val reBssidIn = Regex("""BSSID:\s*([0-9A-Fa-f:]{17})""")
    private val reBssid = Regex("""^BSSID:\s*([0-9A-Fa-f:]{17})""")
    private val reRssi = Regex("""^RSSI:\s*(-?\d+)""")
    private val reChannel = Regex("""^Channel:\s*(\d+)""")
    private val reRow = Regex("""^(.+?):\s*(.+)$""")

    /** Extrai redes e info da placa a partir de cada linha recebida. */
    private fun parse(raw: String) {
        val t = raw.trim()
        if (t.isEmpty()) return

        // Deteção da placa.
        if (t == "GHOSTESP_OK") {
            boardConfirmed = true
            return
        }
        if (reVersion.containsMatchIn(t)) {
            boardModel = t
            return
        }
        reHeap.find(t)?.let { freeHeap = it.groupValues[1].toIntOrNull(); return }
        reRamWarn.find(t)?.let { freeHeap = it.groupValues[1].toIntOrNull(); return }
        if (t == "[CHIPINFO_START]") {
            inChipInfo = true
            return
        }
        if (t == "[CHIPINFO_END]") {
            inChipInfo = false
            return
        }
        if (inChipInfo) {
            reRow.find(t)?.let { m ->
                val value = m.groupValues[2].trim()
                if (value.contains("ESP32", ignoreCase = true)) boardModel = value
            }
            return
        }

        // Cabeçalho de rede: "[idx] SSID: nome," (list -a, multi-linha)
        // ou "[idx] SSID: nome, BSSID: AA:.." (scanap, uma linha).
        reHeader.find(t)?.let { m ->
            val idx = m.groupValues[1].toIntOrNull() ?: return
            val rest = m.groupValues[2]
            if (idx == 0) clearAps()
            var ssid: String
            var bssid = ""
            if (rest.contains(", BSSID:")) {
                ssid = rest.substringBefore(", BSSID:")
                bssid = reBssidIn.find(rest)?.groupValues?.get(1) ?: ""
            } else {
                ssid = rest.removeSuffix(",")
            }
            ssid = ssid.trim().ifEmpty { "(oculta)" }
            aps.add(ApEntry(idx, ssid, bssid))
            cursor = aps.lastIndex
            return
        }

        // Campos indentados da rede atual (list -a).
        if (cursor in aps.indices) {
            reBssid.find(t)?.let { aps[cursor] = aps[cursor].copy(bssid = it.groupValues[1]); return }
            reRssi.find(t)?.let { aps[cursor] = aps[cursor].copy(rssi = it.groupValues[1].toInt()); return }
            reChannel.find(t)?.let { aps[cursor] = aps[cursor].copy(channel = it.groupValues[1].toInt()); return }
        }
    }
}
