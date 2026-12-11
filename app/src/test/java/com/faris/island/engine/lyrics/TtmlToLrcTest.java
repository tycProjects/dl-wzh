package com.faris.island.engine.lyrics;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

public class TtmlToLrcTest {
    private static final String TTML =
            "<tt xmlns=\"http://www.w3.org/ns/ttml\" xmlns:ttm=\"http://www.w3.org/ns/ttml#metadata\"><body><div>"
            + "<p begin=\"27.395\" end=\"28.960\" ttm:agent=\"v1\">"
            + "<span begin=\"27.395\" end=\"27.549\">I</span> "
            + "<span begin=\"27.549\" end=\"27.740\">e</span><span begin=\"27.740\" end=\"28.100\">nough</span>"
            + "<span ttm:role=\"x-translation\">terjemahan</span>"
            + "</p>"
            + "<p begin=\"1:02.5\"><span ttm:role=\"x-bg\">(latar)</span>Baris dua</p>"
            + "<p>tanpa waktu</p>"
            + "</div></body></tt>";

    @Test
    public void eachParagraphBecomesOneTimedLine() {
        String lrc = TtmlToLrc.convert(TTML);
        assertTrue(lrc.startsWith("[00:27.39]I enough\n"));
        assertTrue(lrc.contains("[01:02.50]Baris dua\n"));
    }

    @Test
    public void translationsAndBackgroundVocalsAreDropped() {
        String lrc = TtmlToLrc.convert(TTML);
        assertFalse(lrc.contains("terjemahan"));
        assertFalse(lrc.contains("latar"));
    }

    @Test
    public void paragraphsWithoutTimeAreSkipped() {
        assertFalse(TtmlToLrc.convert(TTML).contains("tanpa waktu"));
    }

    @Test
    public void unparseableInputGivesEmpty() {
        assertEquals("", TtmlToLrc.convert("<tt><p begin=\"x\">"));
        assertEquals("", TtmlToLrc.convert(null));
    }

    @Test
    public void timeFormatsParse() {
        assertEquals(27395L, TtmlToLrc.parseTimeMs("27.395"));
        assertEquals(62500L, TtmlToLrc.parseTimeMs("1:02.5"));
        assertEquals(62500L, TtmlToLrc.parseTimeMs("00:01:02.500"));
        assertEquals(-1L, TtmlToLrc.parseTimeMs("abc"));
    }

    @Test
    public void convertedLrcIsReadableByLrcParser() {
        assertEquals(2, LrcParser.parse(TtmlToLrc.convert(TTML), 120_000L).size());
    }

    @Test
    public void rawTtmlPassesThroughUnwrap() {
        // Amplop JSON diuji di perangkat dengan org.json asli; stub sandbox tidak mengurai JSON.
        assertEquals("<tt/>", LyricsFetcher.unwrapTtml("<tt/>"));
    }
}
