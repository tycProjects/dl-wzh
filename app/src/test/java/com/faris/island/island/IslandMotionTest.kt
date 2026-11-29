package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression checks for the scalar easing used by the capsule open/close choreography. */
class IslandMotionTest {
    @Test
    fun smoothIsBoundedAndClampedAtBothEnds() {
        assertEquals(0f, smooth(-2f, 0f, 1f), 0f)
        assertEquals(0f, smooth(0f, 0f, 1f), 0f)
        assertEquals(1f, smooth(1f, 0f, 1f), 0f)
        assertEquals(1f, smooth(3f, 0f, 1f), 0f)
    }

    @Test
    fun smoothProgressIsMonotonic() {
        var previous = smooth(0f, 0f, 1f)
        for (step in 1..100) {
            val current = smooth(step / 100f, 0f, 1f)
            assertTrue("progress must not move backwards at step $step", current >= previous)
            assertTrue("progress must remain within 0..1", current in 0f..1f)
            previous = current
        }
    }

    @Test
    fun smoothHasStableStartAndEndValues() {
        assertEquals(0f, smooth(0.2f, 0.2f, 0.8f), 0f)
        assertEquals(1f, smooth(0.8f, 0.2f, 0.8f), 0f)
    }

    @Test
    fun closeContentRetractsBeforeSurfaceFinishesMorphing() {
        assertEquals(1f, closeContentProgress(1f), 0f)
        assertEquals(0f, closeContentProgress(0f), 0f)
        // At 40% remaining panel progress, the content is already mostly retracted.
        assertTrue(closeContentProgress(0.40f) < 0.40f)
        var previous = closeContentProgress(1f)
        for (step in 1..100) {
            val reveal = 1f - step / 100f
            val current = closeContentProgress(reveal)
            assertTrue("content progress must remain monotonic", current <= previous)
            previous = current
        }
    }

    @Test
    fun closeMotionSurfaceStaysOpaqueWhileContractingAndYieldsOnlyAtTheEnd() {
        assertEquals(1f, closeMotionSurfaceAlpha(1f), 0f)
        assertEquals(1f, closeMotionSurfaceAlpha(0.22f), 0f)
        assertEquals(0f, closeMotionSurfaceAlpha(0.03f), 0f)
        assertEquals(0f, closeMotionSurfaceAlpha(0f), 0f)
        assertTrue(closeMotionSurfaceAlpha(0.12f) in 0.01f..0.99f)
        var previous = closeMotionSurfaceAlpha(1f)
        for (step in 1..100) {
            val reveal = 1f - step / 100f
            val alpha = closeMotionSurfaceAlpha(reveal)
            assertTrue("surface alpha must fade monotonically", alpha <= previous)
            previous = alpha
        }
    }

    @Test
    fun platformDropShadowIsDisabledForEveryClosingFrame() {
        for (step in 0..100) {
            val reveal = 1f - step / 100f
            assertEquals("close path must not cast an overhanging platform shadow", 0f,
                closeShadowAlpha(reveal), 0f)
        }
    }

    @Test
    fun compactReceiverStartsOnceTheShellIsANarrowBarAndIsCompleteBeforeTheGlassYields() {
        assertEquals(0f, closeCompactHandoffAlpha(1f), 0f)
        assertEquals(0f, closeCompactHandoffAlpha(0.50f), 0f)
        assertEquals(1f, closeCompactHandoffAlpha(0.12f), 0.0001f)
        assertEquals(1f, closeCompactHandoffAlpha(0f), 0f)
        // The pill is already mostly visible when the broad glass starts to yield (reveal 0.22).
        assertTrue(closeCompactHandoffAlpha(0.22f) > 0.7f)
    }

    @Test
    fun morphCornerRadiusRemainsCapsuleAtCompactEndpoint() {
        assertEquals(15f, islandMorphCornerRadiusDp(30f, 22f, 0f, opening = false), 0f)
        assertEquals(22f, islandMorphCornerRadiusDp(30f, 22f, 1f, opening = false), 0f)
        assertEquals(15f, islandMorphCornerRadiusDp(30f, 22f, 0f, opening = true), 0f)
        assertEquals(22f, islandMorphCornerRadiusDp(30f, 22f, 1f, opening = true), 0f)
    }

    @Test
    fun compactReceiverNeverScalesBeyondTheCutoutEndpoint() {
        for (step in 0..200) {
            val reveal = 1f - step / 200f
            val scaleX = closeReceiverScaleX(reveal, 1f)
            val scaleY = closeReceiverScaleY(reveal, 1f)
            assertTrue("receiver X must remain within endpoint bounds", scaleX in 0f..1f)
            assertTrue("receiver Y must remain within endpoint bounds", scaleY in 0f..1f)
        }
        assertEquals(1f, closeReceiverScaleX(0f, 1f), 0f)
        assertEquals(1f, closeReceiverScaleY(0f, 1f), 0f)
    }

    @Test
    fun closeJellyPulseIsSmallAndReturnsExactlyToRest() {
        assertEquals(0f, closeJellyPulse(1f), 0.000001f)
        assertEquals(0f, closeJellyPulse(0f), 0.000001f)
        var maxAbs = 0f
        for (step in 0..100) {
            val pulse = closeJellyPulse(1f - step / 100f)
            maxAbs = maxOf(maxAbs, kotlin.math.abs(pulse))
        }
        assertTrue("recoil must stay subtle", maxAbs <= 0.033f)
    }

