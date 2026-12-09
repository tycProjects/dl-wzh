package com.faris.island.engine.lyrics;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LrcParserTest {

    @Test
    public void repeatedChorusStampsEachProduceALineWithCleanText() {
        String lrc = "[00:10.00][00:50.00]Reff di sini\n[00:20.00]Bait kedua\n";
        java.util.List<LrcParser.Line> lines = LrcParser.parse(lrc, 120_000L);
        assertEquals(3, lines.size());
        assertEquals(10_000L, lines.get(0).timeMs);
        assertEquals("Reff di sini", lines.get(0).text);
        assertEquals(20_000L, lines.get(1).timeMs);
        assertEquals(50_000L, lines.get(2).timeMs);
        assertEquals("Reff di sini", lines.get(2).text);
    }

    @Test
    public void offsetTagShiftsEveryLineEarlierAndNeverBelowZero() {
        String lrc = "[offset:+500]\n[00:01.00]satu\n[00:05.00]dua\n";
        java.util.List<LrcParser.Line> lines = LrcParser.parse(lrc, 120_000L);
        assertEquals(500L, lines.get(0).timeMs);
        assertEquals(4_500L, lines.get(1).timeMs);
    }

    @Test
    public void negativeOffsetShiftsLinesLater() {
        String lrc = "[offset:-300]\n[00:01.00]satu\n[00:05.00]dua\n";
        java.util.List<LrcParser.Line> lines = LrcParser.parse(lrc, 120_000L);
        assertEquals(1_300L, lines.get(0).timeMs);
    }

    @Test
    public void fractionDigitsAreReadCorrectly() {
        String lrc = "[00:01.5]a\n[00:02.05]b\n[00:03.123]c\n";
        java.util.List<LrcParser.Line> lines = LrcParser.parse(lrc, 120_000L);
        assertEquals(1_500L, lines.get(0).timeMs);
        assertEquals(2_050L, lines.get(1).timeMs);
        assertEquals(3_123L, lines.get(2).timeMs);
    }

    @Test
    public void metadataAndEmptyTextLinesAreSkipped() {
        String lrc = "[ti:Judul]\n[ar:Artis]\n[00:01.00]\n[00:02.00]satu\n[00:04.00]dua\n";
        assertEquals(2, LrcParser.parse(lrc, 120_000L).size());
    }

    @Test
    public void tooFewLinesOrLyricsFarPastTheEndAreRejected() {
        assertTrue(LrcParser.parse("[00:01.00]satu\n", 120_000L).isEmpty());
        assertTrue(LrcParser.parse("[00:01.00]a\n[10:00.00]b\n", 120_000L).isEmpty());
    }
}
