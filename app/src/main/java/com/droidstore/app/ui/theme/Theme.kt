package com.droidstore.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Настройки оформления. Сохраняются в Session. mode: 0 — как в системе, 1 — светлая, 2 — тёмная. */
object ThemeSettings {
    var mode by mutableStateOf(0)
    var dynamic by mutableStateOf(true)
    /** Эффект Liquid Glass: стекло на баннерах и нижней панели. Выключается в меню. */
    var glass by mutableStateOf(true)
    /** Скрытый стиль: открывается пятью нажатиями на версию в профиле. */
    var gta by mutableStateOf(false)
    /** Графитовый стиль DroidStore 0.20: тёмный фон, фиолетовый и розовый акценты. Включён по умолчанию. */
    var graphite by mutableStateOf(true)
    /** Фон за экранами: graphite, violet, midnight, sunset, plain. */
    var bgStyle by mutableStateOf("signature")
    /** Масштаб текста: 0.9 мелкий, 1.0 обычный, 1.15 крупный. */
    var fontScale by mutableStateOf(1.0f)
    /** Вибрация при нажатии на кнопки. По умолчанию выключена. */
    var haptics by mutableStateOf(false)
    /** Подписи у всех вкладок нижней панели (иначе только у выбранной). */
    var navLabels by mutableStateOf(false)
    /** Зимняя тема: ледяные цвета и падающий снег. По умолчанию выключена. */
    var winter by mutableStateOf(false)
    /** Новогодняя тема: красно-зелёные цвета, золото и искры. По умолчанию выключена. */
    var newYear by mutableStateOf(false)
    /** Стиль Vice City: неоновые розовый и бирюзовый на тёмном фоне. Включается нажатием на версию. */
    var vice by mutableStateOf(false)
}

private val ViceScheme = darkColorScheme(
    primary = Color(0xFFFF71CE), onPrimary = Color(0xFF1A0B2E),
    primaryContainer = Color(0xFF4A1450), onPrimaryContainer = Color(0xFFFFC1EA),
    secondary = Color(0xFF01CDFE), onSecondary = Color(0xFF001018),
    secondaryContainer = Color(0xFF00434F), onSecondaryContainer = Color(0xFFB8F4FF),
    tertiary = Color(0xFFB967FF), onTertiary = Color(0xFF1A0B2E),
    background = Color(0xFF1A0B2E), onBackground = Color(0xFFFFF0FA),
    surface = Color(0xFF26113D), onSurface = Color(0xFFFFF0FA),
    surfaceContainerHigh = Color(0xFF331A50), surfaceVariant = Color(0xFF3B1F5A),
    onSurfaceVariant = Color(0xFFD9B8E8), outlineVariant = Color(0xFF5A3A78),
    error = Color(0xFFFF5A8A),
)

private val GraphiteScheme = darkColorScheme(
    primary = Color(0xFFB98BFF), onPrimary = Color(0xFF1B1024),
    primaryContainer = Color(0xFF3A2357), onPrimaryContainer = Color(0xFFF1E4FF),
    secondary = Color(0xFFFF7AC6), onSecondary = Color(0xFF2A0F20),
    secondaryContainer = Color(0xFF4A1F3D), onSecondaryContainer = Color(0xFFFFD6EE),
    tertiary = Color(0xFF7FD8FF), onTertiary = Color(0xFF00202A),
    background = Color(0xFF141318), onBackground = Color(0xFFEDEBF2),
    surface = Color(0xFF1B1A21), onSurface = Color(0xFFEDEBF2),
    surfaceContainerHigh = Color(0xFF24222C), surfaceVariant = Color(0xFF2B2935),
    onSurfaceVariant = Color(0xFFB7B3C2), outlineVariant = Color(0xFF3A3746),
    error = Color(0xFFFF6B7A),
)

private val NewYearScheme = darkColorScheme(
    primary = Color(0xFFFFD166), onPrimary = Color(0xFF2A1400),
    primaryContainer = Color(0xFF5A1A1F), onPrimaryContainer = Color(0xFFFFE7B0),
    secondary = Color(0xFF6BCB77), onSecondary = Color(0xFF062010),
    secondaryContainer = Color(0xFF1D4D2A), onSecondaryContainer = Color(0xFFD6F5DC),
    tertiary = Color(0xFFFF6B6B), onTertiary = Color(0xFF2A0606),
    background = Color(0xFF14080A), onBackground = Color(0xFFFFF4E6),
    surface = Color(0xFF1E0E11), onSurface = Color(0xFFFFF4E6),
    surfaceContainerHigh = Color(0xFF2A1518), surfaceVariant = Color(0xFF3A1D22),
    onSurfaceVariant = Color(0xFFE6C9A8), outlineVariant = Color(0xFF5A2A30),
    error = Color(0xFFFF8A8A),
)