    @Test
    fun bannerTuckScaleAndAlphaStayInExpectedRanges() {
        for (step in 0..100) {
            val progress = step / 100f
            assertTrue(tuckScaleX(progress) in 0.46f..1f)
            assertTrue(tuckScaleY(progress) in 0.30f..1f)
            assertTrue(tuckAlpha(progress) in 0f..1f)
        }
        assertEquals(1f, tuckAlpha(0f), 0f)
        assertEquals(0f, tuckAlpha(1f), 0f)
    }

    @Test
    fun closeIsTimeBasedUnrushedAndNeverBelowTheFloor() {
        val spring = androidx.compose.animation.core.spring<Float>()
        val settings = com.faris.island.data.IslandSettings()
        val close = islandMorphSpring(settings, opening = false)
        assertTrue("close must be a duration-based tween, not a front-loaded spring",
            close is androidx.compose.animation.core.DurationBasedAnimationSpec<*>)
        assertTrue(spring !is androidx.compose.animation.core.DurationBasedAnimationSpec<*>)
        assertTrue(closeTweenMs(0.5f) in 1000..1100)
        assertTrue(closeTweenMs(0.05f) > closeTweenMs(0.5f))
        assertEquals(700, closeTweenMs(2f))
        assertTrue(closeTweenMs(0.05f) <= 2200)
    }

    @Test
    fun closeShellHeightLeadsWidthAndStaysWithinBounds() {
        assertEquals(1f, closeShellHeightProgress(1f), 0f)
        assertEquals(1f, closeShellWidthProgress(1f), 0f)
        assertEquals(0f, closeShellHeightProgress(0f), 0f)
        assertEquals(0f, closeShellWidthProgress(0f), 0f)
        var prevH = 1f
        var prevW = 1f
        for (step in 0..200) {
            val reveal = 1f - step / 200f
            val h = closeShellHeightProgress(reveal)
            val w = closeShellWidthProgress(reveal)
            assertTrue("height must not collapse slower than width at $reveal", h <= w + 1e-6f)
            assertTrue(h in 0f..1f && w in 0f..1f)
            assertTrue("height monotonic", h <= prevH + 1e-6f)
            assertTrue("width monotonic", w <= prevW + 1e-6f)
            prevH = h
            prevW = w
        }
    }

    @Test
    fun contentHasLeftBeforeTheShellStartsToContract() {
        assertEquals(1f, closeContentProgress(0.94f), 0.0001f)
        assertEquals(0f, closeContentProgress(0.70f), 0f)
        // At the reveal where the content is gone, the shell is still essentially full height.
        assertTrue(closeShellHeightProgress(0.70f) > 0.85f)
        assertEquals(1f, closeShellHeightProgress(0.80f), 0f)
    }

    @Test
    fun closeShellIsSmallerThanCapsuleBeforeReveal030() {
        assertEquals(0f, closeShellHeightProgress(0.30f), 0f)
        assertEquals(0f, closeShellWidthProgress(0.30f), 0f)
        assertEquals(0f, closeShellHeightProgress(0.10f), 0f)
        assertEquals(0.70f, CLOSE_SHELL_END_WIDTH, 0f)
        assertEquals(0.80f, CLOSE_SHELL_END_HEIGHT, 0f)
    }

    @Test
    fun tuckPulseIsBoundedAndExactlyZeroAtBothEnds() {
        assertEquals(0f, closeTuckPulse(1f), 0f)
        assertEquals(0f, closeTuckPulse(0.22f), 0f)
        assertEquals(0f, closeTuckPulse(0f), 0f)
        var peak = 0f
        for (step in 0..220) {
            val pulse = closeTuckPulse(step / 1000f)
            assertTrue(pulse in 0f..1f)
            peak = maxOf(peak, pulse)
        }
        assertTrue(peak > 0.95f)
        assertEquals(0f, closeTuckAmplitude(com.faris.island.core.Elasticity.NONE), 0f)
        assertEquals(1f, closeTuckAmplitude(com.faris.island.core.Elasticity.HIGH), 0f)
        // Worst-case receiver compression: 4 % narrower, 2.4 % shorter, never above 1.
        assertTrue(closeReceiverScaleX(0.11f, 1f) >= 0.95f)
        assertTrue(closeReceiverScaleY(0.11f, 1f) >= 0.97f)
    }

    @Test
    fun cornerRadiusReachesTheCapsuleBeforeTheShellIsCapsuleSized() {
        val nearEnd = islandMorphCornerRadiusDp(30f, 22f, 0.14f, opening = false)
        assertEquals(15f, nearEnd, 0.001f)
    }

    @Test
    fun inkProfilesAlwaysGetAContrastingEdge() {
        assertTrue(inkNeedsDarkEdge(0xFFFFFF))
        assertTrue(inkNeedsDarkEdge(0xF2F2F2))
        assertTrue(!inkNeedsDarkEdge(0x000000))
        assertTrue(!inkNeedsDarkEdge(0x101010))
        for (sp in listOf(9f, 11f, 14f, 22f)) {
            assertTrue(inkEdgeDp(sp) in 1.0f..1.8f)
        }
        assertTrue(inkTrackingSp(9.5f) > inkTrackingSp(14f))
    }
}
