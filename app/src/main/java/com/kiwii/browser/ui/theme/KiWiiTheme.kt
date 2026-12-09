package com.kiwii.browser.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiwii.browser.data.model.CustomizationConfig
import com.kiwii.browser.data.model.FontStyleOption

val LocalCustomization = staticCompositionLocalOf { CustomizationConfig() }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KiWiiTheme(
    config: CustomizationConfig,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = config.darkThemeOverride ?: systemDark
    val context = LocalContext.current

    val baseScheme = when {
        config.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> expressiveDarkScheme(Color(config.seedColorHex))
        else -> expressiveLightScheme(Color(config.seedColorHex))
    }

    val finalScheme = baseScheme.let { scheme ->
        var s = scheme
        if (darkTheme && config.amoledPureBlack) {
            s = s.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0A0A),
                surfaceContainer = Color(0xFF121212)
            )
        }
        config.customAccentColorHex?.let {
            s = s.copy(primary = Color(it))
        }
        config.customBackgroundHex?.let {
            s = s.copy(background = Color(it), surface = Color(it))
        }
        s
    }

    val radius = config.cornerRadiusDp.dp
    val shapes = Shapes(
        extraSmall = RoundedCornerShape((radius * 0.35f).coerceAtLeast(2.dp)),
        small = RoundedCornerShape((radius * 0.55f).coerceAtLeast(2.dp)),
        medium = RoundedCornerShape((radius * 0.8f).coerceAtLeast(2.dp)),
        large = RoundedCornerShape(radius),
        extraLarge = RoundedCornerShape((radius * 1.3f).coerceAtMost(36.dp))
    )

    val fontFamily = when (config.fontStyle) {
        FontStyleOption.SYSTEM_SANS -> FontFamily.SansSerif
        FontStyleOption.EXPRESSIVE_SERIF -> FontFamily.Serif
        FontStyleOption.MONOSPACE -> FontFamily.Monospace
        FontStyleOption.ROUNDED_DISPLAY -> FontFamily.Cursive
    }

    val typography = Typography(
        headlineMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = 32.sp
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontSize = 13.sp,
            lineHeight = 19.sp
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    )

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density * config.uiDensityScale,
        fontScale = currentDensity.fontScale * config.uiDensityScale
    )

    CompositionLocalProvider(
        LocalCustomization provides config,
        LocalDensity provides scaledDensity
    ) {
        MaterialExpressiveTheme(
            colorScheme = finalScheme,
            shapes = shapes,
            typography = typography,
            motionScheme = if (config.expressiveMotionEnabled) {
                MotionScheme.expressive()
            } else {
                MotionScheme.standard()
            },
            content = content
        )
    }
}

private fun expressiveLightScheme(seed: Color): ColorScheme {
    return lightColorScheme(
        primary = seed,
        onPrimary = Color.White,
        primaryContainer = seed.copy(alpha = 0.18f),
        onPrimaryContainer = Color(0xFF102008),
        secondary = seed.copy(alpha = 0.78f),
        secondaryContainer = seed.copy(alpha = 0.14f),
        surface = Color(0xFFFBFDF8),
        background = Color(0xFFF7FAF2),
        surfaceContainer = Color(0xFFEEF3E6)
    )
}

private fun expressiveDarkScheme(seed: Color): ColorScheme {
    return darkColorScheme(
        primary = seed,
        onPrimary = Color(0xFF0A1405),
        primaryContainer = seed.copy(alpha = 0.25f),
        onPrimaryContainer = Color(0xFFE2F7D2),
        secondary = seed.copy(alpha = 0.8f),
        secondaryContainer = seed.copy(alpha = 0.20f),
        surface = Color(0xFF121510),
        background = Color(0xFF0E110C),
        surfaceContainer = Color(0xFF1B2018)
    )
}
