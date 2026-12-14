package com.faris.island.core

import org.junit.Assert.assertTrue
import org.junit.Test

class OpticalEdgeDepthTest {

    @Test fun deeperEdgesAreThicker() {
        val shallow = OpticalGeometry(340f, 120f, 1f, depth = 0.1f).lensWidth
        val deep = OpticalGeometry(340f, 120f, 1f, depth = 0.9f).lensWidth
        assertTrue(deep > shallow)
    }

    @Test fun bevelStaysWithinHalfTheCardHeight() {
        val g = OpticalGeometry(340f, 40f, 1f, depth = 1f)
        assertTrue(g.lensWidth <= 40f * 0.32f + 1e-4f)
    }

    @Test fun invalidDepthFallsBackToDefault() {
        val nan = OpticalGeometry(340f, 120f, 1f, depth = Float.NaN).lensWidth
        val default = OpticalGeometry(340f, 120f, 1f).lensWidth
        assertTrue(kotlin.math.abs(nan - default) < 1e-4f)
    }
}
