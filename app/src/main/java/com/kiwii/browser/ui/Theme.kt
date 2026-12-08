package com.kiwii.browser.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.kiwii.browser.data.Customization

/** The live customization, readable from any composable. */
val LocalCustom = staticCompositionLocalOf { Customization() }

fun Long.toColor(): Color = Color(this.toInt())
fun Color.toLong(): Long = this.toArgb().toLong() and 0xFFFFFFFFL

/** Shape for a component, honouring the round/cut corner style. */
fun cornerShape(c: Customization, radius: Int): Shape =
    if (c.cornerStyle == "cut") CutCornerShape(radius.dp) else RoundedCornerShape(radius.dp)

// ---------------------------------------------------------------------------- palette generation

object Palette {

    private fun hsl(h: Float, s: Float, l: Float): Color {
        val hh = ((h % 360f) + 360f) % 360f
        return Color(ColorUtils.HSLToColor(floatArrayOf(hh, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))
    }

    fun scheme(seed: Color, dark: Boolean, style: String): ColorScheme {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed.toArgb(), hsl)
        val h = hsl[0]
        val s = when (style) {
            "vibrant" -> maxOf(hsl[1], 0.85f)
            "muted" -> hsl[1] * 0.45f
            "mono" -> 0.03f
            else -> hsl[1].coerceIn(0.45f, 0.8f)
        }
        val s2 = if (style == "mono") 0.03f else s * 0.45f
        val s3 = if (style == "mono") 0.03f else s * 0.7f
        val ht = h + 60f
        val n = if (style == "mono") 0.0f else (s * 0.16f).coerceIn(0.02f, 0.14f)

        return if (!dark) lightColorScheme(
            primary = hsl(h, s, 0.38f), onPrimary = Color.White,
            primaryContainer = hsl(h, s, 0.88f), onPrimaryContainer = hsl(h, s, 0.10f),
            inversePrimary = hsl(h, s, 0.78f),
            secondary = hsl(h, s2, 0.40f), onSecondary = Color.White,
            secondaryContainer = hsl(h, s2, 0.88f), onSecondaryContainer = hsl(h, s2, 0.10f),
            tertiary = hsl(ht, s3, 0.40f), onTertiary = Color.White,
            tertiaryContainer = hsl(ht, s3, 0.88f), onTertiaryContainer = hsl(ht, s3, 0.10f),
            background = hsl(h, n, 0.98f), onBackground = hsl(h, n, 0.10f),
            surface = hsl(h, n, 0.98f), onSurface = hsl(h, n, 0.10f),
            surfaceVariant = hsl(h, n * 1.4f, 0.90f), onSurfaceVariant = hsl(h, n * 1.2f, 0.28f),
            surfaceTint = hsl(h, s, 0.38f),
            inverseSurface = hsl(h, n, 0.20f), inverseOnSurface = hsl(h, n, 0.95f),
            outline = hsl(h, n * 1.2f, 0.46f), outlineVariant = hsl(h, n * 1.2f, 0.80f),
            surfaceBright = hsl(h, n, 0.98f), surfaceDim = hsl(h, n, 0.86f),
            surfaceContainerLowest = Color.White, surfaceContainerLow = hsl(h, n, 0.96f),
            surfaceContainer = hsl(h, n, 0.94f), surfaceContainerHigh = hsl(h, n, 0.92f),
            surfaceContainerHighest = hsl(h, n, 0.90f),
        ) else darkColorScheme(
            primary = hsl(h, s, 0.78f), onPrimary = hsl(h, s, 0.16f),
            primaryContainer = hsl(h, s, 0.26f), onPrimaryContainer = hsl(h, s, 0.90f),
            inversePrimary = hsl(h, s, 0.38f),
            secondary = hsl(h, s2, 0.78f), onSecondary = hsl(h, s2, 0.16f),
            secondaryContainer = hsl(h, s2, 0.26f), onSecondaryContainer = hsl(h, s2, 0.90f),
            tertiary = hsl(ht, s3, 0.78f), onTertiary = hsl(ht, s3, 0.16f),
            tertiaryContainer = hsl(ht, s3, 0.26f), onTertiaryContainer = hsl(ht, s3, 0.90f),
            background = hsl(h, n, 0.07f), onBackground = hsl(h, n, 0.90f),
            surface = hsl(h, n, 0.07f), onSurface = hsl(h, n, 0.90f),
            surfaceVariant = hsl(h, n * 1.4f, 0.22f), onSurfaceVariant = hsl(h, n * 1.2f, 0.78f),
            surfaceTint = hsl(h, s, 0.78f),
            inverseSurface = hsl(h, n, 0.90f), inverseOnSurface = hsl(h, n, 0.18f),
            outline = hsl(h, n * 1.2f, 0.58f), outlineVariant = hsl(h, n * 1.2f, 0.28f),
            surfaceBright = hsl(h, n, 0.22f), surfaceDim = hsl(h, n, 0.06f),
            surfaceContainerLowest = hsl(h, n, 0.04f), surfaceContainerLow = hsl(h, n, 0.10f),
            surfaceContainer = hsl(h, n, 0.13f), surfaceContainerHigh = hsl(h, n, 0.17f),
            surfaceContainerHighest = hsl(h, n, 0.21f),
        )
    }

