package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZipExplorerDarkColorScheme =
  darkColorScheme(
    primary = GitHubGreenBright,
    onPrimary = TextPrimary,
    primaryContainer = GitHubGreen,
    onPrimaryContainer = TextPrimary,
    secondary = FileBlue,
    onSecondary = CharcoalBg,
    secondaryContainer = ElevatedCard,
    onSecondaryContainer = TextPrimary,
    tertiary = FolderYellow,
    onTertiary = CharcoalBg,
    background = CharcoalBg,
    onBackground = TextPrimary,
    surface = DarkGrayCard,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = NearBlackNav,
    surfaceContainerLow = DarkGrayCard,
    surfaceContainer = DarkGrayCard,
    surfaceContainerHigh = ElevatedCard,
    surfaceContainerHighest = ElevatedCard,
    outline = SubtleBorder,
    outlineVariant = SubtleBorder,
    error = DeleteRed,
    onError = TextPrimary,
  )

private val ZipExplorerShapes =
  Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
  )

@Composable
fun ZipExplorerTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = ZipExplorerDarkColorScheme,
    typography = ZipExplorerTypography,
    shapes = ZipExplorerShapes,
    content = content,
  )
}
