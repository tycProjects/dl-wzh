package com.faris.island.ai

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class GestureGeometryTest {
    @Test
    fun upSwipeMovesFingerUp() {
        assertArrayEquals(intArrayOf(500, 1440, 500, 560), ScrollGeometry.swipeFor("UP", 1000, 2000))
    }

    @Test
    fun leftSwipeRunsAcrossMiddleRow() {
        assertArrayEquals(intArrayOf(780, 1000, 220, 1000), ScrollGeometry.swipeFor("LEFT", 1000, 2000))
    }

    @Test
    fun rightSwipeRunsAcrossMiddleRow() {
        assertArrayEquals(intArrayOf(220, 1000, 780, 1000), ScrollGeometry.swipeFor("right", 1000, 2000))
    }

    @Test
    fun holdCommandStartsAndEndsAtSamePoint() {
        assertEquals("input swipe 5 6 5 6 700", HumanInput.holdCommand(5, 6, 700))
    }
}
