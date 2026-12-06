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
import com.example.data.ForgeThemeStyle

@Immutable
data class ForgeGlassTokens(
    val style: ForgeThemeStyle,
    val isGlass: Boolean,
    val isDark: Boolean,
    val backdropGradient: List<Color>,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbAccent: Color,
    val glassFill: Color,
    val glassFillElevated: Color,
    val navPillFill: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val specularHighlight: Color,
    val useHardwareBlur: Boolean
)

val LocalForgeGlassTokens = staticCompositionLocalOf {
    ForgeGlassTokens(
        style = ForgeThemeStyle.LIQUID_GLASS,
        isGlass = true,
        isDark = true,
        backdropGradient = listOf(LiquidBgDeep, LiquidBgMid, LiquidBgDeep),
        orbPrimary = Color(0x5522D3EE),
        orbSecondary = Color(0x4D3EF2C8),
        orbAccent = Color(0x3B5B7CFA),
        glassFill = Color(0x7312223C),
        glassFillElevated = Color(0x991A3052),
        navPillFill = Color(0xB8111F38),
        borderTop = Color(0x61FFFFFF),
        borderBottom = Color(0x1E6EE7FF),
        specularHighlight = Color(0x28FFFFFF),
        useHardwareBlur = true
    )
}

private val LiquidGlassColorScheme = darkColorScheme(
    primary = LiquidMint,
    onPrimary = LiquidOnMint,
    primaryContainer = LiquidMintContainer,
    onPrimaryContainer = LiquidOnMintContainer,
    secondary = LiquidAmberGlow,
    onSecondary = ForgeOnAmber,
    secondaryContainer = ForgeAmberContainer,
    onSecondaryContainer = ForgeOnAmberContainer,
    tertiary = LiquidSky,
    onTertiary = LiquidOnSky,
    tertiaryContainer = LiquidSkyContainer,
    onTertiaryContainer = ForgeOnCyanContainer,
    background = LiquidBgDeep,
    onBackground = LiquidTextLight,
    surface = LiquidSurface,
    onSurface = LiquidTextLight,
    surfaceVariant = LiquidSurfaceElevated,
    onSurfaceVariant = LiquidTextMuted,
    surfaceContainerLowest = LiquidBgDeep,
    surfaceContainerLow = LiquidBgMid,
    surfaceContainer = LiquidSurface,
    surfaceContainerHigh = LiquidSurfaceElevated,
    outline = LiquidOutline,
    outlineVariant = Color(0x29FFFFFF),
    error = ForgeErrorDark,
    errorContainer = ForgeErrorContainerDark
)

private val AuroraLightColorScheme = lightColorScheme(
    primary = AuroraTeal,
    onPrimary = AuroraSurface,
    primaryContainer = AuroraTealContainer,
    onPrimaryContainer = AuroraOnTealContainer,
    secondary = AuroraBlue,
    onSecondary = AuroraSurface,
    secondaryContainer = AuroraBlueContainer,
    onSecondaryContainer = AuroraOnBlueContainer,
    tertiary = AuroraAmber,
    onTertiary = AuroraSurface,
    tertiaryContainer = Color(0xFFFFE4C4),
    onTertiaryContainer = Color(0xFF3D1C00),
    background = AuroraBg,
    onBackground = AuroraTextDark,
    surface = AuroraSurface,
    onSurface = AuroraTextDark,
    surfaceVariant = AuroraSurfaceVariant,
    onSurfaceVariant = AuroraTextMuted,
    surfaceContainerLowest = AuroraSurface,
    surfaceContainerLow = AuroraBgSoft,
    surfaceContainer = AuroraSurfaceVariant,
    surfaceContainerHigh = Color(0xFFD7E4F4),
    outline = AuroraOutline,
    outlineVariant = Color(0x337B93B4),
    error = ForgeErrorLight,
    errorContainer = ForgeErrorContainerLight
)

private val CyberAmethystColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = CyberOnCyan,
    primaryContainer = CyberCyanContainer,
    onPrimaryContainer = CyberOnCyanContainer,
    secondary = CyberViolet,
    onSecondary = Color(0xFF28084B),
    secondaryContainer = CyberVioletContainer,
    onSecondaryContainer = CyberOnVioletContainer,
    tertiary = LiquidMint,
    onTertiary = LiquidOnMint,
    tertiaryContainer = LiquidMintContainer,
    onTertiaryContainer = LiquidOnMintContainer,
    background = CyberBg,
    onBackground = CyberTextLight,
    surface = CyberSurface,
    onSurface = CyberTextLight,
    surfaceVariant = CyberSurfaceElevated,
    onSurfaceVariant = CyberTextMuted,
    surfaceContainerLowest = CyberBg,
    surfaceContainerLow = CyberBgMid,
    surfaceContainer = CyberSurface,
    surfaceContainerHigh = CyberSurfaceElevated,
    outline = CyberOutline,
    outlineVariant = Color(0x29E0B3FF),
    error = ForgeErrorDark,
    errorContainer = ForgeErrorContainerDark
)

