package com.aiscreentranslator.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.aiscreentranslator.domain.model.AppThemeMode

private val DeepDarkScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF172C54),
    onPrimaryContainer = Color(0xFFD8E9FF),
    secondary = CyanGlow,
    onSecondary = DeepBlack,
    secondaryContainer = Color(0xFF102A3E),
    onSecondaryContainer = Color(0xFFCFF4FF),
    tertiary = LiveViolet,
    onTertiary = Color.White,
    background = DeepBlack,
    onBackground = TextPrimary,
    surface = DarkGraphite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    error = StatusError,
    onError = Color.White
)

private val HighContrastDarkScheme = DeepDarkScheme.copy(
    background = Color.Black,
    surface = SurfaceHighContrast,
    surfaceVariant = Color(0xFF141E33),
    outline = ElectricBlueBright
)

@Composable
fun AiScreenTranslatorTheme(
    themeMode: AppThemeMode = AppThemeMode.DEEP_DARK,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        AppThemeMode.DEEP_DARK -> DeepDarkScheme
        AppThemeMode.HIGH_CONTRAST_DARK -> HighContrastDarkScheme
        AppThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DeepDarkScheme else DeepDarkScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        content = content
    )
}
