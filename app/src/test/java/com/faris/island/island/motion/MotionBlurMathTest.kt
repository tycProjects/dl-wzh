package com.faris.island.island.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionBlurMathTest {

    @Test
    fun slowMotionProducesNothing() {
        assertEquals(0f, MotionBlurMath.intensity(0f), 0f)
        assertEquals(0f, MotionBlurMath.intensity(MotionBlurMath.MIN_VELOCITY_PX_PER_S), 0f)
    }

    @Test
    fun fullSpeedSaturatesAndSignIsIgnored() {
        assertEquals(1f, MotionBlurMath.intensity(MotionBlurMath.FULL_VELOCITY_PX_PER_S * 4f), 0f)
        assertEquals(
            MotionBlurMath.intensity(2000f),
            MotionBlurMath.intensity(-2000f),
            0f
        )
    }

    @Test
    fun nonFiniteVelocityIsZero() {
        assertEquals(0f, MotionBlurMath.intensity(Float.NaN), 0f)
        assertEquals(0f, MotionBlurMath.intensity(Float.POSITIVE_INFINITY), 0f)
    }

    @Test
    fun onsetIsSmoothstepHalfAtMidpoint() {
        val mid = (MotionBlurMath.MIN_VELOCITY_PX_PER_S + MotionBlurMath.FULL_VELOCITY_PX_PER_S) / 2f
        assertEquals(0.5f, MotionBlurMath.intensity(mid), 0.01f)
    }

    @Test
    fun totalGhostAlphaStaysBelowLegibilityCap() {
        val total = MotionBlurMath.GHOSTS * MotionBlurMath.ghostAlpha(1f)
        assertEquals(MotionBlurMath.MAX_ALPHA, total, 1e-5f)
        assertTrue(MotionBlurMath.MAX_ALPHA <= 0.30f)
        assertEquals(0f, MotionBlurMath.ghostAlpha(0f), 0f)
    }

    @Test
    fun ghostDistanceGrowsWithIndexAndIntensity() {
        val near = MotionBlurMath.ghostDistanceDp(1f, 1)
        val far = MotionBlurMath.ghostDistanceDp(1f, MotionBlurMath.GHOSTS)
        assertTrue(near < far)
        assertEquals(MotionBlurMath.MAX_SPREAD_DP, far, 1e-4f)
        assertEquals(0f, MotionBlurMath.ghostDistanceDp(0f, 2), 0f)
    }
}
