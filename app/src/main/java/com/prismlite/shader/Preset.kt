package com.prismlite.shader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Um preset = conjunto de parâmetros do shader. Lidos de assets/presets.json. */
data class Preset(
    val name: String,
    val ambient: Float,
    val ambientRadius: Float,
    val ambientThreshold: Float,
    val glow: Float,
    val glowThreshold: Float,
    val depthCue: Float,
    val sharpen: Float,
    val exposure: Float,
    val contrast: Float,
    val saturation: Float,
    val vibrance: Float,
    val warmth: Float,
    val vignette: Float,
    val shadowTint: FloatArray,
    val highlightTint: FloatArray,
) {
    companion object {
        fun loadAll(ctx: Context): List<Preset> {
            val text = ctx.assets.open("presets.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(text)
            return (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }

        private fun fromJson(o: JSONObject) = Preset(
            name = o.optString("name", "Preset"),
            ambient = o.f("ambient", 0f),
            ambientRadius = o.f("ambientRadius", 1f),
            ambientThreshold = o.f("ambientThreshold", 0.35f),
            glow = o.f("glow", 0f),
            glowThreshold = o.f("glowThreshold", 0.75f),
            depthCue = o.f("depthCue", 0f),
            sharpen = o.f("sharpen", 0f),
            exposure = o.f("exposure", 0f),
            contrast = o.f("contrast", 1f),
            saturation = o.f("saturation", 1f),
            vibrance = o.f("vibrance", 0f),
            warmth = o.f("warmth", 0f),
            vignette = o.f("vignette", 0f),
            shadowTint = o.v3("shadowTint"),
            highlightTint = o.v3("highlightTint"),
        )
    }
}

private fun JSONObject.f(key: String, def: Float) = optDouble(key, def.toDouble()).toFloat()

private fun JSONObject.v3(key: String): FloatArray {
    val a = optJSONArray(key) ?: return floatArrayOf(1f, 1f, 1f)
    return floatArrayOf(a.optDouble(0, 1.0).toFloat(), a.optDouble(1, 1.0).toFloat(), a.optDouble(2, 1.0).toFloat())
}

/** Estado compartilhado entre a tela do app, a notificação e o renderer. */
object ShaderState {
    @Volatile var presets: List<Preset> = emptyList()
    @Volatile var index: Int = 1
    @Volatile var strength: Float = 1f
    val current: Preset? get() = presets.getOrNull(index)
}
