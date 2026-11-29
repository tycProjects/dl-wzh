package com.faris.island.island.motion

import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Kecepatan morph island (px/s, bertanda: positif = membesar ke bawah).
 * Ditulis dari event snapshotFlow di IslandRoot, dibaca di draw phase.
 * Tidak ada state Compose yang ditulis per frame.
 */
object MotionBlur {
    private val velocity = mutableFloatStateOf(0f)

    /**
     * Compose state, so drawing reads it and is redrawn when it changes (needed for the fade after a morph).
     * Writes are few: morph start and each fade step.
     */
    var signedVelocityPx: Float
        get() = velocity.floatValue
        internal set(value) {
            velocity.floatValue = value
        }
}

/** Parameter jejak gerak. Semua keputusan visual ada di sini. */
object MotionBlurMath {
    /** Gerak lebih lambat dari ini tidak menghasilkan jejak. */
    const val MIN_VELOCITY_PX_PER_S = 700f

    /** Gerak di atas ini mencapai intensitas penuh. */
    const val FULL_VELOCITY_PX_PER_S = 3800f

    /** Alpha total maksimum jejak. Rendah agar teks tetap terbaca. */
    const val MAX_ALPHA = 0.26f

    /** Jumlah bayangan. Tiga cukup untuk kesan gerak tanpa biaya besar. */
    const val GHOSTS = 3

    /** Jarak bayangan terjauh (dp) pada intensitas penuh. */
    const val MAX_SPREAD_DP = 14f

    /** Jejak ditahan sebentar setelah morph berhenti, lalu memudar halus (tidak dipotong mendadak). */
    const val HOLD_MS = 80L
    const val FADE_STEPS = 24
    const val FADE_FRAME_MS = 16L

    /** Intensitas 0..1 dari kecepatan (smoothstep agar awal gerak tidak tiba-tiba). */
    fun intensity(velocityPxPerSec: Float): Float {
        val v = kotlin.math.abs(velocityPxPerSec)
        if (!v.isFinite() || v <= MIN_VELOCITY_PX_PER_S) return 0f
        val c = ((v - MIN_VELOCITY_PX_PER_S) / (FULL_VELOCITY_PX_PER_S - MIN_VELOCITY_PX_PER_S))
            .coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    /** Alpha satu bayangan. Jumlah semua bayangan tidak melebihi [MAX_ALPHA]. */
    fun ghostAlpha(intensity: Float): Float = MAX_ALPHA * intensity.coerceIn(0f, 1f) / GHOSTS

    /** Jarak bayangan ke-[index] (1..GHOSTS) dalam dp, selalu positif. Arahnya diatur pemanggil. */
    fun ghostDistanceDp(intensity: Float, index: Int): Float {
        val f = index.coerceIn(1, GHOSTS).toFloat() / GHOSTS
        return MAX_SPREAD_DP * intensity.coerceIn(0f, 1f) * f
    }
}

/**
 * Blur gerak di GPU: satu RenderEffect pada layer yang sudah ada. Konten TIDAK dicatat ulang setiap frame,
 * hanya radius efeknya yang berubah. Blur hanya vertikal (radiusX = 0) karena morph bergerak vertikal.
 * Radius diikuti intensitas gerak, sehingga fade setelah morph ikut berjalan lewat efek yang sama.
 */
fun Modifier.motionBlurGpu(enabled: Boolean): Modifier = if (!enabled) this else composed {
    val levels = remember { BlurLevels() }
    this.graphicsLayer {
        val intensity = MotionBlurMath.intensity(MotionBlur.signedVelocityPx)
        renderEffect = if (intensity <= 0f) null
        else levels.forRadiusPx(intensity * MotionBlurMath.MAX_SPREAD_DP * density)
    }
}

/** Efek blur per level 1 px. Objek baru hanya dibuat saat level berubah, jadi alokasi tetap terbatas. */
private class BlurLevels {
    private var lastLevel = -1
    private var last: androidx.compose.ui.graphics.RenderEffect? = null

    fun forRadiusPx(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect {
        val level = radiusPx.toInt().coerceIn(1, 64)
        val cached = last
        if (level == lastLevel && cached != null) return cached
        val effect = BlurEffect(0f, level.toFloat(), TileMode.Decal)
        lastLevel = level
        last = effect
        return effect
    }
}

/**
 * Jejak gerak di GPU, digambar setiap frame saat morph (versi lama, tidak dipakai lagi):
 * konten direkam sekali ke GraphicsLayer, lalu digambar ulang beberapa kali
 * dengan pergeseran dan alpha kecil ke arah berlawanan gerak. Konten asli
 * digambar paling atas, sehingga teks dan kontrol tetap tajam.
 *
 * Tidak ada readback GPU, JNI, thread, atau loop. Saat diam atau [enabled]
 * false, modifier tidak menambah pekerjaan apa pun.
 */
fun Modifier.blurTrail(enabled: Boolean): Modifier = if (!enabled) this else composed {
    val layer = rememberGraphicsLayer()
    // ModulateAlpha: alpha dipakai per perintah gambar, TANPA buffer offscreen seukuran shell.
    // Dengan strategi Auto, alpha < 1 membuat satu tekstur penuh per bayangan.
    layer.compositingStrategy = CompositingStrategy.ModulateAlpha
    val state = remember { booleanArrayOf(false) }
    this.drawWithContent {
        val intensity = MotionBlurMath.intensity(MotionBlur.signedVelocityPx)
        if (intensity <= 0f) {
            if (state[0]) {
                // Gerak selesai: kosongkan rekaman sekali agar display list besar dilepas.
                layer.record(IntSize(1, 1)) { }
                state[0] = false
            }
            drawContent()
            return@drawWithContent
        }
        state[0] = true
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        layer.record(IntSize(w, h)) { this@drawWithContent.drawContent() }
        // Arah: bayangan tertinggal di belakang gerak.
        val sign = if (MotionBlur.signedVelocityPx >= 0f) 1f else -1f
        layer.alpha = MotionBlurMath.ghostAlpha(intensity)
        for (i in MotionBlurMath.GHOSTS downTo 1) {
            val dy = -sign * MotionBlurMath.ghostDistanceDp(intensity, i) * density
            translate(0f, dy) { drawLayer(layer) }
        }
        layer.alpha = 1f
        drawContent()
    }
}
