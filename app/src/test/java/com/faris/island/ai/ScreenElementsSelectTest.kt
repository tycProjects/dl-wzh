package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenElementsSelectTest {
    private fun el(i: Int, top: Int, editable: Boolean = false, focused: Boolean = false) =
        ScreenElements.Element(i, "e$i", editable, focused, 0, top, 10, top + 10)

    @Test fun keepsEverythingUnderTheCap() {
        assertEquals(5, ScreenElements.select((1..5).map { el(it, it * 10) }, 10).size)
    }

    @Test fun keepsFocusedFieldAtTheBottomEvenWhenTheCapIsFull() {
        val list = (1..200).map { el(it, it) } + el(999, 5000, editable = true, focused = true)
        val out = ScreenElements.select(list, 150)
        assertEquals(150, out.size)
        assertTrue(out.any { it.label == "e999" })
    }

    @Test fun keepsReadingOrderWhenTruncating() {
        val out = ScreenElements.select((1..300).map { el(it, it) }, 150)
        assertEquals(1, out.first().top)
        assertEquals(150, out.last().top)
    }
}
