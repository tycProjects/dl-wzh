package com.faris.island.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpticalGlassMathTest {

    @Test fun gravityAtRestIsCentered() {
        val tilt = opticalTiltFromGravity(0f, 0f, 0)
        assertEquals(0f, tilt.x, 0f)
        assertEquals(0f, tilt.y, 0f)
    }

    @Test fun gravityIsClampedToUnitRange() {
        val tilt = opticalTiltFromGravity(100f, -100f, 0)
        assertEquals(1f, tilt.x, 0f)
        assertEquals(-1f, tilt.y, 0f)
    }

    @Test fun nonFiniteGravityFallsBackToZero() {
        val tilt = opticalTiltFromGravity(Float.NaN, Float.POSITIVE_INFINITY, 0)
        assertEquals(0f, tilt.x, 0f)
        assertEquals(0f, tilt.y, 0f)
    }

    @Test fun rotationRemapsAxesLikeTheReference() {
        val base = opticalTiltFromGravity(9.81f, 0f, 0)
        val quarter = opticalTiltFromGravity(9.81f, 0f, 1)
        assertEquals(base.x, 1f, 1e-4f)
        assertEquals(0f, quarter.x, 1e-4f)
        assertEquals(-1f, quarter.y, 1e-4f)
    }

    @Test fun rotationWrapsAroundFourTurns() {
        val a = opticalTiltFromGravity(3f, 4f, 1)
        val b = opticalTiltFromGravity(3f, 4f, 5)
        assertEquals(a.x, b.x, 0f)
        assertEquals(a.y, b.y, 0f)
    }

    @Test fun filterConvergesTowardTarget() {
        val filter = OpticalTiltFilter()
        var t = 0L
        var value = OpticalTilt.Zero
        repeat(120) {
            t += 16_000_000L
            value = filter.update(OpticalTilt(1f, -1f), t)
        }
        assertTrue(value.x > 0.99f)
        assertTrue(value.y < -0.99f)
    }

    @Test fun filterResetReturnsToZero() {
        val filter = OpticalTiltFilter()
        filter.update(OpticalTilt(1f, 1f), 1_000_000_000L)
        filter.reset()
        assertEquals(OpticalTilt.Zero, filter.value)
    }

    @Test fun zeroSizeGeometryIsInvalid() {
        assertFalse(OpticalGeometry(0f, 100f).valid)
        assertFalse(OpticalGeometry(100f, Float.NaN).valid)
        assertTrue(OpticalGeometry(340f, 120f).valid)
    }

    @Test fun rimWidthsStayWithinTheShape() {
        val g = OpticalGeometry(340f, 16f, 1f)
        assertTrue(g.softRim <= 16f * 0.22f + 1e-4f || g.softRim == 0.5f)
        assertTrue(g.lip >= 0.4f)
    }

    @Test fun lightMovesWithTilt() {
        val g = OpticalGeometry(340f, 120f, 1f)
        val left = g.lightX
        g.update(-1f, 0f)
        assertTrue(g.lightX != left)
    }
}
