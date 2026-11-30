package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val NexusDarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = ObsidianVoid,
    primaryContainer = CyanDeepContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = IndigoNeural,
    onSecondary = ObsidianVoid,
    secondaryContainer = IndigoDeepContainer,
    onSecondaryContainer = IndigoOnContainer,
    tertiary = EmeraldTelemetry,
    onTertiary = ObsidianVoid,
    tertiaryContainer = EmeraldDeepContainer,
    onTertiaryContainer = EmeraldOnContainer,
    background = ObsidianVoid,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF243454),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = RoseAlert,
    onError = ObsidianVoid,
    errorContainer = RoseDeepContainer,
    onErrorContainer = Color(0xFFFFE4E6)
)

private val NexusLightColorScheme = lightColorScheme(
    primary = CyanDarkPrimary,
    onPrimary = Color.White,
    primaryContainer = CyanLightContainer,
    onPrimaryContainer = CyanOnLightContainer,
    secondary = IndigoDarkSecondary,
    onSecondary = Color.White,
    secondaryContainer = IndigoLightContainer,
    onSecondaryContainer = IndigoOnLightContainer,
    tertiary = EmeraldDarkTertiary,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldLightContainer,
    onTertiaryContainer = EmeraldOnLightContainer,
    background = DaylightCanvas,
    onBackground = InkDark,
    surface = DaylightSurface,
    onSurface = InkDark,
    surfaceVariant = DaylightSurfaceHigh,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerLowest = DaylightSurface,
    surfaceContainerLow = DaylightCanvas,
    surfaceContainer = DaylightSurfaceHigh,
    surfaceContainerHigh = DaylightSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD8E0EC),
    outline = DaylightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFBE123C),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

val NexusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexusAiTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) NexusDarkColorScheme else NexusLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = NexusShapes,
        content = content
    )
}