private val ObsidianProColorScheme = darkColorScheme(
    primary = ForgeEmerald,
    onPrimary = ForgeOnEmerald,
    primaryContainer = ForgeEmeraldContainer,
    onPrimaryContainer = ForgeOnEmeraldContainer,
    secondary = ForgeAmber,
    onSecondary = ForgeOnAmber,
    secondaryContainer = ForgeAmberContainer,
    onSecondaryContainer = ForgeOnAmberContainer,
    tertiary = ForgeCyan,
    onTertiary = ForgeOnCyan,
    tertiaryContainer = ForgeCyanContainer,
    onTertiaryContainer = ForgeOnCyanContainer,
    background = ForgeObsidian,
    onBackground = ForgeTextLight,
    surface = ForgeCarbon,
    onSurface = ForgeTextLight,
    surfaceVariant = ForgeElevated,
    onSurfaceVariant = ForgeTextMuted,
    surfaceContainerLowest = ForgeObsidian,
    surfaceContainerLow = ForgeCarbon,
    surfaceContainer = ForgeElevated,
    surfaceContainerHigh = ForgeSurfaceHigh,
    outline = ForgeOutlineDark,
    outlineVariant = ForgeOutlineDark,
    error = ForgeErrorDark,
    errorContainer = ForgeErrorContainerDark
)

val ForgeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ForgeApkTheme(
    themeStyle: ForgeThemeStyle = ForgeThemeStyle.LIQUID_GLASS,
    enableHardwareBlur: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        ForgeThemeStyle.LIQUID_GLASS -> LiquidGlassColorScheme
        ForgeThemeStyle.AURORA_LIGHT -> AuroraLightColorScheme
        ForgeThemeStyle.CYBER_AMETHYST -> CyberAmethystColorScheme
        ForgeThemeStyle.OBSIDIAN_PRO -> ObsidianProColorScheme
    }

    val glassTokens = when (themeStyle) {
        ForgeThemeStyle.LIQUID_GLASS -> ForgeGlassTokens(
            style = themeStyle,
            isGlass = true,
            isDark = true,
            backdropGradient = listOf(Color(0xFF050B16), Color(0xFF0B182E), Color(0xFF06101E)),
            orbPrimary = Color(0x6122D3EE),
            orbSecondary = Color(0x523EF2C8),
            orbAccent = Color(0x454F7BFF),
            glassFill = Color(0x7012223C),
            glassFillElevated = Color(0x941A2E4F),
            navPillFill = Color(0xBD0F1D34),
            borderTop = Color(0x66FFFFFF),
            borderBottom = Color(0x246EE7FF),
            specularHighlight = Color(0x24FFFFFF),
            useHardwareBlur = enableHardwareBlur
        )

        ForgeThemeStyle.AURORA_LIGHT -> ForgeGlassTokens(
            style = themeStyle,
            isGlass = true,
            isDark = false,
            backdropGradient = listOf(Color(0xFFEAF2FC), Color(0xFFF6F9FF), Color(0xFFE7F6F2)),
            orbPrimary = Color(0x557AD8FF),
            orbSecondary = Color(0x4D7CF0CC),
            orbAccent = Color(0x3FA5B4FC),
            glassFill = Color(0xBDFFFFFF),
            glassFillElevated = Color(0xDCFFFFFF),
            navPillFill = Color(0xDCFFFFFF),
            borderTop = Color(0xF5FFFFFF),
            borderBottom = Color(0x3D64748B),
            specularHighlight = Color(0x66FFFFFF),
            useHardwareBlur = enableHardwareBlur
        )

        ForgeThemeStyle.CYBER_AMETHYST -> ForgeGlassTokens(
            style = themeStyle,
            isGlass = true,
            isDark = true,
            backdropGradient = listOf(Color(0xFF080514), Color(0xFF160E30), Color(0xFF0A081A)),
            orbPrimary = Color(0x5CA855F7),
            orbSecondary = Color(0x4D22E6FF),
            orbAccent = Color(0x3DEC4899),
            glassFill = Color(0x731C143B),
            glassFillElevated = Color(0x99271C52),
            navPillFill = Color(0xBD150E2E),
            borderTop = Color(0x61F0D9FF),
            borderBottom = Color(0x2828E7FF),
            specularHighlight = Color(0x22FFFFFF),
            useHardwareBlur = enableHardwareBlur
        )

        ForgeThemeStyle.OBSIDIAN_PRO -> ForgeGlassTokens(
            style = themeStyle,
            isGlass = false,
            isDark = true,
            backdropGradient = listOf(ForgeObsidian, Color(0xFF0F141C), ForgeObsidian),
            orbPrimary = Color(0x1400E5A3),
            orbSecondary = Color(0x104FD8EB),
            orbAccent = Color(0x0DFFB347),
            glassFill = ForgeCarbon,
            glassFillElevated = ForgeElevated,
            navPillFill = ForgeElevated,
            borderTop = ForgeOutlineDark,
            borderBottom = ForgeOutlineDark,
            specularHighlight = Color.Transparent,
            useHardwareBlur = false
        )
    }

    CompositionLocalProvider(LocalForgeGlassTokens provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ForgeShapes,
            content = content
        )
    }
}
