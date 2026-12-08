package com.ghostesp.painel.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0E1116)
val Surface = Color(0xFF171C23)
val SurfaceAlt = Color(0xFF1F2630)
val Accent = Color(0xFF00E5A0)
val Danger = Color(0xFFFF5C57)
val Warn = Color(0xFFFFB454)
val TextPrimary = Color(0xFFE6EAF0)
val TextMuted = Color(0xFF8A94A6)
val Sent = Color(0xFF5BC8FF)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF042016),
    secondary = Sent,
    background = Bg,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = TextMuted,
    error = Danger,
)

@Composable
fun PainelTheme(content: @Composable () -> Unit) {
    // Tema sempre escuro, independentemente da definição do sistema.
    @Suppress("UNUSED_EXPRESSION") isSystemInDarkTheme()
    MaterialTheme(colorScheme = DarkColors, content = content)
}
