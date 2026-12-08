package com.ghostesp.painel.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghostesp.painel.ApEntry
import com.ghostesp.painel.BuildConfig
import com.ghostesp.painel.CommandCategory
import com.ghostesp.painel.CommandSpec
import com.ghostesp.painel.ConnectionStatus
import com.ghostesp.painel.ConsoleLine
import com.ghostesp.painel.ConsoleState
import com.ghostesp.painel.GhostEspCommands
import com.ghostesp.painel.LineType
import com.ghostesp.painel.MacroSpec
import com.ghostesp.painel.MacroStep
import com.ghostesp.painel.Updater

@Composable
fun ConsoleScreen(
    state: ConsoleState,
    baud: Int,
    onBaudChange: (Int) -> Unit,
    onConnectToggle: () -> Unit,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onScan: () -> Unit,
    onSelectAp: (Int) -> Unit,
    onRunMacro: (List<MacroStep>) -> Unit,
) {
    val connected = state.status == ConnectionStatus.CONNECTED
    var inputText by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
    ) {
        TopBar(state, baud, onBaudChange, onConnectToggle)
        Spacer(Modifier.height(8.dp))
        WarningBanner()
        Spacer(Modifier.height(8.dp))

        ConsoleToolbar(state.lines)
        Spacer(Modifier.height(4.dp))
        Console(
            lines = state.lines,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        )

        Spacer(Modifier.height(8.dp))
        CommandInput(
            value = inputText,
            onValueChange = { inputText = it },
            enabled = connected,
            onSend = { onSend(it); inputText = "" },
        )
        Spacer(Modifier.height(8.dp))
        QuickButtons(connected = connected, onSend = onSend, onClear = onClear)

        if (state.favorites.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FavoritesBar(state.favorites.toList()) { inputText = it }
        }
        if (state.history.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            HistoryBar(state.history.toList(), onPick = { inputText = it }, onClear = { state.clearHistory() })
        }

        Spacer(Modifier.height(12.dp))
        NetworksCard(state, connected, onScan, onSelectAp, onSend)

        Spacer(Modifier.height(12.dp))
        MacroBar(connected, state.selectedAp != null, onRunMacro)

        Spacer(Modifier.height(12.dp))
        CommandCatalog(
            connected = connected,
            onSend = onSend,
            isFavorite = { state.favorites.contains(it) },
            onToggleFavorite = { state.toggleFavorite(it) },
        )

        Spacer(Modifier.height(12.dp))
        UpdateCard()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun UpdateCard() {
    val context = LocalContext.current
    val updater = remember { Updater(context) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var available by remember { mutableStateOf<Updater.Info?>(null) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text("Atualizações", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                "Versão atual: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                color = TextMuted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        busy = true
                        status = "A verificar no GitHub…"
                        available = null
                        updater.check(
                            onDone = { info ->
                                busy = false
                                if (info != null && info.versionCode > BuildConfig.VERSION_CODE) {
                                    available = info
                                    status = "Nova versão: ${info.sha} (build ${info.versionCode})."
                                } else {
                                    status = "Já estás na versão mais recente."
                                }
                            },
                            onError = { busy = false; status = "Erro: $it" },
                        )
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(8.dp),
                ) { Text("Procurar atualização") }

                if (available != null) {
                    Button(
                        onClick = {
                            val info = available ?: return@Button
                            busy = true
                            updater.downloadAndInstall(
                                info,
                                onStatus = { status = it },
                                onError = { busy = false; status = it },
                            )
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF042016)),
                        shape = RoundedCornerShape(8.dp),
                    ) { Text("Atualizar", fontWeight = FontWeight.SemiBold) }
                }
            }
            if (status.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(status, color = if (status.startsWith("Erro")) Danger else TextMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TopBar(
    state: ConsoleState,
    baud: Int,
    onBaudChange: (Int) -> Unit,
    onConnectToggle: () -> Unit,
) {
    Column {
        Text(
            "Painel Ghost ESP",
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        if (state.status == ConnectionStatus.CONNECTED) {
            val base = state.boardModel ?: if (state.boardConfirmed) "Ghost ESP" else null
            if (base != null) {
                val label = if (state.boardConfirmed) "$base ✓" else base
                Text(label, color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            state.freeHeap?.let { heap ->
                val kb = heap / 1024
                val color = when {
                    heap >= 45000 -> Accent
                    heap >= 25000 -> Warn
                    else -> Danger
                }
                val suffix = if (heap < 45000) " — baixa: AP/beacon/scan podem falhar" else ""
                Text("RAM: $kb KB$suffix", color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BaudSelector(baud, onBaudChange, enabled = state.status == ConnectionStatus.DISCONNECTED)
            Spacer(Modifier.width(8.dp))
            val connected = state.status == ConnectionStatus.CONNECTED
            Button(
                onClick = onConnectToggle,
                enabled = state.status != ConnectionStatus.CONNECTING,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (connected) Danger else Accent,
                    contentColor = if (connected) Color.White else Color(0xFF042016),
                ),
            ) {
                Text(
                    when (state.status) {
                        ConnectionStatus.CONNECTED -> "Desligar"
                        ConnectionStatus.CONNECTING -> "A ligar…"
                        ConnectionStatus.DISCONNECTED -> "Ligar"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.width(12.dp))
            StatusIndicator(state.status, state.deviceName)
        }
    }
}

@Composable
private fun StatusIndicator(status: ConnectionStatus, deviceName: String?) {
    val (color, label) = when (status) {
        ConnectionStatus.CONNECTED -> Accent to (deviceName ?: "Ligado")
        ConnectionStatus.CONNECTING -> Warn to "A ligar"
        ConnectionStatus.DISCONNECTED -> TextMuted to "Desligado"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(10.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BaudSelector(baud: Int, onBaudChange: (Int) -> Unit, enabled: Boolean) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            enabled = enabled,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text("$baud baud", color = TextPrimary, fontSize = 13.sp)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            GhostEspCommands.bauds.forEach { b ->
                DropdownMenuItem(
                    text = { Text("$b baud") },
                    onClick = {
                        onBaudChange(b)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun WarningBanner() {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Color(0x33FFB454), RoundedCornerShape(8.dp))
            .border(1.dp, Warn, RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Text(
            "Usa só em redes e aparelhos teus ou com autorização.",
            color = Warn,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Texto da consola em claro, com prefixos, para copiar/partilhar. */
private fun consoleText(lines: List<ConsoleLine>): String =
    lines.joinToString("\n") { line ->
        when (line.type) {
            LineType.SENT -> "> ${line.text}"
            LineType.SYSTEM -> "• ${line.text}"
            LineType.RECEIVED -> line.text
        }
    }

@Composable
private fun ConsoleToolbar(lines: List<ConsoleLine>) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val enabled = lines.isNotEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Consola", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(
            onClick = {
                clipboard.setText(AnnotatedString(consoleText(lines)))
                Toast.makeText(context, "Consola copiada", Toast.LENGTH_SHORT).show()
            },
            enabled = enabled,
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Copiar", fontSize = 13.sp)
        }
        TextButton(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, consoleText(lines))
                }
                context.startActivity(Intent.createChooser(send, "Partilhar consola"))
            },
            enabled = enabled,
        ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Partilhar", fontSize = 13.sp)
        }
    }
}

@Composable
private fun Console(lines: List<ConsoleLine>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.size - 1)
    }
    Box(
        modifier
            .background(Color(0xFF0A0D11), RoundedCornerShape(8.dp))
            .border(1.dp, SurfaceAlt, RoundedCornerShape(8.dp))
            .padding(8.dp),
    ) {
        if (lines.isEmpty()) {
            Text(
                "A consola está vazia. Liga a placa para começar.",
                color = TextMuted,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        SelectionContainer {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(lines) { line ->
                    val color = when (line.type) {
                        LineType.SENT -> Sent
                        LineType.RECEIVED -> TextPrimary
                        LineType.SYSTEM -> Warn
                    }
                    val prefix = when (line.type) {
                        LineType.SENT -> "> "
                        LineType.SYSTEM -> "• "
                        LineType.RECEIVED -> ""
                    }
                    Text(
                        prefix + line.text,
                        color = color,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (line.type == LineType.SENT) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandInput(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    onSend: (String) -> Unit,
) {
    val submit = { if (value.isNotBlank()) onSend(value.trim()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Comando livre…") },
            singleLine = true,
            enabled = enabled,
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            shape = RoundedCornerShape(8.dp),
        )
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = submit,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF042016)),
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
            Spacer(Modifier.width(6.dp))
            Text("Enviar", fontWeight = FontWeight.SemiBold)
        }
    }
}

// ------------------------------------------------------------ favoritos/histórico

@Composable
private fun ChipButton(label: String, star: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        if (star) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = Warn, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = TextPrimary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoritesBar(favs: List<String>, onPick: (String) -> Unit) {
    Text("Favoritos", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Text("Toca para pôr na caixa de comando.", color = TextMuted, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        favs.forEach { cmd -> ChipButton(cmd, star = true) { onPick(cmd) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryBar(hist: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Histórico", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = onClear) { Text("Limpar", color = TextMuted, fontSize = 13.sp) }
    }
    Spacer(Modifier.height(2.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        hist.forEach { cmd -> ChipButton(cmd, star = false) { onPick(cmd) } }
    }
}

@Composable
private fun QuickButtons(connected: Boolean, onSend: (String) -> Unit, onClear: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onSend("help") },
            enabled = connected,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
        ) { Text("help") }
        OutlinedButton(
            onClick = { onSend("stop") },
            enabled = connected,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
        ) { Text("stop") }
        OutlinedButton(
            onClick = onClear,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
        ) { Text("Limpar") }
    }
}

// ---------------------------------------------------------------- lista de redes

@Composable
private fun NetworksCard(
    state: ConsoleState,
    connected: Boolean,
    onScan: () -> Unit,
    onSelectAp: (Int) -> Unit,
    onSend: (String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Redes encontradas", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (state.scanning) "A procurar… (6s)" else "Toca numa rede para a selecionar.",
                        color = if (state.scanning) Warn else TextMuted,
                        fontSize = 12.sp,
                    )
                }
                Button(
                    onClick = onScan,
                    enabled = connected && !state.scanning,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF042016)),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Procurar", fontWeight = FontWeight.SemiBold)
                }
            }

            if (state.aps.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Sem redes. Carrega em Procurar (faz scanap, ~5s).",
                    color = TextMuted,
                    fontSize = 12.sp,
                )
            } else {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.aps.forEach { ap ->
                        ApRow(
                            ap = ap,
                            selected = state.selectedAp == ap.index,
                            connected = connected,
                            onSelect = { onSelectAp(ap.index) },
                            onSend = onSend,
                        )
                    }
                }
            }
        }
    }
}

private fun rssiColor(rssi: Int?): Color = when {
    rssi == null -> TextMuted
    rssi >= -60 -> Accent
    rssi >= -75 -> Warn
    else -> Danger
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApRow(
    ap: ApEntry,
    selected: Boolean,
    connected: Boolean,
    onSelect: () -> Unit,
    onSend: (String) -> Unit,
) {
    val border = if (selected) Accent else SurfaceAlt
    Column(
        Modifier
            .fillMaxWidth()
            .background(SurfaceAlt.copy(alpha = if (selected) 0.9f else 0.5f), RoundedCornerShape(8.dp))
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable(enabled = connected) { onSelect() }
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "[${ap.index}] ${ap.ssid}",
                color = if (selected) Accent else TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            ap.rssi?.let {
                Text("$it dBm", color = rssiColor(it), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            ap.channel?.let {
                Spacer(Modifier.width(8.dp))
                Text("ch $it", color = TextMuted, fontSize = 12.sp)
            }
        }
        if (ap.bssid.isNotEmpty()) {
            Text(ap.bssid, color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        if (selected) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionChip("Deauth", danger = true, enabled = connected) { onSend("attack -d") }
                ActionChip("Portal", danger = true, enabled = connected) {
                    onSend("startportal default \"${ap.ssid}\"")
                }
                ActionChip("WPA3?", danger = false, enabled = connected) { onSend("wpa3check") }
                ActionChip("Handshake (SD)", danger = false, enabled = false) {}
            }
        }
    }
}

@Composable
private fun ActionChip(label: String, danger: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = if (danger) {
        ButtonDefaults.buttonColors(containerColor = Danger, contentColor = Color.White)
    } else {
        ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF042016))
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------- macros

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MacroBar(connected: Boolean, hasSelection: Boolean, onRunMacro: (List<MacroStep>) -> Unit) {
    Text("Macros (1 toque)", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostEspCommands.macros.forEach { macro ->
            MacroRow(macro, connected, hasSelection, onRunMacro)
        }
    }
}

@Composable
private fun MacroRow(
    macro: MacroSpec,
    connected: Boolean,
    hasSelection: Boolean,
    onRunMacro: (List<MacroStep>) -> Unit,
) {
    val enabled = connected && (!macro.needsSelection || hasSelection)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                macro.label,
                color = if (macro.danger) Danger else TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(macro.help, color = TextMuted, fontSize = 12.sp)
            if (macro.needsSelection && !hasSelection) {
                Text("Seleciona uma rede primeiro.", color = Warn, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        val colors = if (macro.danger) {
            ButtonDefaults.buttonColors(containerColor = Danger, contentColor = Color.White)
        } else {
            ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF042016))
        }
        Button(
            onClick = { onRunMacro(macro.steps) },
            enabled = enabled,
            colors = colors,
            shape = RoundedCornerShape(8.dp),
        ) { Text("Correr", fontWeight = FontWeight.SemiBold) }
    }
}

// ---------------------------------------------------------------- catálogo

@Composable
private fun CommandCatalog(
    connected: Boolean,
    onSend: (String) -> Unit,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (String) -> Unit,
) {
    val args = remember { mutableStateMapOf<String, String>() }
    Text("Comandos", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostEspCommands.categories.forEach { category ->
            CategoryCard(category, connected, args, onSend, isFavorite, onToggleFavorite)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CategoryCard(
    category: CommandCategory,
    connected: Boolean,
    args: MutableMap<String, String>,
    onSend: (String) -> Unit,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (String) -> Unit,
) {
    val unavailable = category.requires != null
    var expanded by remember { mutableStateOf(!category.danger && !unavailable) }
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        category.title,
                        color = when {
                            unavailable -> TextMuted
                            category.danger -> Danger
                            else -> TextPrimary
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    category.note?.let {
                        Text(it, color = if (category.danger) Danger else Warn, fontSize = 12.sp)
                    }
                    category.requires?.let {
                        Text(it, color = Warn, fontSize = 12.sp)
                    }
                }
                if (category.commands.isNotEmpty()) {
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (expanded) "Fechar" else "Abrir",
                            tint = TextMuted,
                        )
                    }
                }
            }
            if (expanded && category.commands.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    category.commands.forEach { cmd ->
                        CommandRow(cmd, category.danger, connected && !unavailable, args, onSend, isFavorite, onToggleFavorite)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandRow(
    cmd: CommandSpec,
    danger: Boolean,
    enabled: Boolean,
    args: MutableMap<String, String>,
    onSend: (String) -> Unit,
    isFavorite: (String) -> Boolean,
    onToggleFavorite: (String) -> Unit,
) {
    var showDetails by remember { mutableStateOf(false) }
    val fav = isFavorite(cmd.command)
    Column(
        Modifier
            .fillMaxWidth()
            .background(SurfaceAlt, RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                cmd.command,
                color = if (danger) Danger else Accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { onToggleFavorite(cmd.command) },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    if (fav) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (fav) "Remover dos favoritos" else "Adicionar aos favoritos",
                    tint = if (fav) Warn else TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (cmd.details != null) {
                IconButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = "Detalhes",
                        tint = if (showDetails) Accent else TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(cmd.help, color = TextMuted, fontSize = 12.sp)
        if (showDetails && cmd.details != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Bg, RoundedCornerShape(6.dp))
                    .border(1.dp, if (danger) Danger else Accent, RoundedCornerShape(6.dp))
                    .padding(8.dp),
            ) {
                Text(cmd.details, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (cmd.needsArg) {
            val value = args[cmd.command] ?: ""
            OutlinedTextField(
                value = value,
                onValueChange = { args[cmd.command] = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(cmd.argHint ?: "") },
                singleLine = true,
                enabled = enabled,
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(Modifier.height(6.dp))
        }
        Row {
            Spacer(Modifier.weight(1f))
            val colors = if (danger) {
                ButtonDefaults.buttonColors(containerColor = Danger, contentColor = Color.White)
            } else {
                ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF042016))
            }
            Button(
                onClick = { onSend(cmd.build(args[cmd.command] ?: "")) },
                enabled = enabled,
                colors = colors,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("Enviar", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
