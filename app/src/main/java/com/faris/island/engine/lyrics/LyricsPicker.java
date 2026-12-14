package com.faris.island.engine.lyrics;

import java.util.List;

/**
 * Memilih satu kandidat lirik.
 *
 * Aturan:
 *  - judul harus sama (huruf besar-kecil dan tanda baca diabaikan);
 *  - artis cocok bila SEMUA nama sama (diutamakan) atau SETIDAKNYA SATU nama sama (diterima);
 *  - durasi tidak boleh terlalu jauh;
 *  - lirik sinkron harus bisa diurai.
 * Urutan pemilihan: kandidat dengan durasi dekat (<= NEAR_DIFF_MS) lebih dulu, lalu kecocokan artis penuh,
 * lalu selisih durasi terkecil. Kecocokan artis tidak boleh mengalahkan durasi yang jelas berbeda: waktu baris
 * lirik ditentukan oleh versi rekamannya.
 */
public final class LyricsPicker {
    /** Selisih durasi terbesar yang masih dianggap lagu yang sama. Versi lain (radio edit, live) biasanya
     *  berbeda intro-nya, dan waktu barisnya ikut bergeser; batas ini menolak versi yang jauh berbeda. */
    public static final long MAX_DURATION_DIFF_MS = 10_000L;
    /** Selisih durasi yang dianggap versi yang sama persis. Kandidat dalam batas ini diutamakan dulu. */
    public static final long NEAR_DIFF_MS = 3_000L;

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

    /** Kandidat terbaik, atau null bila tidak ada yang lolos. */
    public static Candidate pick(List<Candidate> candidates, String title, String artist, long durationMs) {
        if (candidates == null) return null;
        Candidate best = null;
        int bestArtist = TrackIdentity.ARTIST_NONE;
        long bestDiff = Long.MAX_VALUE;
        boolean bestNear = false;
        for (Candidate c : candidates) {
            if (c == null || c.syncedLrc == null || c.syncedLrc.isEmpty()) continue;
            if (!TrackIdentity.same(TrackIdentity.cleanTitle(c.trackName), TrackIdentity.cleanTitle(title))) continue;
            int artistScore = TrackIdentity.artistMatch(c.artistName, artist);
            if (artistScore == TrackIdentity.ARTIST_NONE) continue;
            long diff = 0L;
            boolean near = false;
            if (durationMs > 0 && c.durationMs > 0) {
                diff = Math.abs(c.durationMs - durationMs);
                if (diff > MAX_DURATION_DIFF_MS) continue;
                near = diff <= NEAR_DIFF_MS;
            }
            if (LrcParser.parse(c.syncedLrc, c.durationMs > 0 ? c.durationMs : durationMs).isEmpty()) continue;
            boolean better = best == null
                    || (near && !bestNear)
                    || (near == bestNear && artistScore > bestArtist)
                    || (near == bestNear && artistScore == bestArtist && diff < bestDiff);
            if (better) {
                best = c;
                bestArtist = artistScore;
                bestDiff = diff;
                bestNear = near;
            }
        }
        return best;
    }
}
