package com.ghostesp.painel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ghostesp.painel.CommandCategory
import com.ghostesp.painel.CommandSpec
import com.ghostesp.painel.ConnectionStatus
import com.ghostesp.painel.ConsoleLine
import com.ghostesp.painel.ConsoleState
import com.ghostesp.painel.GhostEspCommands
import com.ghostesp.painel.LineType

@Composable
fun ConsoleScreen(
    state: ConsoleState,
    baud: Int,
    onBaudChange: (Int) -> Unit,
    onConnectToggle: () -> Unit,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
    ) {
        TopBar(state.status, state.deviceName, baud, onBaudChange, onConnectToggle)
        Spacer(Modifier.height(8.dp))
        WarningBanner()
        Spacer(Modifier.height(8.dp))

        Console(
            lines = state.lines,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        )

        Spacer(Modifier.height(8.dp))
        CommandInput(enabled = state.status == ConnectionStatus.CONNECTED, onSend = onSend)
        Spacer(Modifier.height(8.dp))
        QuickButtons(
            connected = state.status == ConnectionStatus.CONNECTED,
            onSend = onSend,
            onClear = onClear,
        )
        Spacer(Modifier.height(12.dp))
        CommandCatalog(
            connected = state.status == ConnectionStatus.CONNECTED,
            onSend = onSend,
        )
    }
}

@Composable
private fun TopBar(
    status: ConnectionStatus,
    deviceName: String?,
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
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BaudSelector(baud, onBaudChange, enabled = status == ConnectionStatus.DISCONNECTED)
            Spacer(Modifier.width(8.dp))
            val connected = status == ConnectionStatus.CONNECTED
            Button(
                onClick = onConnectToggle,
                enabled = status != ConnectionStatus.CONNECTING,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (connected) Danger else Accent,
                    contentColor = if (connected) Color.White else Color(0xFF042016),
                ),
            ) {
                Text(
                    when (status) {
                        ConnectionStatus.CONNECTED -> "Desligar"
                        ConnectionStatus.CONNECTING -> "A ligar…"
                        ConnectionStatus.DISCONNECTED -> "Ligar"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.width(12.dp))
            StatusIndicator(status, deviceName)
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

@Composable
private fun CommandInput(enabled: Boolean, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) {
            onSend(text.trim())
            text = ""
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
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
            onClick = { onSend("stopscan") },
            enabled = connected,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
        ) { Text("stopscan") }
        OutlinedButton(
            onClick = onClear,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
        ) { Text("Limpar") }
    }
}

@Composable
private fun CommandCatalog(connected: Boolean, onSend: (String) -> Unit) {
    val args = remember { mutableStateMapOf<String, String>() }
    Text(
        "Comandos",
        color = TextPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostEspCommands.categories.forEach { category ->
            CategoryCard(category, connected, args, onSend)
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
) {
    var expanded by remember { mutableStateOf(!category.danger) }
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        category.title,
                        color = if (category.danger) Danger else TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    category.note?.let {
                        Text(it, color = if (category.danger) Danger else Warn, fontSize = 12.sp)
                    }
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Fechar" else "Abrir",
                        tint = TextMuted,
                    )
                }
            }
            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    category.commands.forEach { cmd ->
                        CommandRow(cmd, category.danger, connected, args, onSend)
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
    connected: Boolean,
    args: MutableMap<String, String>,
    onSend: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SurfaceAlt, RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Text(
            cmd.command,
            color = if (danger) Danger else Accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
        Spacer(Modifier.height(2.dp))
        Text(cmd.help, color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        if (cmd.needsArg) {
            val value = args[cmd.command] ?: ""
            OutlinedTextField(
                value = value,
                onValueChange = { args[cmd.command] = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(cmd.argHint ?: "") },
                singleLine = true,
                enabled = connected,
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
                enabled = connected,
                colors = colors,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("Enviar", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
