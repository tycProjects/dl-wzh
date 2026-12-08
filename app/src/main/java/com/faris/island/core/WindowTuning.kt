package com.faris.island.core

/**
 * One place for the drawing-window size, so the window (IslandAccessibilityService) and the content
 * that must fit inside it (IslandRoot's WhatsApp stack cap) can never disagree.
 *
 * The window is a fixed-size surface. Its graphics buffers cost width x height x 4 bytes each, and the
 * system keeps about four of them. 0.48 of the screen height holds the largest media card and a
 * banner; longer WhatsApp stacks overlap and scroll.
 */
object WindowTuning {
    /** Same window height in every mode (Normal and Low-End differ only in the glass effect). */
    val HEIGHT_FRACTION: Float get() = 0.48f

    /**
     * the panel's own measured height (AiPanel), the expanded host height (IslandRoot), and the
     * touch window (IslandAccessibilityService). Before, the panel could measure up to ~0.94 of
     * the screen while the touch window was hard-capped at 0.78 — stretching the panel "sampai
     * mentok" put the chip row and the command field below the touchable surface, so taps fell
     * through to the system. With this single cap the chips are ALWAYS inside the touch window.
     *
     * screen), but the DRAW WINDOW surface that hosts it stops reaching the full display: the
     * window is roughly four graphics buffers of width x height x 4 bytes, so every 10 dp of cap
     * is real RAM. All three sides read this same function, so panel, host and touch window stay
     * in exact agreement.
     */
    fun aiPanelCapDp(screenHeightDp: Float, capsuleHDp: Float, offsetYDp: Float): Float =
        (screenHeightDp * 0.46f - capsuleHDp.coerceIn(com.faris.island.core.CutoutProfile.PORTRAIT_HEIGHT_MIN_DP.toFloat(), 64f) -
            offsetYDp.coerceAtLeast(0f) - 12f).coerceAtLeast(240f)

    /**
     * the panel is actually open (IslandActivity.Ai). The old unconditional reserve (measured
     * height or 420 dp whenever AI was enabled) kept the window surface near full height forever
     * after the first panel use — that surface (about four graphics buffers of width x height x 4
     * bytes) was the single biggest chunk of the app's GL/RSS memory while the screen is on, and
     * is exactly the "lama-lama RAM naik lagi" report. While open the SHARED CAP is reserved
     * (not the measured height): one window resize per open and per close, zero churn while the
     * panel measures itself, and the panel can never grow past the room it reserved.
     */
    fun aiPanelWindowReserveDp(
        screenHeightDp: Float,
        capsuleHDp: Float,
        offsetYDp: Float,
        aiEnabled: Boolean,
        panelOpen: Boolean
    ): Float = if (aiEnabled && panelOpen) aiPanelCapDp(screenHeightDp, capsuleHDp, offsetYDp) else 0f

    /**
     * Window height in dp. A fraction of the screen height is right in portrait, but in landscape the screen is
     * only ~320-400 dp tall, so a fraction would cut the expanded card off (seen in games). The window is
     * therefore never smaller than what the card needs ([requiredDp]), and never taller than the screen.
     */
    fun windowHeightDp(screenHeightDp: Float, requiredDp: Float): Float =
        maxOf(screenHeightDp * HEIGHT_FRACTION, requiredDp).coerceAtMost(screenHeightDp)

    /**
     * Full required height (dp) of the drawing window for the resting content budget.
     * The morph is critically damped and clamped to its endpoints, so no extra overshoot
     * reserve is allocated to the drawing surface.
     */
    fun drawWindowRequiredHeightDp(
        capsuleHDp: Float,
        offsetYDp: Float,
        cardDp: Float,
        compactBannerHDp: Float,
        standardBannerHDp: Float
    ): Float {
        val panelTop = capsuleHDp + offsetYDp.coerceAtLeast(0f)
        // Banner content: it sits capsuleH + 8 below the anchor; the reply row can add ~56 dp.
        val bannerContent = capsuleHDp + 8f + maxOf(compactBannerHDp, standardBannerHDp) + 56f
        val content = maxOf(cardDp, bannerContent)
        return panelTop + content + 56f
    }

    /** Clear room on each side of the widest content, so edges and the WhatsApp bubble are never cut. */
    const val LANE_EDGE_DP = 8f

    /**
     * Both orientations: the expanded card grows by the bulge (up to 10 % of its size). The draw window
     * must still hold the bulged card, or the bulge is cut by the window edge. The reserve is visual only:
     * the draw window is always FLAG_NOT_TOUCHABLE, and the touch window stays exactly the visible panel.
     */
    const val BULGE_RESERVE: Float = 1.12f

    /**
     * Width of the drawing window (its "lane"). The window is centred on the screen and the scene is
     * centred inside it, so the capsule keeps its exact screen position at any lane width. The lane only
     * has to cover the widest state the island can show, and it is set from settings, never mid-morph.
     */
    fun laneWidthDp(screenWidthDp: Float, widestContentDp: Float): Float =
        (widestContentDp + 2f * LANE_EDGE_DP).coerceAtMost(screenWidthDp)
}
