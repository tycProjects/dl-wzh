package com.universal.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val ElectricBlue = Color(0xFF4F8CFF)
val DeepBlack = Color(0xFF05070D)

private val Scheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF12306B),
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondaryContainer = Color(0xFF1A2D55),
    onSecondaryContainer = Color(0xFFDCE7FF),
    background = DeepBlack,
    onBackground = Color(0xFFE9EDF7),
    surface = Color(0xFF0A0F1C),
    onSurface = Color(0xFFE9EDF7),
    surfaceVariant = Color(0xFF121B30),
    onSurfaceVariant = Color(0xFFA0ABC4),
    outline = Color(0xFF2A3656),
    error = Color(0xFFFF5C6C),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
)

@Composable
fun UniversalTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, shapes = AppShapes, content = content)
}
