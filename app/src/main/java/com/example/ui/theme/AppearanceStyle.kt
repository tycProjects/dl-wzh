package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppearanceStyle(val label: String, val subtitle: String) {
  LIQUID_GLASS("Liquid Glass", "Kaca buram transparan & bias cahaya cair"),
  MATERIAL_YOU("Material You", "Warna adaptif dinamis khas Android"),
  CLASSIC("Classic", "Elegan editorial ala Apple Music klasik"),
}

enum class ThemeMode(val label: String) {
  LIGHT("Terang"),
  DARK("Gelap"),
  SYSTEM("Sistem"),
}

@Immutable
data class AlunTokens(
  val style: AppearanceStyle,
  val isDark: Boolean,
  val cardCornerRadius: Dp,
  val pillCornerRadius: Dp,
  val surfaceTint: Color,
  val glassBorderStart: Color,
  val glassBorderEnd: Color,
  val dividerColor: Color,
  val accentGlow: Color,
  val glassBlurRadius: Dp,
  val glassBlurFraction: Float = 0.65f,
  val gradientBackgroundEnabled: Boolean = true,
  val isGlass: Boolean,
  val isClassic: Boolean,
)

val LocalAlunTokens =
  staticCompositionLocalOf {
    AlunTokens(
      style = AppearanceStyle.LIQUID_GLASS,
      isDark = true,
      cardCornerRadius = 22.dp,
      pillCornerRadius = 28.dp,
      surfaceTint = Color(0x38FFFFFF),
      glassBorderStart = Color(0x66FFFFFF),
      glassBorderEnd = Color(0x14FFFFFF),
      dividerColor = Color(0x1FFFFFFF),
      accentGlow = Color(0xFFFA2D48),
      glassBlurRadius = 24.dp,
      glassBlurFraction = 0.65f,
      gradientBackgroundEnabled = true,
      isGlass = true,
      isClassic = false,
    )
  }

val LocalAlunBackdropLayer = staticCompositionLocalOf<GraphicsLayer?> { null }
