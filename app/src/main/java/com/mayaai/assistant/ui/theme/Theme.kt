package com.mayaai.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MayaColors {
    val Black = Color(0xFF03050C)
    val Deep = Color(0xFF070B1A)
    val Panel = Color(0xFF0E1530)
    val Cyan = Color(0xFF00E5FF)
    val Blue = Color(0xFF2979FF)
    val Purple = Color(0xFFB388FF)
    val Danger = Color(0xFFFF5370)
    val Ok = Color(0xFF69F0AE)
    val Warn = Color(0xFFFFD740)
    val TextPrimary = Color(0xFFE8F4FF)
    val TextSecondary = Color(0xFF8FA3BF)
}

val MayaBackground: Brush = Brush.verticalGradient(
    listOf(MayaColors.Black, Color(0xFF060A1C), Color(0xFF0A0620))
)

val MayaGradient: Brush = Brush.horizontalGradient(
    listOf(MayaColors.Cyan, MayaColors.Blue, MayaColors.Purple)
)

private val scheme = darkColorScheme(
    primary = MayaColors.Cyan,
    onPrimary = MayaColors.Black,
    secondary = MayaColors.Blue,
    tertiary = MayaColors.Purple,
    background = MayaColors.Black,
    onBackground = MayaColors.TextPrimary,
    surface = MayaColors.Deep,
    onSurface = MayaColors.TextPrimary,
    surfaceVariant = MayaColors.Panel,
    onSurfaceVariant = MayaColors.TextSecondary,
    error = MayaColors.Danger,
    outline = Color(0x5500E5FF)
)

private val typography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontSize = 26.sp, letterSpacing = 6.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 2.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 1.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 2.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, letterSpacing = 1.5.sp)
)

@Composable
fun MayaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
