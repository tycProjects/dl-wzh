package com.faris.island.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicCardBackdropMathTest {
    @Test fun fiftyPercentMatchesReferenceRadius() {
        assertEquals(28f, musicBlurRadiusDp(50), 1e-4f)
    }

    @Test fun strengthIsClamped() {
        assertEquals(0f, musicBlurRadiusDp(-10), 0f)
        assertEquals(56f, musicBlurRadiusDp(200), 1e-4f)
    }

    @Test fun equalCornersNeedNoInset() {
        assertEquals(0, backdropHorizontalInset(340, 120, 24f, 24f))
    }

    @Test fun unequalOversizedCornersInsetHorizontally() {
        assertTrue(backdropHorizontalInset(340, 120, 80f, 10f) > 0)
    }

    @Test fun emptyGeometryIsDetected() {
        val g = MusicCardBackdropGeometry(10f, 10f, 10f, 50f, 20f, 20f, 50)
        assertTrue(g.isEmpty)
        assertFalse(MusicCardBackdropGeometry(0f, 0f, 100f, 50f, 20f, 20f, 50).isEmpty)
    }
}
