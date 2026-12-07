package com.latikey.keyboard.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable

enum class ThemeMode { SYSTEM, DARK, LIGHT }

enum class KeyKind { NORMAL, FUNCTION, ACTIVE }

/**
 * Paleta completa del teclado. Hay cuatro: oscuro y claro, cada uno en versión
 * sólida (estilo iOS) y en versión cristal (translúcida, con borde luminoso).
 */
data class KeyboardTheme(
    val name: String,
    val glass: Boolean,
    val blur: Boolean,
    val background: Int,
    val backgroundNoBlur: Int,
    val key: Int,
    val keyBottom: Int,
    val keyPressed: Int,
    val function: Int,
    val functionBottom: Int,
    val functionPressed: Int,
    val active: Int,
    val activePressed: Int,
    val activeIcon: Int,
    val keyText: Int,
    val suggestionText: Int,
    val divider: Int,
    val popupBackground: Int,
    val stroke: Int,
) {

    /** Si el desenfoque no está disponible, el cristal usa un fondo más opaco para que se lea bien. */
    fun forBlur(blurAvailable: Boolean): KeyboardTheme = copy(
        blur = glass && blurAvailable,
        background = if (glass && !blurAvailable) backgroundNoBlur else background,
    )

    fun keyBackground(kind: KeyKind, radiusPx: Float, strokePx: Int): StateListDrawable {
        val (top, bottom, pressed) = when (kind) {
            KeyKind.NORMAL -> Triple(key, keyBottom, keyPressed)
            KeyKind.FUNCTION -> Triple(function, functionBottom, functionPressed)
            KeyKind.ACTIVE -> Triple(active, active, activePressed)
        }
        fun shape(a: Int, b: Int) = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(a, b),
        ).apply {
            cornerRadius = radiusPx
            if (glass) setStroke(strokePx, stroke)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(pressed, pressed))
            addState(intArrayOf(), shape(top, bottom))
        }
    }

    companion object {
        val DARK = KeyboardTheme(
            name = "dark", glass = false, blur = false,
            background = 0xFF1C1C1E.toInt(), backgroundNoBlur = 0xFF1C1C1E.toInt(),
            key = 0xFF3A3A3C.toInt(), keyBottom = 0xFF3A3A3C.toInt(), keyPressed = 0xFF636366.toInt(),
            function = 0xFF2C2C2E.toInt(), functionBottom = 0xFF2C2C2E.toInt(),
            functionPressed = 0xFF636366.toInt(),
            active = 0xFFE5E5EA.toInt(), activePressed = 0xFFC7C7CC.toInt(),
            activeIcon = 0xFF1C1C1E.toInt(),
            keyText = 0xFFFFFFFF.toInt(), suggestionText = 0xFFE5E5EA.toInt(),
            divider = 0xFF3A3A3C.toInt(), popupBackground = 0xFF2C2C2E.toInt(), stroke = 0,
        )

        /** Réplica del teclado claro de iOS: teclas blancas sobre gris suave. */
        val LIGHT = KeyboardTheme(
            name = "light", glass = false, blur = false,
            background = 0xFFE1E3E7.toInt(), backgroundNoBlur = 0xFFE1E3E7.toInt(),
            key = 0xFFFFFFFF.toInt(), keyBottom = 0xFFFFFFFF.toInt(), keyPressed = 0xFFC9CCD3.toInt(),
            function = 0xFFFFFFFF.toInt(), functionBottom = 0xFFFFFFFF.toInt(),
            functionPressed = 0xFFC9CCD3.toInt(),
            active = 0xFFFFFFFF.toInt(), activePressed = 0xFFC9CCD3.toInt(),
            activeIcon = 0xFF000000.toInt(),
            keyText = 0xFF000000.toInt(), suggestionText = 0xFF3C3C43.toInt(),
            divider = 0xFFC4C7CE.toInt(), popupBackground = 0xFFFFFFFF.toInt(), stroke = 0,
        )

        val DARK_GLASS = KeyboardTheme(
            name = "dark-glass", glass = true, blur = false,
            background = 0x8C0B0B0F.toInt(), backgroundNoBlur = 0xEB1C1C1E.toInt(),
            key = 0x3DFFFFFF, keyBottom = 0x1FFFFFFF, keyPressed = 0x70FFFFFF,
            function = 0x2EFFFFFF, functionBottom = 0x14FFFFFF, functionPressed = 0x70FFFFFF,
            active = 0xE6FFFFFF.toInt(), activePressed = 0xBFFFFFFF.toInt(),
            activeIcon = 0xFF1C1C1E.toInt(),
            keyText = 0xFFFFFFFF.toInt(), suggestionText = 0xFFF2F2F7.toInt(),
            divider = 0x40FFFFFF, popupBackground = 0xF02C2C2E.toInt(), stroke = 0x4DFFFFFF,
        )

        val LIGHT_GLASS = KeyboardTheme(
            name = "light-glass", glass = true, blur = false,
            background = 0x8CF2F3F7.toInt(), backgroundNoBlur = 0xEBE1E3E7.toInt(),
            key = 0xB3FFFFFF.toInt(), keyBottom = 0x80FFFFFF.toInt(), keyPressed = 0xE6FFFFFF.toInt(),
            function = 0x99FFFFFF.toInt(), functionBottom = 0x66FFFFFF, functionPressed = 0xE6FFFFFF.toInt(),
            active = 0xF2FFFFFF.toInt(), activePressed = 0xCCFFFFFF.toInt(),
            activeIcon = 0xFF000000.toInt(),
            keyText = 0xFF000000.toInt(), suggestionText = 0xFF1C1C1E.toInt(),
            divider = 0x33000000, popupBackground = 0xF5FFFFFF.toInt(), stroke = 0xCCFFFFFF.toInt(),
        )

        fun resolve(
            context: Context,
            mode: ThemeMode,
            glass: Boolean,
            blurAvailable: Boolean,
        ): KeyboardTheme {
            val dark = when (mode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> {
                    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    night == Configuration.UI_MODE_NIGHT_YES
                }
            }
            val base = when {
                glass && dark -> DARK_GLASS
                glass -> LIGHT_GLASS
                dark -> DARK
                else -> LIGHT
            }
            return base.forBlur(blurAvailable)
        }
    }
}
