package com.faris.island.engine.lyrics;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Pencarian lirik satu lagu. Urutan berurutan (bukan paralel, supaya satu lagu tidak membakar CPU dan radio
 * sekaligus): cache, lalu LRCLIB, lalu BetterLyrics, lalu KuGou, lalu NetEase. Penyedia berikutnya hanya dicoba bila yang
 * sebelumnya tidak punya lirik sinkron yang lolos seleksi.
 *
 * Pencarian memakai nama artis lengkap, lalu tiap nama artis secara terpisah. Kecocokan cukup satu nama
 * yang sama (lihat LyricsPicker).
 *
 * Judul dan artis dibersihkan dulu (feat., label "Official Video", sufiks " - Topic") karena katalog
 * menyimpan nama rekaman, bukan nama unggahan. Bila nama artis gabungan tidak dikenal penyedia, pencarian
 * diulang dengan artis utama saja.
 *
 * Hasil "" berarti pasti tidak ada lirik (dicache). IOException berarti belum pasti: pemanggil boleh mencoba
 * lagi, dan hasil itu tidak dicache.
 */
public final class LyricsService {
    /** Berapa nama artis dari satu lagu yang dicoba sebagai pencarian terpisah. */
    private static final int MAX_ARTIST_VARIANTS = 3;
    private static volatile LyricsCache cache;

    private LyricsService() {}

    public static void init(File dir) {
        cache = new LyricsCache(dir);
    }

    /**
     * Kunci lock hanya untuk akses cache. Jaringan TIDAK berjalan di dalam lock: dulu seluruh pencarian
     * dikunci, sehingga lagu yang baru diputar harus menunggu pencarian lagu sebelumnya (bisa belasan detik)
     * selesai. Hasil lagu lama yang sudah tidak aktif dibuang oleh pemanggil.
     */
    private static final Object CACHE_LOCK = new Object();

    public static String find(String title, String artist, long durationMs) throws IOException {
        LyricsCache store;
        synchronized (CACHE_LOCK) {
            store = cache;
        }
        if (store == null) throw new IOException("cache lirik belum di-init");
        String cleanTitle = TrackIdentity.cleanTitle(title);
        String cleanArtist = TrackIdentity.cleanArtist(artist);
        // Durasi ikut dalam kunci: versi lain dari lagu yang sama (radio edit, live) punya waktu baris berbeda.
        long durationSec = Math.round(durationMs / 1000.0);
        String key = TrackIdentity.key(cleanTitle) + "|" + TrackIdentity.key(cleanArtist) + "|" + durationSec;
        long now = System.currentTimeMillis();
        String cached;
        synchronized (CACHE_LOCK) {
            cached = store.get(key, now);
        }
        if (cached != null) return cached;

        // Urutan: nama lengkap dulu, lalu artis utama. Kecocokan dinilai terhadap artis yang diminta.
        // Setiap nama artis dicoba sebagai pencarian sendiri: lagu bisa tercatat di katalog dengan artis
        // kedua sebagai nama utamanya. Batas jumlah menjaga jumlah permintaan jaringan tetap kecil.
        Set<String> variants = new LinkedHashSet<>();
        variants.add(cleanArtist);
        int names = 0;
        for (String name : TrackIdentity.artistNames(cleanArtist)) {
            if (names++ >= MAX_ARTIST_VARIANTS) break;
            variants.add(name);
        }

        LyricsPicker.Candidate p = null;
        // Penyedia yang gagal jaringan tidak menghentikan penyedia berikutnya. Kegagalan itu hanya membuat
        // hasil "belum pasti" (bukan "tidak ada lirik"), sehingga tidak di-cache sebagai miss.
        boolean uncertain = false;
        for (String v : variants) {
            try {
                p = LyricsPicker.pick(LyricsFetcher.lrclib(cleanTitle, v, durationMs), cleanTitle, cleanArtist, durationMs);
            } catch (IOException e) {
                uncertain = true;
            }
            if (p != null) break;

            try {
                p = LyricsPicker.pick(LyricsFetcher.betterLyrics(cleanTitle, v, durationMs, null), cleanTitle, cleanArtist, durationMs);
            } catch (IOException e) {
                uncertain = true;
            }
            if (p != null) break;

            try {
                p = LyricsPicker.pick(LyricsFetcher.kugou(cleanTitle, v, durationMs), cleanTitle, cleanArtist, durationMs);
            } catch (IOException e) {
                uncertain = true;
            }
            if (p != null) break;

            try {
                p = LyricsPicker.pick(LyricsFetcher.netEase(cleanTitle, v), cleanTitle, cleanArtist, durationMs);
            } catch (IOException e) {
                uncertain = true;
            }
            if (p != null) break;
        }
        if (p == null && uncertain) throw new IOException("penyedia cadangan gagal; belum pasti tidak ada lirik");
        String lrc = p == null ? "" : p.syncedLrc;
        synchronized (CACHE_LOCK) {
            store.put(key, lrc, now);
        }
        return lrc;
    }
}
