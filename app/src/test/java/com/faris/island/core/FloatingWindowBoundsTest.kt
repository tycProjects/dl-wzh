package com.faris.island.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingWindowBoundsTest {
    @Test
    fun windowIsCentredOnDropAndKeepsSize() {
        val b = FloatingWindow.boundsAround(1080, 2400, 540, 1200)
        assertEquals((1080 * 0.56f).toInt(), b.right - b.left)
        assertEquals((2400 * 0.42f).toInt(), b.bottom - b.top)
        assertTrue(kotlin.math.abs((b.left + b.right) / 2 - 540) <= 1)
        assertTrue(kotlin.math.abs((b.top + b.bottom) / 2 - 1200) <= 1)
    }

    @Test
    fun windowIsClampedInsideDisplay() {
        val tl = FloatingWindow.boundsAround(1080, 2400, 0, 0)
        assertEquals(0, tl.left)
        assertEquals(0, tl.top)
        val br = FloatingWindow.boundsAround(1080, 2400, 5000, 5000)
        assertEquals(1080, br.right)
        assertEquals(2400, br.bottom)
    }
}
