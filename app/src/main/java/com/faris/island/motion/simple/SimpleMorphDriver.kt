package com.faris.island.motion.simple

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.withFrameNanos

/**
 * Gerakkan [this] ke [target] memakai [morph]. Dipanggil dari LaunchedEffect: jika target berubah
 * di tengah jalan, coroutine lama dibatalkan dan pemanggilan baru meneruskan posisi serta kecepatan
 * yang tersisa, jadi tidak ada lompatan.
 */
suspend fun Animatable<Float, *>.driveSimpleMorph(
    morph: SimpleMorph,
    target: Float,
    speed: Float
) = driveSimpleSpring(morph.spring, target, opening = target >= 0.5f, speed = speed)

/**
 * Versi umum untuk nilai skalar lain (misalnya fade kapsul game). Memakai [spring] milik pemanggil
 * agar kecepatannya ikut terbawa saat target berubah di tengah jalan.
 */
suspend fun Animatable<Float, *>.driveSimpleSpring(
    spring: SimpleSpring,
    target: Float,
    opening: Boolean,
    speed: Float
) {
    spring.retarget(target, opening)
    spring.syncPosition(value)
    val s = speed.coerceIn(SimpleMotionDefaults.SPEED_MIN, SimpleMotionDefaults.SPEED_MAX)
    var last = withFrameNanos { it }
    while (!spring.isSettled) {
        val now = withFrameNanos { it }
        val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, SimpleMotionDefaults.MAX_DT_SEC)
        last = now
        var remaining = dt * s
        while (remaining > 0f && !spring.isSettled) {
            val stepDt = minOf(remaining, SimpleMotionDefaults.MAX_DT_SEC)
            spring.step(stepDt)
            remaining -= stepDt
        }
        snapTo(spring.x)
    }
    snapTo(target)
}
