package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class JarvisExtendedColors(
    val isDark: Boolean,
    val backgroundStart: Color,
    val backgroundEnd: Color,
    val gridLine: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val glassBorderActive: Color,
    val electricAccent: Color,
    val secondaryGlow: Color,
    val orbitalAmber: Color,
    val onlineGreen: Color,
    val emergencyRed: Color,
    val emergencyContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
)

private val DarkJarvisExtendedColors = JarvisExtendedColors(
    isDark = true,
    backgroundStart = AbyssalBlack,
    backgroundEnd = DeepNavy,
    gridLine = Color(0x1400E5FF),
    glassSurface = HudPanelDark,
    glassSurfaceElevated = HudPanelElevatedDark,
    glassBorder = HudBorderCyan,
    glassBorderActive = HudBorderBright,
    electricAccent = ElectricCyan,
    secondaryGlow = CyanGlow,
    orbitalAmber = OrbitalAmber,
    onlineGreen = OnlineEmerald,
    emergencyRed = EmergencyCrimson,
    emergencyContainer = EmergencyCrimsonContainer,
    textPrimary = TextIceWhite,
    textSecondary = TextMutedCyan,
)

private val LightJarvisExtendedColors = JarvisExtendedColors(
    isDark = false,
    backgroundStart = ArcticBackground,
    backgroundEnd = Color(0xFFDCEBF9),
    gridLine = Color(0x14006D8A),
    glassSurface = ArcticSurface,
    glassSurfaceElevated = ArcticSurfaceElevated,
    glassBorder = ArcticBorder,
    glassBorderActive = ArcticPrimary,
    electricAccent = ArcticPrimary,
    secondaryGlow = ArcticSecondary,
    orbitalAmber = Color(0xFFD97706),
    onlineGreen = Color(0xFF059669),
    emergencyRed = Color(0xFFDC2626),
    emergencyContainer = Color(0x26DC2626),
    textPrimary = ArcticTextPrimary,
    textSecondary = ArcticTextMuted,
)

val LocalJarvisColors = staticCompositionLocalOf { DarkJarvisExtendedColors }

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = AbyssalBlack,
    primaryContainer = Color(0xFF073252),
    onPrimaryContainer = TextIceWhite,
    secondary = NeonBlue,
    onSecondary = TextIceWhite,
    secondaryContainer = Color(0xFF102A4C),
    onSecondaryContainer = CyanGlow,
    tertiary = OrbitalAmber,
    onTertiary = AbyssalBlack,
    background = AbyssalBlack,
    onBackground = TextIceWhite,
    surface = DeepNavy,
    onSurface = TextIceWhite,
    surfaceVariant = HudPanelDark,
    onSurfaceVariant = TextMutedCyan,
    outline = HudBorderCyan,
    outlineVariant = Color(0x3300E5FF),
    error = EmergencyCrimson,
    onError = Color.White,
    errorContainer = EmergencyCrimsonContainer,
    onErrorContainer = Color(0xFFFFD6DC),
)

private val JarvisLightColorScheme = lightColorScheme(
    primary = ArcticPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1EEFA),
    onPrimaryContainer = ArcticTextPrimary,
    secondary = ArcticSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEAFF),
    onSecondaryContainer = ArcticTextPrimary,
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = ArcticBackground,
    onBackground = ArcticTextPrimary,
    surface = ArcticSurface,
    onSurface = ArcticTextPrimary,
    surfaceVariant = ArcticSurfaceElevated,
    onSurfaceVariant = ArcticTextMuted,
    outline = ArcticBorder,
    outlineVariant = Color(0x22006D8A),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JarvisTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) JarvisDarkColorScheme else JarvisLightColorScheme
    val extendedColors = if (darkTheme) DarkJarvisExtendedColors else LightJarvisExtendedColors

    CompositionLocalProvider(LocalJarvisColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JarvisTypography,
            shapes = JarvisShapes,
            content = content,
        )
    }
}
