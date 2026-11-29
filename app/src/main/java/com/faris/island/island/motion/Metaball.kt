package com.faris.island.island.motion

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader

/**
 * Gooey (metaball) merge for the capsule morph. The layer is blurred first, then an alpha threshold pulls nearby edges
 * together, so the shell bridges and rounds while it changes size, like the reference video.
 *
 * The amount is 0 at rest and peaks in the middle of the morph (4·p·(1−p)). At rest no effect exists, so nothing runs.
 * Requires Android 12 (RenderEffect); callers check the SDK and the low-end mode before using it.
 */
internal object Metaball {
    // Lightest useful setting: a small blur radius (cost grows with radius) and few levels.
    private const val STEPS = 12
    private const val MAX_BLUR_DP = 10f
    private const val MAX_K = 9f

    /**
     * Metaball hanya di akhir gerakan. Saat membuka, bentuk menyatu di ujung p -> 1. Saat menutup, p bergerak
     * 1 -> 0, jadi efek yang sama muncul di ujung p -> 0 (cermin). Di p = 0 dan p = 1 (diam) nilainya 0.
     */
    fun amount(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val endBump = smoothRange(p, 0.72f, 0.94f) * (1f - smoothRange(p, 0.985f, 1f))
        val startBump = smoothRange(1f - p, 0.72f, 0.94f) * (1f - smoothRange(1f - p, 0.985f, 1f))
        return maxOf(endBump, startBump).coerceIn(0f, 1f)
    }

    private fun smoothRange(x: Float, a: Float, b: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    // Satu tabel untuk seluruh proses, per density layar. Setiap level dibangun sekali lalu dipakai ulang
    // oleh setiap morph. Dulu cache hidup per composable dan setiap morph membangun ulang rantai
    // RenderEffect native (objek native baru yang hanya dilepas GC). Kini jumlah objeknya tetap: STEPS+1.
    private var tableDensity = -1f
    private var table: Array<RenderEffect?> = arrayOfNulls(STEPS + 1)

    @Synchronized
    private fun effectFor(level: Int, density: Float): RenderEffect {
        if (density != tableDensity) {
            table = arrayOfNulls(STEPS + 1)
            tableDensity = density
        }
        table[level]?.let { return it }
        val t = level.toFloat() / STEPS
        val blurPx = MAX_BLUR_DP * t * density
        // Threshold: alpha' = k·alpha + b, with b chosen so alpha 0.5 stays at 0.5. Higher k gives sharper, gooier edges.
        val k = 1f + (MAX_K - 1f) * t
        val b = -(k - 1f) * 0.5f
        val matrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, k, b
            )
        )
        val threshold = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
        val blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.DECAL)
        // createChainEffect(outer, inner): the inner effect (blur) runs first, then the threshold.
        val effect = RenderEffect.createChainEffect(threshold, blur)
        table[level] = effect
        return effect
    }

    /** Ringan dan tanpa status: efek diambil dari tabel bersama, jadi tidak ada alokasi native per morph. */
    class EffectCache {
        fun forProgress(progress: Float, density: Float): RenderEffect? {
            val level = (amount(progress) * STEPS).toInt()
            if (level == 0) return null
            return effectFor(level, density)
        }
    }
}
