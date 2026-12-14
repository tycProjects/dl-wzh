package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AimForgeColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ElevatedCard,
    onPrimaryContainer = NeonCyan,
    secondary = CrimsonPulse,
    onSecondary = IceWhite,
    secondaryContainer = ElevatedSurface,
    onSecondaryContainer = CrimsonPulse,
    tertiary = TacticalGold,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IceWhite,
    surface = CarbonSurface,
    onSurface = IceWhite,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = MutedSteel,
    outline = BorderSubtle,
    error = CrimsonPulse,
    onError = IceWhite
)

private val AimForgeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AimForgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AimForgeColorScheme,
        typography = AimForgeTypography,
        shapes = AimForgeShapes,
        content = content
    )
}
