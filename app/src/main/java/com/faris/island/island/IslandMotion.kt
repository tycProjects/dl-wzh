package com.faris.island.island

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import com.faris.island.core.ExpandStyle
import com.faris.island.core.Elasticity
import com.faris.island.data.IslandSettings
import com.faris.island.data.AnimationOption

/**
 * Single consistent motion system for the entire island.
 * Tuned for natural iOS-like settle: medium stiffness, damping that avoids
 * visible stutter on both high and low refresh-rate panels.
 */
val ExpoOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** iOS "emphasized" curve: quick departure, long soft landing. Used for every non-spring fade/slide. */
val IosEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Smoothstep on [edge0, edge1]. Shared by the morph choreography so every fade has the same S-curve. */
fun smooth(x: Float, edge0: Float, edge1: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Base stiffness tuned for a soft, physical settle (iOS-like). */
private const val BASE_STIFFNESS = 230f

/** Redaman tunggal untuk semua gerak pulau (setara preset Lembut). */
private const val ISLAND_DAMPING = 0.94f

fun islandSpring(settings: IslandSettings, reducedMotion: Boolean = false): FiniteAnimationSpec<Float> {
    // Satu gaya gerak untuk semua animasi pulau: pegas dengan redaman tetap (tanpa pantulan berlebih).
    // Pilihan gaya lama (tween/jelly, elastisitas, preset) tidak lagi memengaruhi gerakan. Hanya kecepatan yang dipakai.
    // Reduced motion dari sistem tetap dihormati dengan tween pendek.
    val speed = settings.animationSpeed.coerceIn(0.05f, 2f)
    if (reducedMotion) {
        return tween(durationMillis = (285 / speed).toInt().coerceIn(190, 360), easing = CubicBezierEasing(0.18f, 0.78f, 0.22f, 1.0f))
    }
    return spring(dampingRatio = ISLAND_DAMPING, stiffness = (BASE_STIFFNESS * speed).coerceIn(1f, 900f))
}

/**
 * Jelly spring damping per elasticity: the single source for both the spring and the morph path, so
 * they cannot drift apart.
 *
 * STAGE 133 (referensi: dokumen Android Spring — DampingRatioLowBouncy 0,75 / MediumBouncy 0,5 —
 * dan MotionSpec repo "dynamic-island-android": Natural ζ 0,74, Soft ζ 0,92, floor ζ 0,35;
 * overshoot ζ 0,5 ≈ 16 %, ζ 0,75 ≈ 2 %, ζ 0,9 ≈ 0,2 %): tabel lama (0,86/0,70/0,60/0,46 →
 * HIGH ≈ 20 % overshoot) terlalu liar di GPU lambat — satu frame jatuh membuat pantulan 20 %
 * terbaca sebagai lompatan. Tabel baru menaikkan damping semua tingkat: HIGH ≈ 10 % overshoot
 * (satu pantulan kecil yang tetap terasa jelly), NONE praktis tanpa pantulan. Pantulan lebih halus
 * juga berarti geometri tidak pernah keluar jauh dari batas clamp, jadi tidak ada koreksi snap.
 */
/** Kecepatan slider (0,5 = bawaan) dipetakan ke persen durasi referensi: 0,5 -> 35 %, makin cepat makin kecil. */
internal fun durationPercentFromSpeed(speed: Float): Int =
    (35f + (0.5f - speed) * 46.7f).toInt().coerceIn(0, 100)

fun jellyDamping(elasticity: Elasticity): Float = when (elasticity) {
    Elasticity.NONE -> 0.90f
    Elasticity.LOW -> 0.78f
    Elasticity.MEDIUM -> 0.68f
    Elasticity.HIGH -> 0.58f
}

/**
 * STAGE 144 — close pacing. The opening path is unchanged. Closing is now a TIME-BASED
 * choreography (a tween with a slow-start / long-landing bezier) for both SPRING and SMOOTH
 * styles; INSTANT still snaps.
 *
 * Why not a spring on close: a spring starts fast in progress space (about 16 % of the distance in
 * the first ~70 ms at the default speed), so the per-item fade windows and the shell contraction
 * were all compressed into the first frames and content was still visible while the card was
 * already squashing (the "rushed / broken" close). A tween with [CloseEase] spends the first ~20 %
 * of the time almost still, so controls can leave BEFORE the shell moves; the shell then contracts
 * (height leads, width tucks last) and the real capsule receives the cover at the end.
 * Progress never overshoots 0, so nothing can cross the endpoint and expose a sliver.
 */
val CloseEase = CubicBezierEasing(0.40f, 0.0f, 0.15f, 1.0f)

/** Close duration (ms): about 1050 ms at the default speed 0.5 (STAGE 146: relaxed, not rushed), slower for slow settings, never below 700 ms. */
fun closeTweenMs(speed: Float): Int {
    val s = speed.coerceIn(0.05f, 2f)
    return (DiMotion.durationMs(durationPercentFromSpeed(s)) * 2.85f).toInt().coerceIn(700, 2200)
}

fun islandMorphSpring(settings: IslandSettings, opening: Boolean): FiniteAnimationSpec<Float> {
    val speed = settings.animationSpeed.coerceIn(0.05f, 2f)
    if (!opening) {
        return if (settings.expandStyle == ExpandStyle.INSTANT) snap()
        else tween(durationMillis = closeTweenMs(speed), easing = CloseEase)
    }
    return when (settings.expandStyle) {
        ExpandStyle.INSTANT -> snap()
        ExpandStyle.SMOOTH -> tween(
            durationMillis = (760f / speed).toInt().coerceIn(460, 1450),
            easing = if (false) {
                CubicBezierEasing(0.20f, 0.88f, 0.24f, 1f)
            } else {
                CubicBezierEasing(0.22f, 0.78f, 0.20f, 1f)
            }
        )
        ExpandStyle.SPRING -> spring(
            dampingRatio = if (false) {
                jellyDamping(settings.elasticity)
            } else Spring.DampingRatioNoBouncy,
            stiffness = ((if (false) 230f else 260f) * speed)
                .coerceIn(55f, 460f),
            visibilityThreshold = 0.00025f
        )
    }
}

/**
 * STAGE 144 close choreography. [reveal] is 1 while expanded and 0 when compact, driven by ONE
 * master clock. Phases (reveal ranges; with [CloseEase] at the default speed this is roughly
 * 0-155 ms release, 155-450 ms contract, 240-700 ms hand-off):
 *   1. Release  (1.00 -> 0.74): controls, progress, lyrics and title leave in reverse stagger while
 *      the shell HOLDS its size, so text is never squashed by a shrinking card.
 *   2. Contract (0.80 -> 0.00): height leads (flat bar), width tucks last, corners reach the
 *      capsule radius early, so the silhouette is a pill, never a squashed rectangle.
 *   3. Receive  (0.50 -> 0.12): the real CompactIsland fades in on top and takes the cover.
 *   4. Yield    (0.22 -> 0.03): the broad glass fades only when it is already capsule-sized.
 */
fun closeContentProgress(reveal: Float): Float = smooth(reveal.coerceIn(0f, 1f), 0.70f, 0.94f)

/**
 * STAGE 145: the closing shell ends SMALLER than the user's chosen capsule: 70 % of its width and
 * 80 % of its height (30 % narrower, 20 % shorter), centred on the capsule. It has already reached
 * that size at reveal 0.30, so for the last 30 % of the close the real capsule (drawn above) fully
 * covers it and no edge or ghost of the shell can peek out around any cutout profile.
 */
const val CLOSE_SHELL_END_WIDTH = 0.70f
const val CLOSE_SHELL_END_HEIGHT = 0.80f
const val CLOSE_SHELL_SETTLE_REVEAL = 0.30f

/** Shell height progress on close (1 = full height, 0 = capsule height). Leads the width. */
fun closeShellHeightProgress(reveal: Float): Float = smooth(reveal.coerceIn(0f, 1f), CLOSE_SHELL_SETTLE_REVEAL, 0.80f)

/** Shell width progress on close (1 = full width, 0 = capsule width). Tucks in last. */
fun closeShellWidthProgress(reveal: Float): Float = smooth(reveal.coerceIn(0f, 1f), CLOSE_SHELL_SETTLE_REVEAL, 0.66f)

/**
 * Cross-fade the closing glass substrate into the real compact capsule. The substrate keeps its
 * full opacity while it is still visibly contracting and yields only in the last ~22 % of the
 * progress, when it is already within ~1.6x of the capsule and the compact pill (drawn above it)
 * has covered it. It is therefore never invisible while large and never larger than the shell.
 */
fun closeMotionSurfaceAlpha(reveal: Float): Float = smooth(reveal.coerceIn(0f, 1f), 0.03f, 0.22f)

/**
 * Platform drop shadows are not geometrically clipped to their source outline. The strict
 * close path therefore disables them for the entire collapse; depth comes from the inset,
 * shape-clipped glass rim instead. Kept as a scalar helper for diagnostics/tests.
 */
@Suppress("UNUSED_PARAMETER")
fun closeShadowAlpha(reveal: Float): Float = 0f

/**
 * Physical corner radius in dp after the current graphics-layer scale is applied.
 * The caller divides this by its current X/Y scales to build the local elliptical
 * outline, so the rendered silhouette remains pill-correct throughout the morph.
 * On close the radius reaches the capsule radius by reveal 0.14, before the shell is capsule-sized.
 */
fun islandMorphCornerRadiusDp(
    compactHeightDp: Float,
    expandedCornerRadiusDp: Float,
    reveal: Float,
    opening: Boolean
): Float {
    val capsuleRadius = (compactHeightDp * 0.5f).coerceAtLeast(0f)
    val expandedRadius = expandedCornerRadiusDp.coerceAtLeast(0f)
    val blend = if (opening) smooth(reveal, 0f, 1f)
        else smooth(reveal, 0.14f, 0.70f)
    return capsuleRadius + (expandedRadius - capsuleRadius) * blend
}

/**
 * Bring the actual selected CompactIsland shape forward over the contracting shell. It starts
 * once the shell is already a narrow bar (reveal 0.50) and has fully received the cover and
 * visualizer by reveal 0.12. Its CutoutProfile geometry is fixed and never scaled above 1.
 */
fun closeCompactHandoffAlpha(reveal: Float): Float {
    val t = ((0.50f - reveal.coerceIn(0f, 1f)) / 0.38f).coerceIn(0f, 1f)
    return smooth(t, 0f, 1f)
}

/**
 * One soft "swallow" pulse of the compact capsule as the shell lands on it. Zero at reveal >= 0.22
 * and exactly zero at reveal = 0; peak 1 near reveal 0.11. Pure shape feedback, bounded to 0..1.
 */
fun closeTuckPulse(reveal: Float): Float {
    val r = reveal.coerceIn(0f, 1f)
    if (r >= 0.22f || r <= 0f) return 0f
    return kotlin.math.sin(Math.PI * (1.0 - r / 0.22)).toFloat().coerceIn(0f, 1f)
}

/** Jelly strength of the tuck pulse per elasticity setting (0 = none). */
fun closeTuckAmplitude(elasticity: Elasticity): Float = when (elasticity) {
    Elasticity.NONE -> 0f
    Elasticity.LOW -> 0.5f
    Elasticity.MEDIUM -> 0.75f
    Elasticity.HIGH -> 1f
}

/**
 * Compact receiver compression: base 0.94 -> 1.0 with the handoff, then a bounded tuck pulse
 * (at most 4 % narrower, 2.4 % shorter). Never expands beyond 1f; exactly 1x1 at the endpoint.
 */
fun closeReceiverScaleX(reveal: Float, amplitude: Float = 1f): Float {
    val handoff = closeCompactHandoffAlpha(reveal)
    val base = 0.94f + 0.06f * handoff
    return (base * (1f - 0.04f * amplitude.coerceIn(0f, 1f) * closeTuckPulse(reveal))).coerceIn(0f, 1f)
}

/** Slight vertical compression paired with [closeReceiverScaleX], also bounded to the pill. */
fun closeReceiverScaleY(reveal: Float, amplitude: Float = 1f): Float {
    val handoff = closeCompactHandoffAlpha(reveal)
    val base = 0.94f + 0.06f * handoff
    return (base * (1f - 0.024f * amplitude.coerceIn(0f, 1f) * closeTuckPulse(reveal))).coerceIn(0f, 1f)
}

/** Two-lobe jelly recoil used by the close jelly option and covered by tests: bounded feedback inside the silhouette, never beyond the capsule/card bounds. */
fun closeJellyPulse(reveal: Float): Float {
    val t = (1f - reveal.coerceIn(0f, 1f))
    val envelope = kotlin.math.sin(t * Math.PI).toFloat()
    val wave = kotlin.math.sin(t * Math.PI * 2.0).toFloat()
    val asymmetry = if (wave >= 0f) 1f else 0.62f
    return envelope * wave * 0.060f * asymmetry
}

// ---------------------------------------------------------------------------------------------
// Banner "tuck into capsule" (swipe-up dismiss AND timeout share exactly the same motion so the
// two paths never look different). e = 0 -> card in place, e = 1 -> card absorbed by the capsule.
// ---------------------------------------------------------------------------------------------
const val BANNER_TUCK_MS = 460
/** Soft start, long glide at the end: reads as being drawn into the notch instead of cut off. */
val BannerTuckEasing = CubicBezierEasing(0.30f, 0f, 0.15f, 1f)

fun tuckScaleX(e: Float): Float = (1f - 0.54f * e).coerceIn(0.46f, 1f)
fun tuckScaleY(e: Float): Float = (1f - 0.70f * e).coerceIn(0.30f, 1f)
/** Fades only in the later part so the shrinking card is still readable while it travels. */
fun tuckAlpha(e: Float): Float {
    val t = ((e - 0.28f) / 0.72f).coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}

/**
 * Banner entrance: a springy drop out of the capsule that settles with one soft rebound.
 * Damping 0.72 keeps the overshoot inside the ~4 % the bannerEnterT/scale mapping clamps
 * (1.04 / scale 1.008), so the bounce is visible as jelly but can never push the card into
 * the capsule above or past its own resting geometry.
 */
/** Masuk banner: pegas referensi Dynamic Island (damping 0,8, stiffness 223). */
fun bannerEnterSpring(): FiniteAnimationSpec<Float> = DiMotion.islandSpring()

/** Banner entrance progress (0 = still inside the capsule, 1 = in place) from the legacy -26 dp offset channel. */
fun bannerEnterT(offsetDp: Float): Float = (1f - offsetDp / -26f).coerceIn(0f, 1.04f)
