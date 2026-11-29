package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class MemoraGlassPalette(
    val isDark: Boolean,
    val backgroundBase: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val meshBlue: Color,
    val meshOcean: Color,
    val meshGreen: Color
)

val LightGlassPalette = MemoraGlassPalette(
    isDark = false,
    backgroundBase = LightBackgroundBase,
    glassSurface = LightGlassSurface,
    glassSurfaceStrong = LightGlassSurfaceStrong,
    glassBorder = LightGlassBorder,
    glassHighlight = LightGlassHighlight,
    inkPrimary = LightInkPrimary,
    inkSecondary = LightInkSecondary,
    meshBlue = LightMeshBlue,
    meshOcean = LightMeshOcean,
    meshGreen = LightMeshGreen
)

val DarkGlassPalette = MemoraGlassPalette(
    isDark = true,
    backgroundBase = DarkBackgroundBase,
    glassSurface = DarkGlassSurface,
    glassSurfaceStrong = DarkGlassSurfaceStrong,
    glassBorder = DarkGlassBorder,
    glassHighlight = DarkGlassHighlight,
    inkPrimary = DarkInkPrimary,
    inkSecondary = DarkInkSecondary,
    meshBlue = DarkMeshBlue,
    meshOcean = DarkMeshOcean,
    meshGreen = DarkMeshGreen
)

val LocalMemoraColors = staticCompositionLocalOf { LightGlassPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val MemoraLightScheme = lightColorScheme(
    primary = MemoraBlue,
    onPrimary = Color.White,
    secondary = MemoraOcean,
    onSecondary = Color.White,
    tertiary = MemoraGreen,
    onTertiary = Color.White,
    background = LightBackgroundBase,
    onBackground = LightInkPrimary,
    surface = LightGlassSurfaceStrong,
    onSurface = LightInkPrimary,
    surfaceVariant = Color(0xFFE2ECFF),
    onSurfaceVariant = LightInkSecondary,
    outline = Color(0xFFCBD5E1),
    error = MemoraDanger,
    onError = Color.White
)

private val MemoraDarkScheme = darkColorScheme(
    primary = MemoraOcean,
    onPrimary = Color.White,
    secondary = MemoraBlue,
    onSecondary = Color.White,
    tertiary = MemoraGreen,
    onTertiary = Color(0xFF052E16),
    background = DarkBackgroundBase,
    onBackground = DarkInkPrimary,
    surface = DarkGlassSurfaceStrong,
    onSurface = DarkInkPrimary,
    surfaceVariant = Color(0xFF17223B),
    onSurfaceVariant = DarkInkSecondary,
    outline = Color(0xFF334155),
    error = MemoraDanger,
    onError = Color.White
)

private val MemoraShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MemoraViEnTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val reducedMotion = try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    } catch (_: Exception) {
        false
    }

    val palette = if (useDark) DarkGlassPalette else LightGlassPalette
    val colorScheme = if (useDark) MemoraDarkScheme else MemoraLightScheme

    CompositionLocalProvider(
        LocalMemoraColors provides palette,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MemoraTypography,
            shapes = MemoraShapes,
            content = content
        )
    }
}
