package com.ghostesp.painel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList

enum class LineType { SENT, RECEIVED, SYSTEM }

data class ConsoleLine(val text: String, val type: LineType)

enum class ConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * Estado observável da consola e da ligação, partilhado entre a UI e o
 * controlador série. Todas as alterações devem ser feitas na thread principal.
 */
class ConsoleState {
    val lines = mutableListOf<ConsoleLine>().toMutableStateList()

    var status by mutableStateOf(ConnectionStatus.DISCONNECTED)
    var deviceName by mutableStateOf<String?>(null)

    private val maxLines = 2000
    private var rxPending = StringBuilder()

    fun addSent(text: String) = add(ConsoleLine(text, LineType.SENT))

    fun addSystem(text: String) = add(ConsoleLine(text, LineType.SYSTEM))

    /** Junta texto recebido, separando por linhas e mantendo linhas parciais. */
    fun addReceived(chunk: String) {
        rxPending.append(chunk.replace("\r", ""))
        var idx = rxPending.indexOf("\n")
        while (idx >= 0) {
            val line = rxPending.substring(0, idx)
            add(ConsoleLine(line, LineType.RECEIVED))
            rxPending.delete(0, idx + 1)
            idx = rxPending.indexOf("\n")
        }
    }

    /** Despeja qualquer linha recebida ainda sem fim de linha (ex.: um prompt). */
    fun flushReceived() {
        if (rxPending.isNotEmpty()) {
            add(ConsoleLine(rxPending.toString(), LineType.RECEIVED))
            rxPending = StringBuilder()
        }
    }

    fun clear() {
        lines.clear()
        rxPending = StringBuilder()
    }

    private fun add(line: ConsoleLine) {
        lines.add(line)
        if (lines.size > maxLines) {
            lines.removeAll(lines.take(lines.size - maxLines))
        }
    }
}
