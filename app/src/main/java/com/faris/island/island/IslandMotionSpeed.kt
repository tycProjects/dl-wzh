package com.faris.island.island

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.faris.island.core.motionSpeed
import kotlin.math.roundToInt

/**
 * Kecepatan efektif island (pengaturan 1.0 sudah dikali pengali 1.4). IslandRoot mengisinya setiap
 * pengaturan berubah, sehingga banner, kapsul, panel AI, dan efek kecil memakai kecepatan yang sama
 * dengan morph utama. Angka di pengaturan tidak berubah.
 */
object IslandMotionSpeed {
    @Volatile var effective: Float = 1f.motionSpeed()
}

private fun speedFactor(): Float = IslandMotionSpeed.effective.coerceIn(0.05f, 2.8f)

/** Pegas dengan kekakuan dikali kuadrat kecepatan, konsisten dengan morph utama (speedScale). */
fun <T> speedSpring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    stiffness: Float = Spring.StiffnessMedium,
    visibilityThreshold: T? = null
): SpringSpec<T> = spring(dampingRatio, stiffness * speedScale(IslandMotionSpeed.effective), visibilityThreshold)

/** Tween dengan durasi dan jeda dibagi kecepatan: 1.4x berarti 1/1.4 dari durasi. */
fun <T> islandTween(
    durationMillis: Int = 300,
    delayMillis: Int = 0,
    easing: Easing = FastOutSlowInEasing
): TweenSpec<T> = tween(
    durationMillis = (durationMillis / speedFactor()).roundToInt().coerceAtLeast(1),
    delayMillis = (delayMillis / speedFactor()).roundToInt(),
    easing = easing
)

/** Pegas micro (ikon, tekan) dengan kekakuan ikut kecepatan. */
fun islandMicroSpringBoosted(stiffness: Float = 620f): FiniteAnimationSpec<Float> =
    spring(dampingRatio = 1f, stiffness = (stiffness * speedScale(IslandMotionSpeed.effective)).coerceIn(120f, 2000f), visibilityThreshold = 0.001f)
