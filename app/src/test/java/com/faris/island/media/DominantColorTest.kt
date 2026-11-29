package com.faris.island.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DominantColorTest {
    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun redArtworkGivesRed() {
        val pixels = IntArray(256) { argb(230, 20, 25) }
        assertEquals(argb(230, 20, 25), DominantColor.fromArgb(pixels))
    }

    @Test fun grayArtworkGivesGrayNotColor() {
        val pixels = IntArray(256) { argb(120, 120, 120) }
        assertEquals(argb(120, 120, 120), DominantColor.fromArgb(pixels))
    }

    @Test fun minorityColourDoesNotBeatTheArtwork() {
        // Mostly gray with a tiny blue spot: the gray wins, the spot is under the 10% share.
        val pixels = IntArray(256) { if (it < 4) argb(20, 60, 230) else argb(128, 128, 128) }
        assertEquals(argb(128, 128, 128), DominantColor.fromArgb(pixels))
    }

    @Test fun darkAndTransparentPixelsAreIgnored() {
        val pixels = IntArray(256) { if (it < 128) argb(5, 5, 5) else (0x00 shl 24) or 0x00FF00 }
        assertNull(DominantColor.fromArgb(pixels))
    }

    @Test fun dominantHueWinsOverSmallerHue() {
        val pixels = IntArray(256) { if (it < 180) argb(30, 200, 60) else argb(200, 40, 200) }
        assertEquals(argb(30, 200, 60), DominantColor.fromArgb(pixels))
    }
}
