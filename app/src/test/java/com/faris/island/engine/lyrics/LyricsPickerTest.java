package com.faris.island.engine.lyrics;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LyricsPickerTest {
    private static final String LRC = "[00:01.00]satu\n[00:05.00]dua\n";

    private static LyricsPicker.Candidate c(String track, String artist, long durMs) {
        return new LyricsPicker.Candidate(track, artist, durMs, LRC);
    }

    @Test
    public void caseAndPunctuationDoNotMatter() {
        assertTrue(TrackIdentity.same("HELLO, World!", "hello world"));
        assertFalse(TrackIdentity.same("Dia", "Diana"));
    }

    @Test
    public void multipleArtistsAreSplitAndCompared() {
        assertEquals(3, TrackIdentity.artistKeys("Ava, Ben & Cici").size());
        assertEquals(TrackIdentity.ARTIST_FULL, TrackIdentity.artistMatch("ben & ava, cici", "Ava, Ben & Cici"));
        assertEquals(TrackIdentity.ARTIST_PARTIAL, TrackIdentity.artistMatch("Ben", "Ava, Ben & Cici"));
        assertEquals(TrackIdentity.ARTIST_NONE, TrackIdentity.artistMatch("Dodi", "Ava, Ben & Cici"));
        assertEquals("Ava", TrackIdentity.primaryArtist("Ava feat. Ben"));
    }

    @Test
    public void xAndFeatSeparatorsWork() {
        assertEquals(TrackIdentity.ARTIST_FULL, TrackIdentity.artistMatch("Ben feat Ava", "Ava x Ben"));
        // "Xavier" must not be split on the letter x.
        assertEquals(1, TrackIdentity.artistKeys("Xavier").size());
    }

    @Test
    public void fullArtistMatchWinsOverPartial() {
        LyricsPicker.Candidate partial = c("Lagu", "Ben", 200_000L);
        LyricsPicker.Candidate full = c("lagu", "Ava, Ben & Cici", 201_000L);
        LyricsPicker.Candidate picked = LyricsPicker.pick(Arrays.asList(partial, full), "Lagu", "ava, ben & cici", 200_000L);
        assertEquals(full, picked);
    }

    @Test
    public void partialArtistIsAcceptedWhenNothingBetterExists() {
        LyricsPicker.Candidate partial = c("Lagu", "Ben", 200_000L);
        assertEquals(partial, LyricsPicker.pick(Arrays.asList(partial), "Lagu", "Ava, Ben & Cici", 200_000L));
    }

    @Test
    public void noSharedArtistOrWrongTitleIsRejected() {
        assertNull(LyricsPicker.pick(Arrays.asList(c("Lagu", "Dodi", 200_000L)), "Lagu", "Ava, Ben", 200_000L));
        assertNull(LyricsPicker.pick(Arrays.asList(c("Lain", "Ava", 200_000L)), "Lagu", "Ava", 200_000L));
    }
    @Test
    public void nearDurationBeatsFullArtistMatchWithAMismatchedVersion() {
        // Versi dengan artis penuh tetapi durasi beda 8 detik (intro lain) kalah dari versi dengan durasi dekat.
        LyricsPicker.Candidate otherCut = c("Lagu", "Ava, Ben & Cici", 208_000L);
        LyricsPicker.Candidate sameCut = c("Lagu", "Ben", 200_500L);
        LyricsPicker.Candidate picked = LyricsPicker.pick(Arrays.asList(otherCut, sameCut), "Lagu", "ava, ben & cici", 200_000L);
        assertEquals(sameCut, picked);
    }

    @Test
    public void candidateBeyondTheRejectWindowIsIgnoredEvenWithFullArtist() {
        LyricsPicker.Candidate far = c("Lagu", "Ava, Ben & Cici", 220_000L);
        assertNull(LyricsPicker.pick(Arrays.asList(far), "Lagu", "ava, ben & cici", 200_000L));
    }
}
