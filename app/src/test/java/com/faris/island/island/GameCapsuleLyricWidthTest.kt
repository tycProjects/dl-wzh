package com.faris.island.island

import com.faris.island.core.IslandActivity
import com.faris.island.core.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameCapsuleLyricWidthTest {
    private val longLine = "Ini baris lirik yang sangat panjang sekali untuk menguji lebar kapsul game"
    private val h = 30f
    private val scale = 0.9f

    private fun media(id: String, lyrics: List<LyricLine>, pos: Long) = IslandActivity.Media(
        id = id,
        title = "Judul",
        artist = "Artis",
        lyrics = lyrics,
        position = pos,
    )

    @Test
    fun shortLyricUsesAdaptiveBaseInsteadOfConfiguredWidthAsHardMinimum() {
        val configured = 330
        val short = GameCapsuleSizing.widthDp("hey", configured, 1000, h, scale)
        assertTrue("short lyric should be narrower than the old 330 dp floor", short < configured)
        assertTrue("capsule must still reserve artwork, pixel and a readable text lane",
            short >= GameCapsuleSizing.chromeDp(h, scale) + 32)
    }

    @Test
    fun longerLyricsGrowTheAdaptiveCapsule() {
        val short = GameCapsuleSizing.widthDp("hey", 330, 1000, h, scale)
        val longer = GameCapsuleSizing.widthDp(longLine, 330, 1000, h, scale)
        assertTrue(longer > short)
    }

    @Test
    fun capsuleCanShrinkAfterLongLyricEnds() {
        val lyrics = listOf(LyricLine(0L, longLine), LyricLine(5_000L, "hey"))
        val m = media("adaptive-shrink", lyrics, pos = 1_000L)
        val expanded = GameCapsuleSizing.widthFor(m, 330, 1000, 1_000L, h, scale)
        val compact = GameCapsuleSizing.widthFor(m, 330, 1000, 6_000L, h, scale)
        assertTrue(compact < expanded)
    }


    @Test
    fun changingCodeLyricStyleInvalidatesWidthCache() {
        val old = CodeLyricStyle.enabled
        try {
            val lyrics = listOf(LyricLine(0L, longLine))
            val m = media("code-style-width", lyrics, pos = 0L)
            CodeLyricStyle.enabled = false
            val plainWidth = GameCapsuleSizing.widthFor(m, 330, 1000, 0L, h, scale)
            CodeLyricStyle.enabled = true
            val codeWidth = GameCapsuleSizing.widthFor(m, 330, 1000, 0L, h, scale)
            assertTrue(codeWidth > plainWidth)
        } finally {
            CodeLyricStyle.enabled = old
        }
    }

    @Test
    fun lineNeedIncludesArtworkAndEqualizerChrome() {
        val text = GameCapsuleSizing.textNeedDp(longLine, GameCapsuleSizing.innerFontSp(h, scale))
        assertTrue(GameCapsuleSizing.lineNeedDp(longLine, h, scale) > text)
    }

    @Test
    fun capsuleWidensBeforeLongLineStarts() {
        val lyrics = listOf(LyricLine(0L, "pendek"), LyricLine(5_000L, longLine))
        val m = media("widen", lyrics, pos = 1_000L)
        val w = GameCapsuleSizing.widthFor(m, 160, 1000, 1_000L, h, scale)
        assertTrue(w >= GameCapsuleSizing.widthDp(longLine, 160, 1000, h, scale))
    }

    @Test
    fun capsuleUsesLivePositionNotStaleSnapshot() {
        val lyrics = listOf(LyricLine(0L, "pendek"), LyricLine(5_000L, longLine))
        // Snapshot media.position masih di baris pertama, tetapi posisi live sudah di baris panjang.
        val m = media("live", lyrics, pos = 0L)
        val w = GameCapsuleSizing.widthFor(m, 160, 1000, 6_000L, h, scale)
        assertTrue(w >= GameCapsuleSizing.widthDp(longLine, 160, 1000, h, scale))
    }

    @Test
    fun laneCoversWidestLineWithChrome() {
        val lyrics = listOf(LyricLine(0L, "pendek"), LyricLine(5_000L, longLine))
        val m = media("lane", lyrics, pos = 0L)
        val w = GameCapsuleSizing.widthFor(m, 160, 1000, 0L, h, scale)
        assertTrue(GameCapsuleSizing.songLaneDp(m, 160, 1000, h, scale) >= w)
    }

    @Test
    fun lineNeedReservesRoomForPixel() {
        CompanionTuning.pixelEnabled = true
        val on = GameCapsuleSizing.lineNeedDp(longLine, h, scale)
        CompanionTuning.pixelEnabled = false
        val off = GameCapsuleSizing.lineNeedDp(longLine, h, scale)
        CompanionTuning.pixelEnabled = true
        assertTrue(on > off)
    }
}