    /** Colour roles the user may override one by one. */
    val roles: List<String> = listOf(
        "primary", "onPrimary", "primaryContainer", "secondary", "secondaryContainer",
        "tertiary", "tertiaryContainer", "background", "surface", "surfaceContainer",
        "surfaceContainerHigh", "onSurface", "outline", "error",
    )

    fun read(cs: ColorScheme, role: String): Color = when (role) {
        "primary" -> cs.primary
        "onPrimary" -> cs.onPrimary
        "primaryContainer" -> cs.primaryContainer
        "secondary" -> cs.secondary
        "secondaryContainer" -> cs.secondaryContainer
        "tertiary" -> cs.tertiary
        "tertiaryContainer" -> cs.tertiaryContainer
        "background" -> cs.background
        "surface" -> cs.surface
        "surfaceContainer" -> cs.surfaceContainer
        "surfaceContainerHigh" -> cs.surfaceContainerHigh
        "onSurface" -> cs.onSurface
        "outline" -> cs.outline
        "error" -> cs.error
        else -> cs.primary
    }

    fun applyOverrides(cs: ColorScheme, o: Map<String, Long>): ColorScheme {
        if (o.isEmpty()) return cs
        fun pick(role: String, fallback: Color) = o[role]?.toColor() ?: fallback
        return cs.copy(
            primary = pick("primary", cs.primary),
            onPrimary = pick("onPrimary", cs.onPrimary),
            primaryContainer = pick("primaryContainer", cs.primaryContainer),
            secondary = pick("secondary", cs.secondary),
            secondaryContainer = pick("secondaryContainer", cs.secondaryContainer),
            tertiary = pick("tertiary", cs.tertiary),
            tertiaryContainer = pick("tertiaryContainer", cs.tertiaryContainer),
            background = pick("background", cs.background),
            surface = pick("surface", cs.surface),
            surfaceContainer = pick("surfaceContainer", cs.surfaceContainer),
            surfaceContainerHigh = pick("surfaceContainerHigh", cs.surfaceContainerHigh),
            onSurface = pick("onSurface", cs.onSurface),
            outline = pick("outline", cs.outline),
            error = pick("error", cs.error),
        )
    }
}

// ---------------------------------------------------------------------------- shapes & type

private fun shapesFor(c: Customization) = Shapes(
    extraSmall = cornerShape(c, (c.radiusTab / 2).coerceAtLeast(2)),
    small = cornerShape(c, c.radiusTab),
    medium = cornerShape(c, c.radiusCard),
    large = cornerShape(c, c.radiusTile),
    extraLarge = cornerShape(c, c.radiusSheet),
)

private fun typographyFor(c: Customization): Typography {
    val family = when (c.fontFamily) {
        "sans" -> FontFamily.SansSerif
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "cursive" -> FontFamily.Cursive
        else -> FontFamily.Default
    }
    fun TextStyle.t(): TextStyle = copy(
        fontFamily = family,
        fontSize = fontSize * c.fontScale,
        lineHeight = lineHeight * c.fontScale,
        fontWeight = FontWeight(((fontWeight?.weight ?: 400) + (c.fontWeight - 400)).coerceIn(100, 900)),
        letterSpacing = if (c.letterSpacing == 0f) letterSpacing else (c.letterSpacing).sp,
    )
    val b = Typography()
    return Typography(
        displayLarge = b.displayLarge.t(), displayMedium = b.displayMedium.t(), displaySmall = b.displaySmall.t(),
        headlineLarge = b.headlineLarge.t(), headlineMedium = b.headlineMedium.t(), headlineSmall = b.headlineSmall.t(),
        titleLarge = b.titleLarge.t(), titleMedium = b.titleMedium.t(), titleSmall = b.titleSmall.t(),
        bodyLarge = b.bodyLarge.t(), bodyMedium = b.bodyMedium.t(), bodySmall = b.bodySmall.t(),
        labelLarge = b.labelLarge.t(), labelMedium = b.labelMedium.t(), labelSmall = b.labelSmall.t(),
    )
}

fun isDarkTheme(c: Customization, systemDark: Boolean) = when (c.themeMode) {
    "dark", "amoled" -> true
    "light" -> false
    else -> systemDark
}

@Composable
fun KiWiiTheme(c: Customization, content: @Composable () -> Unit) {
    val dark = isDarkTheme(c, isSystemInDarkTheme())
    val ctx = LocalContext.current

    var scheme = if (c.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else {
        Palette.scheme(c.seed.toColor(), dark, c.paletteStyle)
    }
    if (c.themeMode == "amoled") {
        scheme = scheme.copy(
            background = Color.Black, surface = Color.Black, surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF111111), surfaceContainerHigh = Color(0xFF181818),
            surfaceContainerHighest = Color(0xFF202020),
        )
    }
    scheme = Palette.applyOverrides(scheme, c.colorOverrides)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !dark
            ctrl.isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = if (c.motion == "standard") MotionScheme.standard() else MotionScheme.expressive(),
        shapes = shapesFor(c),
        typography = typographyFor(c),
        content = content,
    )
}
