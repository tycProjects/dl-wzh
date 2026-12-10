package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun liquidGlassDarkScheme(accent: Color): ColorScheme =
  darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.22f),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = AlunCyan,
    onSecondary = Color(0xFF061B26),
    secondaryContainer = AlunCyan.copy(alpha = 0.18f),
    onSecondaryContainer = Color(0xFFCFF0FF),
    tertiary = AlunIndigo,
    background = GlassDarkBg,
    onBackground = GlassDarkOnBg,
    surface = GlassDarkSurface,
    onSurface = GlassDarkOnBg,
    surfaceVariant = GlassDarkSurfaceVariant,
    onSurfaceVariant = GlassDarkOnSurfaceVar,
    outline = Color(0x40FFFFFF),
    outlineVariant = Color(0x1FFFFFFF),
  )

private fun liquidGlassLightScheme(accent: Color): ColorScheme =
  lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.14f),
    onPrimaryContainer = Color(0xFF6B0019),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6EFFF),
    onSecondaryContainer = Color(0xFF062E47),
    tertiary = AlunIndigo,
    background = GlassLightBg,
    onBackground = GlassLightOnBg,
    surface = GlassLightSurface,
    onSurface = GlassLightOnBg,
    surfaceVariant = GlassLightSurfaceVariant,
    onSurfaceVariant = GlassLightOnSurfaceVar,
    outline = Color(0x380E1324),
    outlineVariant = Color(0x1A0E1324),
  )

private val ClassicDarkScheme =
  darkColorScheme(
    primary = AlunCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A0F16),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = Color(0xFFD4A24C),
    onSecondary = Color(0xFF1A1205),
    background = ClassicDarkBg,
    onBackground = ClassicDarkOnBg,
    surface = ClassicDarkSurface,
    onSurface = ClassicDarkOnBg,
    surfaceVariant = ClassicDarkSurfaceVariant,
    onSurfaceVariant = ClassicDarkOnSurfaceVar,
    outline = Color(0xFF34343B),
    outlineVariant = Color(0xFF232329),
  )

private val ClassicLightScheme =
  lightColorScheme(
    primary = AlunCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5E8),
    onPrimaryContainer = Color(0xFF6E0013),
    secondary = Color(0xFF9C6D1E),
    onSecondary = Color.White,
    background = ClassicLightBg,
    onBackground = ClassicLightOnBg,
    surface = ClassicLightSurface,
    onSurface = ClassicLightOnBg,
    surfaceVariant = ClassicLightSurfaceVariant,
    onSurfaceVariant = ClassicLightOnSurfaceVar,
    outline = Color(0xFFD8D8E0),
    outlineVariant = Color(0xFFE9E9EF),
  )

private val MaterialYouFallbackDark =
  darkColorScheme(
    primary = MaterialYouDarkPrimary,
    onPrimary = Color(0xFF5D001A),
    primaryContainer = Color(0xFF88112D),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = MaterialYouDarkSecondary,
    onSecondary = Color(0xFF003547),
    secondaryContainer = Color(0xFF0D4C64),
    onSecondaryContainer = Color(0xFFC6E9FA),
    tertiary = MaterialYouDarkTertiary,
    background = MaterialYouDarkBg,
    onBackground = Color(0xFFEDE8F0),
    surface = MaterialYouDarkSurface,
    onSurface = Color(0xFFEDE8F0),
    surfaceVariant = MaterialYouDarkSurfaceVar,
    onSurfaceVariant = Color(0xFFC9C3D0),
  )

private val MaterialYouFallbackLight =
  lightColorScheme(
    primary = MaterialYouLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9DF),
    onPrimaryContainer = Color(0xFF40000E),
    secondary = MaterialYouLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC6E9FA),
    onSecondaryContainer = Color(0xFF001F2B),
    tertiary = MaterialYouLightTertiary,
    background = MaterialYouLightBg,
    onBackground = Color(0xFF1F1A1D),
    surface = MaterialYouLightSurface,
    onSurface = Color(0xFF1F1A1D),
    surfaceVariant = MaterialYouLightSurfaceVar,
    onSurfaceVariant = Color(0xFF534B52),
  )

@Composable
private fun animateScheme(target: ColorScheme): ColorScheme {
  val spec = tween<Color>(durationMillis = 360)
  val primary by animateColorAsState(target.primary, spec, label = "primary")
  val onPrimary by animateColorAsState(target.onPrimary, spec, label = "onPrimary")
  val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "pCont")
  val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "onPCont")
  val secondary by animateColorAsState(target.secondary, spec, label = "secondary")
  val background by animateColorAsState(target.background, spec, label = "bg")
  val onBackground by animateColorAsState(target.onBackground, spec, label = "onBg")
  val surface by animateColorAsState(target.surface, spec, label = "surface")
  val onSurface by animateColorAsState(target.onSurface, spec, label = "onSurface")
  val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "surfaceVar")
  val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVar")
  val outline by animateColorAsState(target.outline, spec, label = "outline")
  val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "outlineVar")

  return target.copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    background = background,
    onBackground = onBackground,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = onSurfaceVariant,
    outline = outline,
    outlineVariant = outlineVariant,
  )
}

