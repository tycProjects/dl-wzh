package app.tonex.wallet.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

val Violet = Color(0xFF8B5CF6)
val VioletDeep = Color(0xFF5B2EE0)
val VioletSoft = Color(0xFFB69CFF)
val Up = Color(0xFF3DDC97)
val Down = Color(0xFFFF6B81)
/** Heavy condensed numerals, like the Material You Expressive reference. */
val Condensed = FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD))

private val Dark = darkColorScheme(
    primary = VioletSoft, onPrimary = Color(0xFF1E0B52), primaryContainer = Color(0xFFC4A1FF), onPrimaryContainer = Color(0xFF1B0A3D),
    secondary = Color(0xFFCBBFEA), onSecondary = Color(0xFF2A1F45), secondaryContainer = Color(0xFF3A2F5E), onSecondaryContainer = Color(0xFFE8DEFF),
    tertiary = Color(0xFFFFB3AD), onTertiary = Color(0xFF4A0A07), tertiaryContainer = Color(0xFFFF8F87), onTertiaryContainer = Color(0xFF4A0A07),
    background = Color(0xFF07070B), onBackground = Color(0xFFF1EFF8), surface = Color(0xFF111118), onSurface = Color(0xFFF1EFF8),
    surfaceVariant = Color(0xFF1B1A26), onSurfaceVariant = Color(0xFFA29EB8), outline = Color(0xFF3A3750), error = Down)
private val Light = lightColorScheme(
    primary = Color(0xFF6A3FE8), onPrimary = Color.White, primaryContainer = Color(0xFFD9C2FF), onPrimaryContainer = Color(0xFF200A66),
    secondary = Color(0xFF625B71), onSecondary = Color.White, secondaryContainer = Color(0xFFEADDFF), onSecondaryContainer = Color(0xFF211047),
    tertiary = Color(0xFFB3261E), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFB4AB), onTertiaryContainer = Color(0xFF410002),
    background = Color(0xFFF6F4FC), onBackground = Color(0xFF15121F), surface = Color.White, onSurface = Color(0xFF15121F),
    surfaceVariant = Color(0xFFEAE6F6), onSurfaceVariant = Color(0xFF6A6580), outline = Color(0xFFCFC9E3))
private val ExpressiveShapes = Shapes(small = RoundedCornerShape(16.dp), medium = RoundedCornerShape(24.dp), large = RoundedCornerShape(32.dp), extraLarge = RoundedCornerShape(40.dp))

val isDark: Boolean @Composable get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable fun TonexTheme(mode: Int, dynamic: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val ctx = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, shapes = ExpressiveShapes, content = content)
}