private val WinterScheme = darkColorScheme(
    primary = Color(0xFF7DD3FC), onPrimary = Color(0xFF062033),
    primaryContainer = Color(0xFF1E3A5F), onPrimaryContainer = Color(0xFFDDF3FF),
    secondary = Color(0xFFA5B4FC), onSecondary = Color(0xFF141B3D),
    secondaryContainer = Color(0xFF2A2F55), onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFFBAE6FD), onTertiary = Color(0xFF0B2530),
    background = Color(0xFF0B1220), onBackground = Color(0xFFEAF4FF),
    surface = Color(0xFF111A2B), onSurface = Color(0xFFEAF4FF),
    surfaceContainerHigh = Color(0xFF17233A), surfaceVariant = Color(0xFF1B2A44),
    onSurfaceVariant = Color(0xFFB4C7DD), outlineVariant = Color(0xFF2C3E5E),
    error = Color(0xFFFF8A9A),
)

private val GtaScheme = darkColorScheme(
    primary = Color(0xFFFFD400), onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF3A3000), onPrimaryContainer = Color(0xFFFFE97A),
    secondary = Color(0xFFFF5A36), onSecondary = Color(0xFF000000),
    tertiary = Color(0xFF3EC9FF), onTertiary = Color(0xFF001018),
    background = Color(0xFF0B0B10), onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF14141C), onSurface = Color(0xFFF2F2F5),
    surfaceContainerHigh = Color(0xFF1E1E28), surfaceVariant = Color(0xFF26262F),
    onSurfaceVariant = Color(0xFFB8B8C4), outlineVariant = Color(0xFF3A3A46),
    error = Color(0xFFFF5A5F),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF7A3FB0), onPrimary = Color.White,
    primaryContainer = Color(0xFFEBD6FF), onPrimaryContainer = Color(0xFF2A0050),
    secondary = Color(0xFF6A5A7A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0DCFF), onSecondaryContainer = Color(0xFF241630),
    tertiary = Color(0xFFA1485A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9DE), onTertiaryContainer = Color(0xFF400016),
    background = Color(0xFFFCF7FF), onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFCF7FF), onSurface = Color(0xFF1D1B20),
    surfaceVariant = Color(0xFFEBDDF5), onSurfaceVariant = Color(0xFF4A4455),
    outline = Color(0xFF7C7587),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFD8B5FF), onPrimary = Color(0xFF3C0C68),
    primaryContainer = Color(0xFF55248A), onPrimaryContainer = Color(0xFFF0DBFF),
    secondary = Color(0xFFD2C1DD), onSecondary = Color(0xFF372C40),
    secondaryContainer = Color(0xFF4E4158), onSecondaryContainer = Color(0xFFF0DCFF),
    tertiary = Color(0xFFFFB1C0), onTertiary = Color(0xFF5E1129),
    tertiaryContainer = Color(0xFF7A2C40), onTertiaryContainer = Color(0xFFFFD9DE),
    background = Color(0xFF151218), onBackground = Color(0xFFE7E0E8),
    surface = Color(0xFF151218), onSurface = Color(0xFFE7E0E8),
    surfaceVariant = Color(0xFF4A4455), onSurfaceVariant = Color(0xFFCCC2DC),
    outline = Color(0xFF968DA0),
)

/** Крупные заголовки и плотные формы, как в Material 3 Expressive. */
private val BaseType = Typography()
val DroidTypography = Typography(
    displaySmall = BaseType.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLarge = BaseType.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineSmall = BaseType.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = BaseType.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = BaseType.titleMedium.copy(fontWeight = FontWeight.Medium),
)

/** Мягкие, сильно скруглённые формы. Кнопки и чипы — полностью круглые (пилюли). */
val DroidShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(40.dp),
)

@Composable
fun DroidStoreTheme(content: @Composable () -> Unit) {
    val dark = when (ThemeSettings.mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val colors = when {
        ThemeSettings.gta -> GtaScheme
        ThemeSettings.newYear -> NewYearScheme
        ThemeSettings.winter -> WinterScheme
        ThemeSettings.graphite && !(ThemeSettings.dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) -> GraphiteScheme
        ThemeSettings.vice -> ViceScheme
        ThemeSettings.dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(colorScheme = colors, shapes = DroidShapes, typography = DroidTypography) {
        val baseDensity = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides colors.onBackground,
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                baseDensity.density,
                baseDensity.fontScale * ThemeSettings.fontScale,
            ),
            content = content,
        )
    }
}

/** Кисть фона за всеми экранами в зависимости от выбранного стиля. */
fun backgroundBrush(): androidx.compose.ui.graphics.Brush {
    if (ThemeSettings.newYear) {
        return androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF3A0E14), androidx.compose.ui.graphics.Color(0xFF0F2A1A)))
    }
    if (ThemeSettings.winter) {
        return androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF13233D), androidx.compose.ui.graphics.Color(0xFF0B1220)))
    }
    return when (ThemeSettings.bgStyle) {
        "signature" -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF2A1A4A), androidx.compose.ui.graphics.Color(0xFF1B1530), androidx.compose.ui.graphics.Color(0xFF121018)))
        "violet" -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF2E1B52), androidx.compose.ui.graphics.Color(0xFF141318)))
        "midnight" -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF0E1B33), androidx.compose.ui.graphics.Color(0xFF0B0C12)))
        "sunset" -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF3A1F33), androidx.compose.ui.graphics.Color(0xFF141318)))
        "plain" -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF141318), androidx.compose.ui.graphics.Color(0xFF141318)))
        else -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF221D2E), androidx.compose.ui.graphics.Color(0xFF141318)))
    }
}
