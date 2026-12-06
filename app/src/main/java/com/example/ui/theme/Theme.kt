package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PrimeFamilyColorScheme =
  darkColorScheme(
    primary = PureGold,
    onPrimary = ObsidianBlack,
    primaryContainer = AntiqueGold,
    onPrimaryContainer = ObsidianBlack,
    secondary = ChampagneGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedOnyx,
    onSecondaryContainer = ChampagneGold,
    tertiary = BrightGold,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = IvoryText,
    surface = DeepOnyx,
    onSurface = IvoryText,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = MutedGold,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepOnyx,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = ElevatedOnyx,
    outline = SubtleGoldOutline,
    outlineVariant = FaintGoldOutline,
    error = ErrorAmber,
    onError = ObsidianBlack,
  )

val PrimeFamilyShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun PrimeFamilyTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = PrimeFamilyColorScheme,
    typography = PrimeFamilyTypography,
    shapes = PrimeFamilyShapes,
    content = content,
  )
}