@Composable
fun AlunTheme(
  appearanceStyle: AppearanceStyle = AppearanceStyle.LIQUID_GLASS,
  themeMode: ThemeMode = ThemeMode.DARK,
  appLanguage: AppLanguage = AppLanguage.INDONESIAN,
  dynamicAccent: Color = AlunCrimson,
  glassBlurPercent: Float = 65f,
  gradientBackgroundEnabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val isDark =
    when (themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> systemDark
    }

  val context = LocalContext.current
  val rawScheme =
    when (appearanceStyle) {
      AppearanceStyle.LIQUID_GLASS ->
        if (isDark) liquidGlassDarkScheme(dynamicAccent) else liquidGlassLightScheme(dynamicAccent)
      AppearanceStyle.CLASSIC ->
        if (isDark) ClassicDarkScheme else ClassicLightScheme
      AppearanceStyle.MATERIAL_YOU -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
          if (isDark) MaterialYouFallbackDark else MaterialYouFallbackLight
        }
      }
    }

  val animatedScheme = animateScheme(rawScheme)

  val tokens =
    when (appearanceStyle) {
      AppearanceStyle.LIQUID_GLASS -> {
        val blurFrac = (glassBlurPercent.coerceIn(0f, 100f) / 100f)
        val blurDp = blurFrac * 36f
        AlunTokens(
          style = appearanceStyle,
          isDark = isDark,
          cardCornerRadius = 24.dp,
          pillCornerRadius = 32.dp,
          surfaceTint =
            if (isDark) Color(0xFF1D243C).copy(alpha = 0.34f + 0.24f * blurFrac)
            else Color.White.copy(alpha = 0.56f + 0.24f * blurFrac),
          glassBorderStart = if (isDark) Color.White.copy(alpha = 0.42f + 0.16f * blurFrac) else Color.White.copy(alpha = 0.94f),
          glassBorderEnd = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF8FA4CC).copy(alpha = 0.32f),
          dividerColor = if (isDark) Color(0x28FFFFFF) else Color(0x1E141E38),
          accentGlow = dynamicAccent,
          glassBlurRadius = blurDp.dp,
          glassBlurFraction = blurFrac,
          gradientBackgroundEnabled = gradientBackgroundEnabled,
          isGlass = true,
          isClassic = false,
        )
      }
      AppearanceStyle.MATERIAL_YOU ->
        AlunTokens(
          style = appearanceStyle,
          isDark = isDark,
          cardCornerRadius = 24.dp,
          pillCornerRadius = 26.dp,
          surfaceTint = animatedScheme.surfaceContainerHigh,
          glassBorderStart = animatedScheme.outlineVariant,
          glassBorderEnd = animatedScheme.outlineVariant,
          dividerColor = animatedScheme.outlineVariant,
          accentGlow = animatedScheme.primary,
          glassBlurRadius = 0.dp,
          glassBlurFraction = 0f,
          gradientBackgroundEnabled = gradientBackgroundEnabled,
          isGlass = false,
          isClassic = false,
        )
      AppearanceStyle.CLASSIC ->
        AlunTokens(
          style = appearanceStyle,
          isDark = isDark,
          cardCornerRadius = 14.dp,
          pillCornerRadius = 14.dp,
          surfaceTint = animatedScheme.surface,
          glassBorderStart = animatedScheme.outlineVariant,
          glassBorderEnd = animatedScheme.outlineVariant,
          dividerColor = animatedScheme.outlineVariant,
          accentGlow = AlunCrimson,
          glassBlurRadius = 0.dp,
          glassBlurFraction = 0f,
          gradientBackgroundEnabled = gradientBackgroundEnabled,
          isGlass = false,
          isClassic = true,
        )
    }

  val shapes =
    Shapes(
      small = RoundedCornerShape(if (appearanceStyle == AppearanceStyle.CLASSIC) 10.dp else 14.dp),
      medium = RoundedCornerShape(tokens.cardCornerRadius),
      large = RoundedCornerShape(tokens.pillCornerRadius),
    )

  val strings = stringsForLanguage(appLanguage)

  CompositionLocalProvider(
    LocalAlunTokens provides tokens,
    LocalAlunStrings provides strings,
  ) {
    MaterialTheme(
      colorScheme = animatedScheme,
      typography = buildAlunTypography(appearanceStyle),
      shapes = shapes,
      content = content,
    )
  }
}
