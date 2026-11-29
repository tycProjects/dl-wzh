package com.example.engine

import androidx.compose.ui.graphics.ColorMatrix
import com.example.model.ColorGrading
import com.example.model.FilterPreset

object ColorGradingHelper {

    fun buildColorMatrix(grading: ColorGrading): ColorMatrix {
        val matrix = ColorMatrix()

        // Base preset adjustments
        var bright = grading.brightness
        var contrast = grading.contrast
        var sat = grading.saturation
        var temp = grading.temperature
        var tint = grading.tint
        val intensity = grading.filterIntensity.coerceIn(0f, 1f)

        when (grading.filterPreset) {
            FilterPreset.NONE -> Unit
            FilterPreset.TEAL_ORANGE -> {
                contrast += 0.16f * intensity
                sat += 0.14f * intensity
                temp += 0.12f * intensity
                tint -= 0.06f * intensity
            }
            FilterPreset.VINTAGE -> {
                bright += 0.04f * intensity
                contrast -= 0.08f * intensity
                sat -= 0.25f * intensity
                temp += 0.24f * intensity
            }
            FilterPreset.NOIR_BW -> {
                sat = -1f * intensity + sat * (1f - intensity)
                contrast += 0.28f * intensity
            }
            FilterPreset.WARM_GOLDEN -> {
                bright += 0.07f * intensity
                sat += 0.18f * intensity
                temp += 0.30f * intensity
            }
            FilterPreset.CYBER_NEON -> {
                contrast += 0.24f * intensity
                sat += 0.38f * intensity
                temp -= 0.20f * intensity
                tint += 0.16f * intensity
            }
            FilterPreset.PORTRAIT -> {
                bright += 0.06f * intensity
                contrast += 0.05f * intensity
                sat += 0.08f * intensity
                temp += 0.10f * intensity
            }
            FilterPreset.FADE_FILM -> {
                bright += 0.08f * intensity
                contrast -= 0.14f * intensity
                sat -= 0.15f * intensity
            }
        }

        val satMatrix = ColorMatrix().apply {
            setToSaturation((1f + sat).coerceIn(0f, 2.2f))
        }
        matrix.timesAssign(satMatrix)

        val c = (1f + contrast).coerceIn(0.4f, 2f)
        val t = (-0.5f * c + 0.5f + bright * 0.45f) * 255f
        val rScale = (c * (1f + temp * 0.22f)).coerceIn(0.3f, 2.2f)
        val gScale = (c * (1f - tint * 0.15f)).coerceIn(0.3f, 2.2f)
        val bScale = (c * (1f - temp * 0.22f)).coerceIn(0.3f, 2.2f)

        val adjustMatrix = ColorMatrix(
            floatArrayOf(
                rScale, 0f, 0f, 0f, t,
                0f, gScale, 0f, 0f, t,
                0f, 0f, bScale, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.timesAssign(adjustMatrix)
        return matrix
    }

    fun rgbScalesForExport(grading: ColorGrading): Triple<Float, Float, Float> {
        var temp = grading.temperature
        var tint = grading.tint
        var bright = grading.brightness
        val intensity = grading.filterIntensity.coerceIn(0f, 1f)
        when (grading.filterPreset) {
            FilterPreset.TEAL_ORANGE -> { temp += 0.12f * intensity; tint -= 0.06f * intensity }
            FilterPreset.VINTAGE -> { temp += 0.22f * intensity; bright += 0.04f * intensity }
            FilterPreset.WARM_GOLDEN -> { temp += 0.28f * intensity; bright += 0.06f * intensity }
            FilterPreset.CYBER_NEON -> { temp -= 0.20f * intensity; tint += 0.16f * intensity }
            FilterPreset.PORTRAIT -> { temp += 0.10f * intensity; bright += 0.05f * intensity }
            FilterPreset.FADE_FILM -> { bright += 0.07f * intensity }
            else -> Unit
        }
        val base = (1f + bright * 0.35f).coerceIn(0.5f, 1.6f)
        val r = (base * (1f + temp * 0.20f)).coerceIn(0.4f, 1.9f)
        val g = (base * (1f - tint * 0.12f)).coerceIn(0.4f, 1.9f)
        val b = (base * (1f - temp * 0.20f)).coerceIn(0.4f, 1.9f)
        return Triple(r, g, b)
    }
}
