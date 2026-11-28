package com.shadowtrader.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ShadowColors = darkColorScheme(
    primary = Color(0xFF00E676),
    secondary = Color(0xFF448AFF),
    background = Color(0xFF080B0F),
    surface = Color(0xFF151A21),
    error = Color(0xFFFF5252),
    onPrimary = Color(0xFF001B0B),
    onBackground = Color(0xFFF4F7FA),
    onSurface = Color(0xFFF4F7FA)
)

@Composable
fun ShadowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShadowColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
