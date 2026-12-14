package com.aiscreentranslator.domain.capture

import kotlin.math.abs

/**
 * Lightweight luminance-grid frame change detector and protected/blank frame detector.
 * Runs in microseconds on a small grid (e.g. 24x24) before invoking ML Kit OCR,
 * drastically reducing CPU and battery consumption during Continuous Live Translation.
 */
class FrameChangeDetector {

    data class FrameSignature(
        val width: Int,
        val height: Int,
        val lumaSamples: ByteArray,
        val nonBlackRatio: Float
    ) {
        val isLikelyProtectedOrBlank: Boolean
            get() = nonBlackRatio < 0.005f
    }

    private var lastSignature: FrameSignature? = null

    /**
     * Computes a compact luminance signature from ARGB pixel buffer (works on both Android Bitmap pixels and JVM tests).
     */
    fun extractSignature(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        gridSize: Int = 24
    ): FrameSignature {
        if (width <= 0 || height <= 0 || argbPixels.isEmpty()) {
            return FrameSignature(0, 0, ByteArray(0), 0f)
        }
        val samples = ByteArray(gridSize * gridSize)
        var nonBlack = 0
        var idx = 0

        for (gy in 0 until gridSize) {
            val y = ((gy + 0.5f) * height / gridSize).toInt().coerceIn(0, height - 1)
            val rowOffset = y * width
            for (gx in 0 until gridSize) {
                val x = ((gx + 0.5f) * width / gridSize).toInt().coerceIn(0, width - 1)
                val pixelIdx = (rowOffset + x).coerceIn(0, argbPixels.size - 1)
                val pixel = argbPixels[pixelIdx]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val luma = (0.299f * r + 0.587f * g + 0.114f * b).toInt().coerceIn(0, 255)
                samples[idx++] = luma.toByte()
                if (luma > 4) nonBlack++
            }
        }
        val ratio = nonBlack.toFloat() / samples.size.toFloat()
        return FrameSignature(width, height, samples, ratio)
    }

    /**
     * Computes visual difference ratio in [0.0, 1.0] compared to previous accepted frame.
     */
    fun computeDifference(previous: FrameSignature?, current: FrameSignature): Float {
        if (previous == null) return 1.0f
        if (previous.lumaSamples.size != current.lumaSamples.size || current.lumaSamples.isEmpty()) {
            return 1.0f
        }
        var changedCells = 0
        for (i in current.lumaSamples.indices) {
            val p = previous.lumaSamples[i].toInt() and 0xFF
            val c = current.lumaSamples[i].toInt() and 0xFF
            if (abs(c - p) >= 12) {
                changedCells++
            }
        }
        return changedCells.toFloat() / current.lumaSamples.size.toFloat()
    }

    /**
     * Returns true if the frame has changed beyond [threshold] since the last committed frame.
     */
    fun hasSignificantChange(current: FrameSignature, threshold: Float): Boolean {
        val diff = computeDifference(lastSignature, current)
        if (diff >= threshold) {
            lastSignature = current
            return true
        }
        return false
    }

    fun reset() {
        lastSignature = null
    }
}
