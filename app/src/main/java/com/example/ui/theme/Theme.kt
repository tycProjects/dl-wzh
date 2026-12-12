package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val KokboruDarkColorScheme =
  darkColorScheme(
    primary = KyrgyzGold,
    secondary = KyrgyzCrimson,
    background = KyrgyzDarkBg,
    surface = KyrgyzSurface,
    onPrimary = KyrgyzDarkBg,
    onSecondary = KyrgyzTextLight,
    onBackground = KyrgyzTextLight,
    onSurface = KyrgyzTextLight,
  )

@Composable
fun MyApplicationTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(colorScheme = KokboruDarkColorScheme, typography = Typography, content = content)
}
