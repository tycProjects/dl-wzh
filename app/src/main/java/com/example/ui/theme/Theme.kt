package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ForgeEmerald,
    onPrimary = ForgeOnEmerald,
    primaryContainer = ForgeEmeraldContainer,
    onPrimaryContainer = ForgeOnEmeraldContainer,
    secondary = ForgeAmber,
    onSecondary = ForgeOnAmber,
    secondaryContainer = ForgeAmberContainer,
    onSecondaryContainer = ForgeOnAmberContainer,
    tertiary = ForgeCyan,
    onTertiary = ForgeOnCyan,
    tertiaryContainer = ForgeCyanContainer,
    onTertiaryContainer = ForgeOnCyanContainer,
    background = ForgeObsidian,
    onBackground = ForgeTextLight,
    surface = ForgeCarbon,
    onSurface = ForgeTextLight,
    surfaceVariant = ForgeElevated,
    onSurfaceVariant = ForgeTextMuted,
    surfaceContainerLowest = ForgeObsidian,
    surfaceContainerLow = ForgeCarbon,
    surfaceContainer = ForgeElevated,
    surfaceContainerHigh = ForgeSurfaceHigh,
    outline = ForgeOutlineDark,
    outlineVariant = ForgeOutlineDark,
    error = ForgeErrorDark,
    errorContainer = ForgeErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = ForgeEmeraldLight,
    onPrimary = ForgeWhite,
    primaryContainer = ForgeEmeraldContainerLight,
    onPrimaryContainer = ForgeOnEmeraldContainerLight,
    secondary = ForgeAmberLight,
    onSecondary = ForgeWhite,
    secondaryContainer = ForgeAmberContainerLight,
    onSecondaryContainer = ForgeOnAmberContainerLight,
    tertiary = ForgeCyanLight,
    onTertiary = ForgeWhite,
    tertiaryContainer = ForgeCyanContainerLight,
    onTertiaryContainer = ForgeOnCyanContainerLight,
    background = ForgePaper,
    onBackground = ForgeTextDark,
    surface = ForgeWhite,
    onSurface = ForgeTextDark,
    surfaceVariant = ForgeSlateLight,
    onSurfaceVariant = ForgeTextMutedLight,
    surfaceContainerLowest = ForgeWhite,
    surfaceContainerLow = ForgePaper,
    surfaceContainer = ForgeSlateLight,
    outline = ForgeOutlineLight,
    outlineVariant = ForgeOutlineLight
)

val ForgeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ForgeApkTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ForgeShapes,
        content = content
    )
}
