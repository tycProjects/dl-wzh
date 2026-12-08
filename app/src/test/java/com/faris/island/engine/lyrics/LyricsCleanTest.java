package com.faris.island.engine.lyrics;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LyricsCleanTest {

    @Test
    public void uploadLabelsAndCreditsAreRemoved() {
        assertEquals("Dracula", TrackIdentity.cleanTitle("Dracula (feat. JENNIE)"));
        assertEquals("Song", TrackIdentity.cleanTitle("Song (Official Video)"));
        assertEquals("Song", TrackIdentity.cleanTitle("Song [Lyrics]"));
        assertEquals("Song", TrackIdentity.cleanTitle("Song - feat. X"));
    }

    @Test
    public void recordingVersionsAreKept() {
        assertEquals("Song (Remix)", TrackIdentity.cleanTitle("Song (Remix)"));
        assertEquals("Song (Live)", TrackIdentity.cleanTitle("Song (Live)"));
    }

    @Test
    public void topicSuffixIsRemovedFromArtist() {
        assertEquals("Coldplay", TrackIdentity.cleanArtist("Coldplay - Topic"));
    }

    @Test
    public void kugouCreditLinesAtEdgesAreRemoved() {
        String lrc = "[00:00.00]作词 : A\n[00:01.00]作曲 : B\n[00:05.00]satu\n[00:09.00]Chorus: dua\n[03:50.00]编曲 : C\n";
        String out = LyricsFetcher.cleanKugouLrc(lrc);
        assertFalse(out.contains("作词"));
        assertFalse(out.contains("编曲"));
        assertTrue(out.contains("[00:05.00]satu"));
        assertTrue(out.contains("[00:09.00]Chorus: dua"));
    }

    @Test
    public void kugouInstrumentalNoticeYieldsNull() {
        assertNull(LyricsFetcher.cleanKugouLrc("[00:00.00]纯音乐，请欣赏\n"));
    }
}
