package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaCyan,
    onPrimary = NovaDeepNavy,
    primaryContainer = NovaCyanContainer,
    onPrimaryContainer = NovaCyan,
    secondary = NovaViolet,
    onSecondary = NovaDeepNavy,
    secondaryContainer = NovaVioletContainer,
    onSecondaryContainer = NovaViolet,
    tertiary = NovaEmerald,
    onTertiary = NovaDeepNavy,
    tertiaryContainer = NovaEmeraldContainer,
    onTertiaryContainer = NovaEmerald,
    background = NovaDeepNavy,
    onBackground = NovaTextPrimary,
    surface = NovaPanelNavy,
    onSurface = NovaTextPrimary,
    surfaceVariant = NovaCardNavy,
    onSurfaceVariant = NovaTextSecondary,
    surfaceContainerLowest = NovaDeepNavy,
    surfaceContainerLow = NovaPanelNavy,
    surfaceContainer = NovaCardNavy,
    surfaceContainerHigh = NovaElevatedNavy,
    outline = NovaBorderSubtle,
    outlineVariant = Color(0xFF1C2942),
    error = NovaRose,
    onError = Color.White,
    errorContainer = NovaRoseContainer,
    onErrorContainer = NovaRose
)

private val NovaLightColorScheme = lightColorScheme(
    primary = NovaLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF164E63),
    secondary = NovaLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = NovaLightBg,
    onBackground = NovaLightTextPrimary,
    surface = NovaLightSurface,
    onSurface = NovaLightTextPrimary,
    surfaceVariant = NovaLightSurfaceVariant,
    onSurfaceVariant = NovaLightTextSecondary,
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF9F1239)
)

val NovaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NovaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NovaDarkColorScheme else NovaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = NovaTypography,
        shapes = NovaShapes,
        content = content
    )
}
