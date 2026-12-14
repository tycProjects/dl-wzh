package com.faris.island.island

import com.faris.island.core.Elasticity
import kotlin.math.pow

/**
 * Jelly deformation is sampled from the one shared morph spring.
 * The spring velocity drives stretch/recoil; there is no pulse clock, sine wave,
 * delayed kick, or second animation after the morph.
 */
fun jellyStretchGain(elasticity: Elasticity): Float = when (elasticity) {
    Elasticity.NONE -> 0f
    Elasticity.LOW -> 0.14f
    Elasticity.MEDIUM -> 0.19f
    Elasticity.HIGH -> 0.23f
}

/** Kept as a small pure helper for geometry/tests; it is not an animation. */
fun jellyBottomPulse(pulse: Float): Float = pulse

/** Opposite response to the lower edge: stretch narrows sides, recoil widens them. */
fun jellySidePulse(impulse: Float): Float = -jellyBottomPulse(impulse)

/** Pergeseran waktu untuk shell: eksponen 1,45 membuat shell sedikit lebih tertinggal dari kapsul saat keluar dan masuk, membentuk ekor yang lebih terbaca. */
private const val SHELL_LAG_EXPONENT = 1.45f

/**
 * Progress untuk geometri shell. Titik awal dan akhir tetap (0 dan 1), tetapi bagian tengah tertinggal,
 * sehingga asal shell (dari kapsul) dan jalurnya saat masuk kembali ke kapsul terlihat jelas. Dipakai untuk
 * kedua arah dengan fungsi yang sama.
 */
fun shellLagProgress(p: Float): Float = p.coerceIn(0f, 1f).pow(SHELL_LAG_EXPONENT)

/** Kebalikan [shellLagProgress]: progress layar (p) dari progress geometri shell (m). */
fun shellLagInverse(m: Float): Float = m.coerceIn(0f, 1f).pow(1f / SHELL_LAG_EXPONENT)
