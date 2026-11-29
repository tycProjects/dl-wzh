package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val StudioDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = StudioObsidian,
    primaryContainer = CyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = StudioCoral,
    onSecondary = Color.White,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = StudioCoral,
    tertiary = VioletPulse,
    onTertiary = Color.White,
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = VioletPulse,
    background = StudioObsidian,
    onBackground = InkPrimary,
    surface = StudioCharcoal,
    onSurface = InkPrimary,
    surfaceVariant = StudioSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioCharcoal,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceElevated,
    outline = StudioBorder,
    outlineVariant = Color(0xFF1F2736),
    error = StudioCoral,
    onError = Color.White
)

private val StudioLightColorScheme = lightColorScheme(
    primary = DaylightCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF4FC),
    onPrimaryContainer = Color(0xFF003642),
    secondary = StudioCoral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E0),
    onSecondaryContainer = Color(0xFF5D0F21),
    tertiary = Color(0xFF6B4EFF),
    onTertiary = Color.White,
    background = DaylightCanvas,
    onBackground = DaylightInk,
    surface = DaylightSurface,
    onSurface = DaylightInk,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = DaylightInkSecondary,
    outline = Color(0xFFCBD5E1),
    error = StudioCoral,
    onError = Color.White
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VeloCutTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
