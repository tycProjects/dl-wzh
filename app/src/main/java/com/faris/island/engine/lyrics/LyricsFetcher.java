package com.faris.island.engine.lyrics;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Mengambil kandidat lirik dari LRCLIB. Satu pencarian punya anggaran waktu tetap (BUDGET_MS):
 * semua permintaannya berbagi anggaran itu. Pencarian berhenti begitu ada hasil sinkron.
 * NetEase ada sebagai penyedia cadangan; KuGou belum.
 */
public final class LyricsFetcher {
    public static final long BUDGET_MS = 2_500L;
    private static final int CONNECT_MS = 1_500;
    private static final int READ_MS = 2_000;
    private static final String AGENT = "IslandLean/1.0";
    /** Penyedia cadangan: anggaran tetap sendiri, tidak berbagi dengan LRCLIB. */
    public static final long NETEASE_BUDGET_MS = 3_000L;
    private static final int MAX_NETEASE_SONGS = 3;

    private LyricsFetcher() {}

    /** Kandidat dari LRCLIB. Melempar IOException bila jaringan gagal (bukan bila lagu tidak ada lirik). */
    public static List<LyricsPicker.Candidate> lrclib(String title, String artist, long durationMs) throws IOException {
        long end = System.currentTimeMillis() + BUDGET_MS;
        List<LyricsPicker.Candidate> out = new ArrayList<>();

        String exact = "https://lrclib.net/api/get?track_name=" + enc(title)
                + "&artist_name=" + enc(artist)
                + (durationMs > 0 ? "&duration=" + (durationMs / 1000L) : "");
        String body = get(exact, end);
        if (body != null) {
            LyricsPicker.Candidate c = one(parseObject(body));
            if (c.syncedLrc != null && !c.syncedLrc.isEmpty()) {
                out.add(c);
                return out;
            }
        }

        String search = "https://lrclib.net/api/search?track_name=" + enc(title) + "&artist_name=" + enc(artist);
        body = get(search, end);
        if (body != null) {
            try {
                JSONArray arr = new JSONArray(body);
                for (int i = 0; i < arr.length(); i++) out.add(one(arr.getJSONObject(i)));
            } catch (JSONException e) {
                throw new IOException("JSON tidak valid", e);
            }
        }
        return out;
    }

    private static JSONObject parseObject(String body) throws IOException {
        try {
            return new JSONObject(body);
        } catch (JSONException e) {
            throw new IOException("JSON tidak valid", e);
        }
    }

    private static LyricsPicker.Candidate one(JSONObject o) {
        String synced = o.isNull("syncedLyrics") ? null : o.optString("syncedLyrics", null);
        return new LyricsPicker.Candidate(
                o.optString("trackName", ""),
                o.optString("artistName", ""),
                (long) (o.optDouble("duration", 0d) * 1000d),
                synced);
    }

    /**
     * Kandidat dari NetEase (penyedia cadangan, hanya dipanggil bila LRCLIB tidak punya lirik sinkron).
     * Melempar IOException bila jaringan atau format gagal, supaya pemanggil tidak menyimpan "tidak ada lirik".
     */
    public static List<LyricsPicker.Candidate> netEase(String title, String artist) throws IOException {
        long end = System.currentTimeMillis() + NETEASE_BUDGET_MS;
        String query = (title + " " + (artist == null ? "" : artist)).trim();
        String body = get("https://music.163.com/api/search/get?s=" + enc(query) + "&type=1&limit=" + MAX_NETEASE_SONGS,
                end, "https://music.163.com/");
        List<LyricsPicker.Candidate> out = new ArrayList<>();
        if (body == null) return out;
        JSONObject result = parseObject(body).optJSONObject("result");
        if (result == null) return out;
        JSONArray songs = result.optJSONArray("songs");
        if (songs == null) return out;
        try {
        for (int i = 0; i < songs.length() && i < MAX_NETEASE_SONGS; i++) {
            JSONObject song = songs.getJSONObject(i);
            long id = song.optLong("id", 0L);
            if (id == 0L) continue;
            String lyricBody = get("https://music.163.com/api/song/lyric?id=" + id + "&lv=1&kv=1&tv=-1",
                    end, "https://music.163.com/");
            if (lyricBody == null) continue;
            JSONObject lrc = parseObject(lyricBody).optJSONObject("lrc");
            String synced = lrc == null ? null : lrc.optString("lyric", null);
            String artistName = "";
            JSONArray artists = song.optJSONArray("artists");
            if (artists != null && artists.length() > 0) artistName = artists.getJSONObject(0).optString("name", "");
            out.add(new LyricsPicker.Candidate(song.optString("name", ""), artistName,
                    song.optLong("duration", 0L), synced));
        }
        } catch (JSONException e) {
            throw new IOException("JSON NetEase tidak valid", e);
        }
        return out;
    }

    /** Null bila 404 (tidak ada). Melempar bila gagal selain itu atau anggaran habis. */
    private static String get(String url, long endMs) throws IOException {
        return get(url, endMs, null);
    }

    private static String get(String url, long endMs, String referer) throws IOException {
        long left = endMs - System.currentTimeMillis();
        if (left <= 0L) throw new IOException("anggaran waktu habis");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout((int) Math.min(CONNECT_MS, left));
            c.setReadTimeout((int) Math.min(READ_MS, left));
            c.setRequestProperty("User-Agent", AGENT);
            if (referer != null) c.setRequestProperty("Referer", referer);
            int code = c.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return new String(bo.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            c.disconnect();
        }
    }

    private static String enc(String s) throws IOException {
        return URLEncoder.encode(s == null ? "" : s, "UTF-8");
    }
}
