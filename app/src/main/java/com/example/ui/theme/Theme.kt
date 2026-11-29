package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
import com.example.domain.model.ThemeMode

@Immutable
data class IqEditExtraColors(
    val sidebarBackground: Color,
    val cardElevated: Color,
    val subtleBorder: Color,
    val userBubble: Color,
    val assistantBubble: Color,
    val codeBackground: Color,
    val codeHeader: Color,
    val mutedText: Color,
    val emeraldGlow: Color,
    val warningBannerBg: Color,
    val warningBannerText: Color,
    val isDark: Boolean
)

val LocalIqEditColors = staticCompositionLocalOf {
    IqEditExtraColors(
        sidebarBackground = PureBlack,
        cardElevated = DarkSurfaceElevated,
        subtleBorder = DarkBorder,
        userBubble = DeepForestGreen,
        assistantBubble = DarkSurface,
        codeBackground = PureBlack,
        codeHeader = Color(0xFF151E17),
        mutedText = MutedTextDark,
        emeraldGlow = PrimaryGreen.copy(alpha = 0.16f),
        warningBannerBg = WarningContainerDark,
        warningBannerText = Color(0xFFFCD34D),
        isDark = true
    )
}

private val IqEditDarkColorScheme = darkColorScheme(
    primary = PrimaryGreen,
    onPrimary = PureBlack,
    primaryContainer = DeepForestGreen,
    onPrimaryContainer = Color(0xFFB7F7DC),
    secondary = DarkGreen,
    onSecondary = PureWhite,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = LightGray,
    tertiary = PrimaryGreenGlow,
    onTertiary = PureBlack,
    background = DarkBackground,
    onBackground = PureWhite,
    surface = DarkSurface,
    onSurface = PureWhite,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = LightGray,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1D271F),
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val IqEditLightColorScheme = lightColorScheme(
    primary = DarkGreen,
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = PrimaryGreen,
    onSecondary = PureBlack,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightInk,
    tertiary = Color(0xFF059669),
    onTertiary = PureWhite,
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedTextLight,
    outline = LightBorder,
    outlineVariant = Color(0xFFE5ECE8),
    error = Color(0xFFDC2626),
    onError = PureWhite,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val IqEditShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun IqEditTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) IqEditDarkColorScheme else IqEditLightColorScheme

    val extraColors = if (useDark) {
        IqEditExtraColors(
            sidebarBackground = PureBlack,
            cardElevated = DarkSurfaceElevated,
            subtleBorder = DarkBorder,
            userBubble = DeepForestGreen,
            assistantBubble = DarkSurface,
            codeBackground = PureBlack,
            codeHeader = Color(0xFF151E17),
            mutedText = MutedTextDark,
            emeraldGlow = PrimaryGreen.copy(alpha = 0.16f),
            warningBannerBg = WarningContainerDark,
            warningBannerText = Color(0xFFFCD34D),
            isDark = true
        )
    } else {
        IqEditExtraColors(
            sidebarBackground = Color(0xFFF0F5F2),
            cardElevated = LightSurface,
            subtleBorder = LightBorder,
            userBubble = Color(0xFFD6F5E8),
            assistantBubble = LightSurface,
            codeBackground = Color(0xFF0D1310),
            codeHeader = Color(0xFF18221D),
            mutedText = MutedTextLight,
            emeraldGlow = PrimaryGreen.copy(alpha = 0.14f),
            warningBannerBg = Color(0xFFFEF3C7),
            warningBannerText = Color(0xFF92400E),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalIqEditColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = IqEditTypography,
            shapes = IqEditShapes,
            content = content
        )
    }
}
