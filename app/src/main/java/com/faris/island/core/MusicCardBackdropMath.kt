package com.faris.island.core

import kotlin.math.ceil

/**
 * Geometri kartu musik gaya baru, dalam koordinat window overlay (piksel).
 * Dipublikasikan oleh kartu saat tata letaknya berubah; null berarti blur harus disembunyikan.
 */
data class MusicCardBackdropGeometry(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cornerPx: Float,
    val topCornerPx: Float,
    /** 0..100. Nol berarti kaca tanpa blur sistem. */
    val blurStrength: Int,
) {
    val isEmpty: Boolean get() = !(right > left && bottom > top)
}

/** Radius blur dalam dp. 50% setara dengan 28 dp, sama seperti referensi. */
fun musicBlurRadiusDp(strength: Int): Float = 28f * strength.coerceIn(0, 100) / 50f

/**
 * Blur sistem hanya bisa memotong sudut yang sama besar. Jika sudut atas dan bawah berbeda,
 * area blur dipersempit secara horizontal agar tidak keluar dari siluet kartu.
 */
fun backdropHorizontalInset(width: Int, height: Int, bottom: Float, top: Float): Int {
    val largest = maxOf(bottom, top).coerceAtLeast(0f)
    if (bottom == top || largest <= minOf(width, height) / 2f) return 0
    return ceil(largest.coerceAtMost(width.coerceAtLeast(0) / 2f)).toInt()
}
