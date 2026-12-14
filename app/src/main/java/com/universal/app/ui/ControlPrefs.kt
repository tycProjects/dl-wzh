package com.universal.app.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.universal.app.data.NesInputState

/** Réglages des commandes tactiles, persistés et appliqués en direct. */
object ControlPrefs {
    var scale by mutableFloatStateOf(1f)
    var opacity by mutableFloatStateOf(0.75f)
    var haptics by mutableStateOf(true)

    /** Manette : inverse les boutons A et B de la NES (appliqué dans InputBridge). */
    var swapAB: Boolean
        get() = NesInputState.swapAB
        set(value) { NesInputState.swapAB = value }

    private const val FILE = "universal_ui"

    fun load(context: Context) {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        scale = p.getFloat("scale", 1f).coerceIn(0.8f, 1.3f)
        opacity = p.getFloat("opacity", 0.75f).coerceIn(0.3f, 1f)
        haptics = p.getBoolean("haptics", true)
        swapAB = p.getBoolean("swapAB", false)
    }

    fun save(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putFloat("scale", scale)
            .putFloat("opacity", opacity)
            .putBoolean("haptics", haptics)
            .putBoolean("swapAB", swapAB)
            .apply()
    }
}
