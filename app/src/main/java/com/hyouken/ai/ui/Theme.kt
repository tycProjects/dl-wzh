package com.hyouken.ai.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Palet datar dan hangat. Sengaja tanpa gradasi, tanpa ungu. */
object HC {
    val Bg = Color(0xFF0F0F10)
    val Surface = Color(0xFF1A1A1C)
    val Surface2 = Color(0xFF242427)
    val Line = Color(0xFF303033)
    val Text = Color(0xFFEDE9E2)
    val Muted = Color(0xFF8E8B85)
    val Accent = Color(0xFFE4572E)
    val Sand = Color(0xFFD9B779)
    val Teal = Color(0xFF2F7F79)
    val Moss = Color(0xFF7A8F3B)
    val Cream = Color(0xFFF1E9DA)
    val Ink = Color(0xFF1B1B1D)
}

val Natural = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun HyoukenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = HC.Accent,
            onPrimary = Color.White,
            background = HC.Bg,
            onBackground = HC.Text,
            surface = HC.Surface,
            onSurface = HC.Text,
            surfaceVariant = HC.Surface2,
            onSurfaceVariant = HC.Muted,
            outline = HC.Line,
        ),
        content = content
    )
}
