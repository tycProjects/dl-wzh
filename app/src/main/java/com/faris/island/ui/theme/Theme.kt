package com.faris.island.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Dark premium palette (original, not a raw copy of reference layout). */
object Ui {
    // Token dari DESIGN.md (Linear): canvas hampir hitam, permukaan berlapis, garis tipis.
    val Bg = Color(0xFF010102)            // canvas
    val Card = Color(0xFF0F1011)          // surface-1
    val CardElevated = Color(0xFF18191A)  // surface-3 (bar tab melayang)
    val IconBg = Color(0xFF23252A)        // hairline / track / chip
    val Primary = Color(0xFF828FFF)       // aksen lavender (primary-hover, terbaca di gelap)
    val OnPrimary = Color(0xFF010102)
    val Text = Color(0xFFF7F8F8)
    val Sub = Color(0xFF8A8F98)           // ink-subtle
    val Outline = Color(0xFF62666D)       // ink-tertiary
}

object Tile {
    val Blue = Color(0xFF0A84FF)
    val Green = Color(0xFF34C759)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Purple = Color(0xFFBF5AF2)
    val Pink = Color(0xFFFF2D78)
    val Teal = Color(0xFF30B0C7)
    val WhatsApp = Color(0xFF25D366)
    val Gray = Color(0xFF8E8E93)
}

private val DarkColors = darkColorScheme(
    primary = Ui.Primary,
    onPrimary = Ui.OnPrimary,
    secondary = Ui.Primary,
    background = Ui.Bg,
    onBackground = Ui.Text,
    surface = Ui.Card,
    onSurface = Ui.Text,
    surfaceVariant = Ui.IconBg,
    onSurfaceVariant = Ui.Sub,
    outline = Ui.Outline
)

@Composable
fun DynamicIslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
