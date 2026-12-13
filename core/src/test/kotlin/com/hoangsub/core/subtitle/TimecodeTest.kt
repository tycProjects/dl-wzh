package com.hoangsub.core.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimecodeTest {

    @Test
    fun `parses common timecodes`() {
        assertEquals(3_500L, Timecode.parse("00:00:03,500"))
        assertEquals(3_500L, Timecode.parse("0:0:3.5"))
        assertEquals(83_500L, Timecode.parse("01:23,500"))
        assertEquals(3_723_000L, Timecode.parse("1:02:03"))
    }

    @Test
    fun `rejects invalid timecodes`() {
        assertNull(Timecode.parse("abc"))
        assertNull(Timecode.parse("00:99:00,000"))
        assertNull(Timecode.parse(""))
    }

    @Test
    fun `formats`() {
        assertEquals("00:00:03,500", Timecode.formatSrt(3_500))
        assertEquals("00:00:03.500", Timecode.formatVtt(3_500))
        assertEquals("0:00:03.50", Timecode.formatAss(3_500))
        assertEquals("1:23", Timecode.formatClock(83_000))
        assertEquals("1:02:03", Timecode.formatClock(3_723_000))
    }

    @Test
    fun `parses offsets in seconds`() {
        assertEquals(1_500L, Timecode.parseOffsetSeconds("1.5"))
        assertEquals(-500L, Timecode.parseOffsetSeconds("-0,5"))
        assertNull(Timecode.parseOffsetSeconds("abc"))
    }
}
