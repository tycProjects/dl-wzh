package com.faris.island.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Arah cahaya pada kaca, ternormalisasi -1..1 di koordinat layar.
 * Diisi dari sensor gravitasi, bukan dari posisi jari.
 */
data class OpticalTilt(val x: Float = 0f, val y: Float = 0f) {
    companion object {
        val Zero = OpticalTilt()
    }
}

private fun Float.safeUnit(): Float = if (isFinite()) coerceIn(-1f, 1f) else 0f

/**
 * Mengubah gravitasi (m/s²) menjadi arah cahaya. [displayRotation] memakai konstanta
 * Surface.ROTATION_0..3 sehingga pantulan tetap di sisi yang sama saat layar diputar.
 */
fun opticalTiltFromGravity(gravityX: Float, gravityY: Float, displayRotation: Int): OpticalTilt {
    val gx = (gravityX / 9.81f).safeUnit()
    val gy = (gravityY / 9.81f).safeUnit()
    return when (Math.floorMod(displayRotation, 4)) {
        1 -> OpticalTilt(gy, -gx)
        2 -> OpticalTilt(-gx, -gy)
        3 -> OpticalTilt(-gy, gx)
        else -> OpticalTilt(gx, gy)
    }
}

/** Penghalusan berbasis waktu, sehingga kecepatan sensor tidak mengubah rasa gerakannya. */
class OpticalTiltFilter {
    var value = OpticalTilt.Zero
        private set
    private var timestampNs = 0L

    fun update(target: OpticalTilt, timestamp: Long): OpticalTilt {
        val dt = if (timestampNs == 0L) 1f / 60f
        else ((timestamp - timestampNs) / 1_000_000_000f).coerceIn(0f, 0.25f)
        timestampNs = timestamp
        val weight = 1f - exp(-dt / 0.12f)
        value = OpticalTilt(
            value.x + (target.x.safeUnit() - value.x) * weight,
            value.y + (target.y.safeUnit() - value.y) * weight,
        )
        return value
    }

    fun reset() {
        timestampNs = 0L
        value = OpticalTilt.Zero
    }
}

/**
 * Geometri lampu untuk satu permukaan kaca. Dihitung ulang hanya saat ukuran atau tilt
 * berubah; tidak ada alokasi per frame.
 */
class OpticalGeometry(widthPx: Float, heightPx: Float, unitPx: Float = 1f, depth: Float = 0.6f) {
    val width = if (widthPx.isFinite()) widthPx.coerceIn(0f, 1_000_000f) else 0f
    val height = if (heightPx.isFinite()) heightPx.coerceIn(0f, 1_000_000f) else 0f
    private val unit = if (unitPx.isFinite() && unitPx > 0f) unitPx.coerceIn(0.01f, 64f) else 1f
    val valid = width > 0f && height > 0f

    val softRim = min(5.5f * unit, height * 0.22f).coerceAtLeast(0.5f)
    val innerRim = min(2.4f * unit, height * 0.10f).coerceAtLeast(0.5f)
    val lip = min(1.8f * unit, height * 0.07f).coerceAtLeast(0.4f)
    private val lensDepth = if (depth.isFinite()) depth.coerceIn(0f, 1f) else 0.6f
    /** Tebal bevel tepi: makin dalam "Kedalaman tepi", makin lebar sisi kaca yang melengkung. */
    val lensWidth = min(height * 0.32f, (8f + 18f * lensDepth) * unit).coerceAtLeast(0.5f)

    /** Arah pencahayaan ke arah tepi, dalam piksel layar. */
    var lightX = 0f; private set
    var lightY = 0f; private set
    var lightDx = 1f; private set
    var lightDy = 0f; private set

    init {
        update(0f, 0f)
    }

    fun update(tiltX: Float, tiltY: Float) {
        val x = if (tiltX.isFinite()) tiltX.coerceIn(-1f, 1f) else 0f
        val y = if (tiltY.isFinite()) tiltY.coerceIn(-1f, 1f) else 0f
        // Sumber cahaya dari kiri atas, bergeser mengikuti kemiringan HP.
        val dx = 0.45f - 0.8f * x
        val dy = 0.9f - 0.45f * y
        val length = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-4f)
        val ax = dx / length
        val ay = dy / length
        // Proyeksi batas kaca ke sumbu cahaya, agar kapsul lebar maupun kartu tetap punya rim.
        val span = (abs(ax) * width + abs(ay) * height).coerceAtLeast(1f)
        lightDx = ax * span
        lightDy = ay * span
        lightX = width * (0.5f + x * 0.06f) - lightDx * 0.5f
        lightY = height * (0.5f + y * 0.04f) - lightDy * 0.5f
    }
}
