package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EthioTikColorScheme = darkColorScheme(
    primary = EthioEmerald,
    onPrimary = DeepOnAccent,
    primaryContainer = EthioEmeraldDark,
    onPrimaryContainer = PureWhite,
    secondary = AddisGold,
    onSecondary = DeepOnAccent,
    secondaryContainer = AddisGoldDim,
    onSecondaryContainer = AddisGold,
    tertiary = HabeshaCrimson,
    onTertiary = PureWhite,
    tertiaryContainer = HabeshaCrimsonDim,
    onTertiaryContainer = HabeshaCrimson,
    background = ObsidianVoid,
    onBackground = PureWhite,
    surface = CharcoalSurface,
    onSurface = PureWhite,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = SlateText,
    outline = SurfaceStroke,
    outlineVariant = ElevatedCard,
    error = HabeshaCrimson,
    onError = PureWhite,
)

private val EthioTikShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun EthioTikTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = EthioTikColorScheme,
        typography = EthioTikTypography,
        shapes = EthioTikShapes,
        content = content,
    )
}
