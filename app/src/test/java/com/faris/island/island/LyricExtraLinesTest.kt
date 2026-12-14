package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricExtraLinesTest {

    @Test
    fun oneOrTwoLinesNeedNoExtraLine() {
        assertEquals(0, lyricExtraLinesFor(1))
        assertEquals(0, lyricExtraLinesFor(2))
    }

    @Test
    fun eachLineBeyondTwoAddsOneExtraLineUpToTheCap() {
        assertEquals(1, lyricExtraLinesFor(3))
        assertEquals(2, lyricExtraLinesFor(4))
        // OutlinedText caps the count at maxLines = 2 + LYRIC_MAX_EXTRA_LINES; a defensive clamp keeps the card bounded.
        assertEquals(LYRIC_MAX_EXTRA_LINES, lyricExtraLinesFor(5))
        assertEquals(2, lyricExtraLinesFor(9))
    }

    @Test
    fun lineHeightScalesWithFontSizeAndIsClamped() {
        assertEquals(14 * 1.3f, lyricLineHeightDp(14), 0.001f)
        assertEquals(9 * 1.3f, lyricLineHeightDp(2), 0.001f)
        assertEquals(22 * 1.3f, lyricLineHeightDp(99), 0.001f)
    }
}
