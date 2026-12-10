package com.faris.island.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricTimingTest {
    private val lines = listOf(
        LyricLine(1_000L, "satu"),
        LyricLine(5_000L, "dua"),
        LyricLine(9_000L, "tiga"),
    )

    @Test fun beforeFirstLineIsMinusOne() {
        assertEquals(-1, LyricTiming.lineIndexAt(lines, 0L))
    }

    @Test fun exactStartBelongsToThatLine() {
        assertEquals(0, LyricTiming.lineIndexAt(lines, 1_000L))
        assertEquals(1, LyricTiming.lineIndexAt(lines, 5_000L))
    }

    @Test fun betweenLinesStaysOnPreviousLine() {
        assertEquals(1, LyricTiming.lineIndexAt(lines, 7_500L))
    }

    @Test fun afterLastLineStaysOnLastLine() {
        assertEquals(2, LyricTiming.lineIndexAt(lines, 999_999L))
    }

    @Test fun emptyListIsMinusOne() {
        assertEquals(-1, LyricTiming.lineIndexAt(emptyList(), 123L))
        assertNull(LyricTiming.nextChangeAt(emptyList(), 123L))
    }

    @Test fun nextChangeIsStartOfFollowingLine() {
        assertEquals(5_000L, LyricTiming.nextChangeAt(lines, 2_000L))
        assertEquals(9_000L, LyricTiming.nextChangeAt(lines, 5_000L))
    }

    @Test fun noChangeAfterLastLine() {
        assertNull(LyricTiming.nextChangeAt(lines, 9_500L))
    }
}
