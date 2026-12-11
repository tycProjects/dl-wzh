package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BannerSwipeTest {
    @Test fun fullWidthWindowKeepsOldBehaviour() {
        val cap = BannerSwipe.capPx(hostWidthPx = 1080, displayWidthPx = 1080, cardWidthPx = 1000f)
        assertTrue(cap.isInfinite())
        assertEquals(300f, BannerSwipe.renderOffset(300f, cap), 0f)
        assertEquals(-1400f, BannerSwipe.dismissTarget(-1f, 1000f, cap), 0f)
    }

    @Test fun narrowLandscapeWindowCapsAtTheFreeMargin() {
        // Landscape: screen 2400 px wide, lane 1100 px, card 1000 px -> 50 px free on each side.
        val cap = BannerSwipe.capPx(hostWidthPx = 1100, displayWidthPx = 2400, cardWidthPx = 1000f)
        assertEquals(50f, cap, 0.001f)
        // Never leaves the window, however far the finger goes, and is symmetric.
        assertTrue(BannerSwipe.renderOffset(5000f, cap) <= cap)
        assertEquals(-BannerSwipe.renderOffset(400f, cap), BannerSwipe.renderOffset(-400f, cap), 0.0001f)
        // Smooth: small moves follow the finger almost 1:1.
        assertEquals(1f, BannerSwipe.renderOffset(1f, cap), 0.05f)
        // Dismiss ends at one card width (alpha 0) instead of flying past the window.
        assertEquals(1000f, BannerSwipe.dismissTarget(1f, 1000f, cap), 0f)
    }

    @Test fun cardFillingTheWindowDoesNotTranslate() {
        val cap = BannerSwipe.capPx(hostWidthPx = 1000, displayWidthPx = 2400, cardWidthPx = 1000f)
        assertEquals(0f, cap, 0f)
        assertEquals(0f, BannerSwipe.renderOffset(300f, cap), 0f)
    }

    @Test fun unknownSizesFallBackToOldBehaviour() {
        assertTrue(BannerSwipe.capPx(0, 2400, 900f).isInfinite())
        assertTrue(BannerSwipe.capPx(1000, 0, 900f).isInfinite())
    }
}
