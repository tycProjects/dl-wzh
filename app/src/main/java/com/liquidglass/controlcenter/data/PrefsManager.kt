package com.liquidglass.controlcenter.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ShadeStyle {
    LIQUID_GLASS,
    MATERIAL_3_EXPRESSIVE
}

data class GlassSettings(
    val shadeStyle: ShadeStyle = ShadeStyle.LIQUID_GLASS,
    val blurRadius: Int = 64,
    val glassOpacity: Float = 0.22f,
    val refractionStrength: Float = 26f,
    val specularHighlight: Boolean = true,
    val edgeTriggerEnabled: Boolean = true,
    val triggerHeightDp: Int = 36,
    val splitRatio: Float = 0.5f,
    val hapticFeedback: Boolean = true
)

object PrefsManager {
    private const val PREFS_NAME = "liquid_glass_prefs"
    private const val KEY_SHADE_STYLE = "shade_style"
    private const val KEY_BLUR_RADIUS = "blur_radius"
    private const val KEY_GLASS_OPACITY = "glass_opacity"
    private const val KEY_REFRACTION = "refraction_strength"
    private const val KEY_SPECULAR = "specular_highlight"
    private const val KEY_EDGE_ENABLED = "edge_trigger_enabled"
    private const val KEY_TRIGGER_HEIGHT = "trigger_height_dp"
    private const val KEY_SPLIT_RATIO = "split_ratio"
    private const val KEY_HAPTIC = "haptic_feedback"

    private val _settings = MutableStateFlow(GlassSettings())
    val settings: StateFlow<GlassSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val styleName = prefs.getString(KEY_SHADE_STYLE, ShadeStyle.LIQUID_GLASS.name)
        val style = runCatching { ShadeStyle.valueOf(styleName ?: ShadeStyle.LIQUID_GLASS.name) }
            .getOrDefault(ShadeStyle.LIQUID_GLASS)

        _settings.value = GlassSettings(
            shadeStyle = style,
            blurRadius = prefs.getInt(KEY_BLUR_RADIUS, 64),
            glassOpacity = prefs.getFloat(KEY_GLASS_OPACITY, 0.22f),
            refractionStrength = prefs.getFloat(KEY_REFRACTION, 26f),
            specularHighlight = prefs.getBoolean(KEY_SPECULAR, true),
            edgeTriggerEnabled = prefs.getBoolean(KEY_EDGE_ENABLED, true),
            triggerHeightDp = prefs.getInt(KEY_TRIGGER_HEIGHT, 36),
            splitRatio = prefs.getFloat(KEY_SPLIT_RATIO, 0.5f),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC, true)
        )
    }

    fun update(context: Context, transform: (GlassSettings) -> GlassSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_SHADE_STYLE, updated.shadeStyle.name)
            .putInt(KEY_BLUR_RADIUS, updated.blurRadius)
            .putFloat(KEY_GLASS_OPACITY, updated.glassOpacity)
            .putFloat(KEY_REFRACTION, updated.refractionStrength)
            .putBoolean(KEY_SPECULAR, updated.specularHighlight)
            .putBoolean(KEY_EDGE_ENABLED, updated.edgeTriggerEnabled)
            .putInt(KEY_TRIGGER_HEIGHT, updated.triggerHeightDp)
            .putFloat(KEY_SPLIT_RATIO, updated.splitRatio)
            .putBoolean(KEY_HAPTIC, updated.hapticFeedback)
            .apply()
    }
}
