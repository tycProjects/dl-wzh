package com.faris.island.island

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

/**
 * STAGE172: horizontal swipe geometry of the notification banner (pure, unit tested).
 *
 * The island draws in a narrow, screen-centred overlay window (the "lane"). A card translated beyond that
 * window is clipped by the window itself, which in landscape (lane much narrower than the screen) showed
 * as a banner sliced in half while swiping. When the window does not reach the screen edges the card is
 * therefore kept INSIDE the window (soft limit, no hard stop) and the swipe is carried by a fade and a
 * slight shrink instead, so it dissolves instead of being cut. When the window already spans the screen
 * (typical portrait) the card still slides off the edge like before.
 */
object BannerSwipe {
    /** Largest |translationX| that keeps the card inside the window, or +Infinity when no limit applies. */
    fun capPx(hostWidthPx: Int, displayWidthPx: Int, cardWidthPx: Float): Float =
        if (hostWidthPx <= 0 || displayWidthPx <= 0 || hostWidthPx >= displayWidthPx * 0.94f) {
            Float.POSITIVE_INFINITY
        } else {
            ((hostWidthPx - cardWidthPx) / 2f).coerceAtLeast(0f)
        }

    /** Rendered offset: 1:1 for small moves, smoothly saturating at [cap] (never a hard stop). */
    fun renderOffset(offset: Float, cap: Float): Float = when {
        cap.isInfinite() -> offset
        cap <= 0f -> 0f
        else -> sign(offset) * cap * (1f - exp(-abs(offset) / cap))
    }

    /** Where the dismiss animation of the finger offset ends; alpha reaches 0 at one card width. */
    fun dismissTarget(direction: Float, cardWidthPx: Float, cap: Float): Float =
        direction * cardWidthPx * (if (cap.isInfinite()) 1.4f else 1.0f)
}
