package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.model.AccentColorOption
import com.example.domain.model.AppThemeStyle
import com.example.domain.model.ThemeMode

val LocalReducedMotion = compositionLocalOf { false }

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ManOfFajarTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.MIDNIGHT_BLACK,
    themeMode: ThemeMode = ThemeMode.DARK,
    accentOption: AccentColorOption = AccentColorOption.GOLD_CRESCENT,
    reduceMotionOverride: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val systemScale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    val reducedMotion = reduceMotionOverride || systemScale == 0f

    val accent = Color(accentOption.hex)
    val targetScheme = buildColorScheme(themeStyle, isDark, accent)

    val animDuration = if (reducedMotion) 0 else 320
    val primary by animateColorAsState(targetScheme.primary, tween(animDuration), label = "primary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, tween(animDuration), label = "onPrimary")
    val background by animateColorAsState(targetScheme.background, tween(animDuration), label = "bg")
    val surface by animateColorAsState(targetScheme.surface, tween(animDuration), label = "surface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, tween(animDuration), label = "sv")
    val onBackground by animateColorAsState(targetScheme.onBackground, tween(animDuration), label = "onBg")
    val onSurface by animateColorAsState(targetScheme.onSurface, tween(animDuration), label = "onSurface")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        background = background,
        surface = surface,
        surfaceVariant = surfaceVariant,
        onBackground = onBackground,
        onSurface = onSurface
    )

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

private fun buildColorScheme(
    style: AppThemeStyle,
    isDark: Boolean,
    accent: Color
): ColorScheme {
    return when (style) {
        AppThemeStyle.MIDNIGHT_BLACK -> {
            if (isDark) {
                darkColorScheme(
                    primary = accent,
                    onPrimary = Color(0xFF08090B),
                    primaryContainer = accent.copy(alpha = 0.18f),
                    onPrimaryContainer = accent,
                    secondary = MidnightOnBg,
                    onSecondary = MidnightBg,
                    secondaryContainer = MidnightSurfaceElevated,
                    onSecondaryContainer = MidnightOnBg,
                    tertiary = EmeraldBright,
                    background = MidnightBg,
                    onBackground = MidnightOnBg,
                    surface = MidnightSurface,
                    onSurface = MidnightOnBg,
                    surfaceVariant = MidnightSurfaceElevated,
                    onSurfaceVariant = MidnightOnSurfaceMuted,
                    outline = MidnightOutline,
                    error = StatusMissed
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF111318),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFE7EAF0),
                    onPrimaryContainer = Color(0xFF111318),
                    secondary = accent,
                    onSecondary = Color(0xFF0A0A0C),
                    background = PureWhiteBg,
                    onBackground = PureWhiteOnBg,
                    surface = PureWhiteSurface,
                    onSurface = PureWhiteOnBg,
                    surfaceVariant = PureWhiteSurfaceElevated,
                    onSurfaceVariant = PureWhiteOnSurfaceMuted,
                    outline = PureWhiteOutline,
                    error = StatusMissed
                )
            }
        }

        AppThemeStyle.PURE_WHITE -> {
            if (!isDark) {
                lightColorScheme(
                    primary = Color(0xFF0B0D11),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFECEFF4),
                    onPrimaryContainer = Color(0xFF0B0D11),
                    secondary = accent,
                    onSecondary = Color.Black,
                    secondaryContainer = Color(0xFFF3F4F6),
                    onSecondaryContainer = Color(0xFF111318),
                    tertiary = EmeraldPrimary,
                    background = Color(0xFFFFFFFF),
                    onBackground = Color(0xFF090A0D),
                    surface = Color(0xFFF9FAFB),
                    onSurface = Color(0xFF090A0D),
                    surfaceVariant = Color(0xFFF1F3F6),
                    onSurfaceVariant = Color(0xFF4B5563),
                    outline = Color(0xFFE5E7EB),
                    error = StatusMissed
                )
            } else {
                darkColorScheme(
                    primary = Color(0xFFF9FAFB),
                    onPrimary = Color(0xFF0A0B0E),
                    primaryContainer = Color(0xFF232730),
                    onPrimaryContainer = Color(0xFFF9FAFB),
                    secondary = accent,
                    onSecondary = Color.Black,
                    background = Color(0xFF0B0D11),
                    onBackground = Color(0xFFF9FAFB),
                    surface = Color(0xFF13161C),
                    onSurface = Color(0xFFF9FAFB),
                    surfaceVariant = Color(0xFF1C2029),
                    onSurfaceVariant = Color(0xFF9CA3AF),
                    outline = Color(0xFF2D3340),
                    error = StatusMissed
                )
            }
        }

        AppThemeStyle.ROYAL_RED -> {
            if (isDark) {
                darkColorScheme(
                    primary = RoyalRedBright,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFF3E1116),
                    onPrimaryContainer = Color(0xFFFFD9DC),
                    secondary = accent,
                    onSecondary = Color.Black,
                    secondaryContainer = Color(0xFF241214),
                    onSecondaryContainer = Color(0xFFF5E6E8),
                    background = RoyalRedDarkBg,
                    onBackground = Color(0xFFFAF5F6),
                    surface = RoyalRedDarkSurface,
                    onSurface = Color(0xFFFAF5F6),
                    surfaceVariant = Color(0xFF241316),
                    onSurfaceVariant = Color(0xFFC2A7AA),
                    outline = Color(0xFF3B2024),
                    error = Color(0xFFFF6B6B)
                )
            } else {
                lightColorScheme(
                    primary = RoyalRedPrimary,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFCE4E6),
                    onPrimaryContainer = Color(0xFF6B0B13),
                    secondary = accent,
                    onSecondary = Color.Black,
                    background = RoyalRedLightBg,
                    onBackground = Color(0xFF1C0D0F),
                    surface = RoyalRedLightSurface,
                    onSurface = Color(0xFF1C0D0F),
                    surfaceVariant = Color(0xFFF6EAEC),
                    onSurfaceVariant = Color(0xFF6B4C50),
                    outline = Color(0xFFE6D0D3),
                    error = StatusMissed
                )
            }
        }

        AppThemeStyle.EMERALD_GREEN -> {
            if (isDark) {
                darkColorScheme(
                    primary = EmeraldBright,
                    onPrimary = Color(0xFF031A11),
                    primaryContainer = Color(0xFF0C3828),
                    onPrimaryContainer = Color(0xFFD1FAE5),
                    secondary = accent,
                    onSecondary = Color.Black,
                    secondaryContainer = Color(0xFF12231B),
                    onSecondaryContainer = Color(0xFFE2F5EC),
                    background = EmeraldDarkBg,
                    onBackground = Color(0xFFF3FAF7),
                    surface = EmeraldDarkSurface,
                    onSurface = Color(0xFFF3FAF7),
                    surfaceVariant = Color(0xFF15261E),
                    onSurfaceVariant = Color(0xFF9BC2B0),
                    outline = Color(0xFF213C2F),
                    error = StatusMissed
                )
            } else {
                lightColorScheme(
                    primary = EmeraldPrimary,
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFD7F3E7),
                    onPrimaryContainer = Color(0xFF06402B),
                    secondary = accent,
                    onSecondary = Color.Black,
                    background = EmeraldLightBg,
                    onBackground = Color(0xFF081C15),
                    surface = EmeraldLightSurface,
                    onSurface = Color(0xFF081C15),
                    surfaceVariant = Color(0xFFE8F4EE),
                    onSurfaceVariant = Color(0xFF3E6354),
                    outline = Color(0xFFCDE2D8),
                    error = StatusMissed
                )
            }
        }
    }
}
