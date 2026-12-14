package com.faris.island.island

import com.faris.island.core.IslandActivity
import com.faris.island.core.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpandedLyricFitTest {
    private val base = 360
    private val screen = 1000
    private val longLine = "Ini baris lirik yang sangat panjang sekali untuk menguji kartu expand game melebar"

    private fun media(lyrics: List<LyricLine>) = IslandActivity.Media(
        id = "fit-test",
        title = "Judul",
        artist = "Artis",
        lyrics = lyrics,
        position = 0L,
    )

    @Test
    fun shortLyricKeepsBaseWidth() {
        val m = media(listOf(LyricLine(0L, "hey")))
        assertEquals(base, GameCapsuleSizing.expandedFitWidthDp(m, base, screen, 0L, 1f))
    }

    @Test
    fun longLyricWidensBeyondBase() {
        val m = media(listOf(LyricLine(0L, longLine)))
        val w = GameCapsuleSizing.expandedFitWidthDp(m, base, screen, 0L, 1f)
        assertTrue("lirik panjang harus melebarkan kartu", w > base)
        assertTrue("tidak boleh melewati lebar layar", w <= screen - 24)
    }

    @Test
    fun cardReturnsToBaseWhenLyricIsShortAgain() {
        val m = media(listOf(LyricLine(0L, longLine), LyricLine(5_000L, "hey")))
        assertTrue(GameCapsuleSizing.expandedFitWidthDp(m, base, screen, 1_000L, 1f) > base)
        assertEquals(base, GameCapsuleSizing.expandedFitWidthDp(m, base, screen, 6_000L, 1f))
    }

    @Test
    fun nullMediaKeepsBase() {
        assertEquals(base, GameCapsuleSizing.expandedFitWidthDp(null, base, screen, 0L, 1f))
    }
}
