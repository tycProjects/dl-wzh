package com.faris.island.engine.lyrics;

import java.util.List;

/**
 * Memilih satu kandidat dari hasil penyedia. Kandidat ditolak bila judul atau artis tidak sama persis,
 * durasinya terlalu jauh, atau lirik sinkronnya tidak layak.
 */
public final class LyricsPicker {
    /** Selisih durasi terbesar yang masih dianggap lagu yang sama. */
    public static final long MAX_DURATION_DIFF_MS = 20_000L;

    public static final class Candidate {
        public final String trackName;
        public final String artistName;
        public final long durationMs;
        public final String syncedLrc;

        public Candidate(String trackName, String artistName, long durationMs, String syncedLrc) {
            this.trackName = trackName;
            this.artistName = artistName;
            this.durationMs = durationMs;
            this.syncedLrc = syncedLrc;
        }
    }

    private LyricsPicker() {}

    /** Kandidat terbaik (selisih durasi terkecil), atau null bila tidak ada yang lolos. */
    public static Candidate pick(List<Candidate> candidates, String title, String artist, long durationMs) {
        Candidate best = null;
        long bestDiff = Long.MAX_VALUE;
        if (candidates == null) return null;
        for (Candidate c : candidates) {
            if (c == null || c.syncedLrc == null || c.syncedLrc.isEmpty()) continue;
            if (!TrackIdentity.same(c.trackName, title)) continue;
            if (artist != null && !artist.trim().isEmpty() && !TrackIdentity.same(c.artistName, artist)) continue;
            long diff = 0L;
            if (durationMs > 0 && c.durationMs > 0) {
                diff = Math.abs(c.durationMs - durationMs);
                if (diff > MAX_DURATION_DIFF_MS) continue;
            }
            if (LrcParser.parse(c.syncedLrc, c.durationMs > 0 ? c.durationMs : durationMs).isEmpty()) continue;
            if (diff < bestDiff) {
                bestDiff = diff;
                best = c;
            }
        }
        return best;
    }
}
