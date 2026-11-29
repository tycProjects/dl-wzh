package com.faris.island.engine.lyrics;

import java.io.File;
import java.io.IOException;

/**
 * Pencarian lirik satu lagu. Urutan: cache, lalu LRCLIB, lalu NetEase bila LRCLIB tidak punya lirik sinkron.
 * Hasil "" berarti pasti tidak ada lirik. IOException berarti belum pasti (jaringan gagal):
 * pemanggil boleh mencoba lagi, dan hasil itu tidak dicache.
 */
public final class LyricsService {
    private static LyricsCache cache;

    private LyricsService() {}

    public static synchronized void init(File dir) {
        cache = new LyricsCache(dir);
    }

    public static synchronized String find(String title, String artist, long durationMs) throws IOException {
        if (cache == null) throw new IOException("cache lirik belum di-init");
        String key = TrackIdentity.key(title) + "|" + TrackIdentity.key(artist);
        long now = System.currentTimeMillis();
        String cached = cache.get(key, now);
        if (cached != null) return cached;

        LyricsPicker.Candidate p = LyricsPicker.pick(LyricsFetcher.lrclib(title, artist, durationMs), title, artist, durationMs);
        if (p == null) {
            p = LyricsPicker.pick(LyricsFetcher.netEase(title, artist), title, artist, durationMs);
        }
        String lrc = p == null ? "" : p.syncedLrc;
        cache.put(key, lrc, now);
        return lrc;
    }
}
