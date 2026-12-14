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
 * NetEase dan KuGou ada sebagai penyedia cadangan, berurutan, bukan paralel, agar CPU dan radio tidak dipakai bersamaan.
 */
public final class LyricsFetcher {
    public static final long BUDGET_MS = 2_500L;
    private static final int CONNECT_MS = 1_500;
    private static final int READ_MS = 2_000;
    private static final String AGENT = "IslandLean/1.0";
    /** Penyedia cadangan: anggaran tetap sendiri, tidak berbagi dengan LRCLIB. */
    public static final long NETEASE_BUDGET_MS = 3_000L;
    private static final int MAX_NETEASE_SONGS = 3;
    /** KuGou: anggaran tetap sendiri. Hanya lagu dengan durasi mendekati lagu yang diputar. */
    public static final long KUGOU_BUDGET_MS = 3_000L;
    public static final long BETTER_BUDGET_MS = 3_000L;
    private static final int KUGOU_TOLERANCE_S = 8;
    private static final int MAX_KUGOU_SONGS = 3;
    private static final java.util.regex.Pattern PARENTHETICAL = java.util.regex.Pattern.compile("[(\uFF08].*?[)\uFF09]");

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

    /**
     * Kandidat dari BetterLyrics (host asli, tanpa kunci). Satu permintaan GET dengan judul, artis, durasi,
     * dan album. Balasan berupa TTML, kadang dibungkus JSON. Dikonversi ke LRC per baris (TtmlToLrc).
     * Respons tidak memuat nama lagu, jadi nama yang diminta dipakai untuk seleksi.
     */
    public static List<LyricsPicker.Candidate> betterLyrics(String title, String artist, long durationMs, String album)
            throws IOException {
        long end = System.currentTimeMillis() + BETTER_BUDGET_MS;
        StringBuilder url = new StringBuilder("https://lyrics-api.boidu.dev/getLyrics?s=").append(enc(title))
                .append("&a=").append(enc(artist));
        long seconds = durationMs / 1000L;
        if (seconds > 0) url.append("&d=").append(seconds);
        if (album != null && !album.trim().isEmpty()) url.append("&al=").append(enc(album));

        List<LyricsPicker.Candidate> out = new ArrayList<>();
        String body = get(url.toString(), end);
        if (body == null) return out;
        String ttml = unwrapTtml(body);
        String lrc = TtmlToLrc.convert(ttml);
        if (lrc.isEmpty()) return out;
        out.add(new LyricsPicker.Candidate(title, artist, durationMs, lrc));
        return out;
    }

    /** Balasan bisa TTML mentah atau objek JSON; yang dipakai adalah kunci pertama yang berisi teks. */
    static String unwrapTtml(String body) {
        String t = body.trim();
        if (!t.startsWith("{")) return t;
        try {
            JSONObject o = new JSONObject(t);
            if (o.optBoolean("isError", false)) return "";
            for (String key : new String[] {"ttml", "ttmlContent", "lyrics", "content", "result"}) {
                String v = o.optString(key, "");
                if (!v.isEmpty()) return v;
            }
        } catch (JSONException ignored) {
            // Bukan JSON: dianggap TTML mentah.
        }
        return t;
    }

    /**
     * Kandidat dari KuGou. Dua langkah per lagu: cari hash lewat nama dan durasi, lalu minta berkas LRC
     * dengan hash itu. Berkas dikirim base64. Melempar IOException bila jaringan gagal.
     */
    public static List<LyricsPicker.Candidate> kugou(String title, String artist, long durationMs) throws IOException {
        long end = System.currentTimeMillis() + KUGOU_BUDGET_MS;
        int seconds = (int) (durationMs / 1000L);
        String keyword = stripParenthetical(title) + " - " + stripParenthetical(artist);
        List<LyricsPicker.Candidate> out = new ArrayList<>();

        String body = get("https://mobileservice.kugou.com/api/v3/search/song?version=9108&plat=0&pagesize=8&showtype=0&keyword="
                + enc(keyword.trim()), end);
        if (body == null) return out;
        JSONObject data = parseObject(body).optJSONObject("data");
        JSONArray info = data == null ? null : data.optJSONArray("info");
        if (info == null) return out;

        // Hanya durasi yang dekat; urutan terdekat dulu. Judul yang sama dengan durasi lain sering versi lain.
        List<JSONObject> songs = new ArrayList<>();
        for (int i = 0; i < info.length(); i++) {
            JSONObject song = info.optJSONObject(i);
            if (song == null || song.optString("hash", "").isEmpty()) continue;
            int d = song.optInt("duration", -1);
            if (seconds > 0 && d > 0 && Math.abs(d - seconds) > KUGOU_TOLERANCE_S) continue;
            songs.add(song);
        }
        songs.sort((a, b) -> Integer.compare(
                Math.abs(a.optInt("duration", seconds) - seconds),
                Math.abs(b.optInt("duration", seconds) - seconds)));

        for (int i = 0; i < songs.size() && i < MAX_KUGOU_SONGS; i++) {
            JSONObject song = songs.get(i);
            String lrc = kugouLrc(song.optString("hash", ""), end);
            if (lrc == null || lrc.isEmpty()) continue;
            // Nama dari pencarian: tidak ada nama lain yang diminta dari KuGou, jadi nama yang diminta dipakai.
            out.add(new LyricsPicker.Candidate(title, artist,
                    song.optInt("duration", (int) (durationMs / 1000L)) * 1000L, lrc));
        }
        return out;
    }

    private static String kugouLrc(String hash, long end) throws IOException {
        String body = get("https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&hash=" + enc(hash), end);
        if (body == null) return null;
        JSONArray candidates = parseObject(body).optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) return null;
        JSONObject first = candidates.optJSONObject(0);
        if (first == null) return null;
        String id = first.optString("id", "");
        String key = first.optString("accesskey", "");
        if (id.isEmpty() || key.isEmpty()) return null;

        String file = get("https://lyrics.kugou.com/download?fmt=lrc&charset=utf8&client=pc&ver=1&id="
                + enc(id) + "&accesskey=" + enc(key), end);
        if (file == null) return null;
        String content = parseObject(file).optString("content", "");
        if (content.isEmpty()) return null;
        final String lrc;
        try {
            lrc = new String(java.util.Base64.getDecoder().decode(content), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }
        return cleanKugouLrc(lrc);
    }

    /** Baris kredit (penulis lirik, komposer, dst.) yang sering ada di awal dan akhir berkas KuGou. */
    private static final java.util.regex.Pattern CREDIT_LINE = java.util.regex.Pattern.compile(
            "^\\s*(作词|作曲|编曲|制作|监制|录音|混音|演唱|和声|吉他|贝斯|鼓|键盘|弦乐|"
                    + "lyricist|composer|arranger|producer|mixed by|mastered by|recorded by)\\s*[:：].*$",
            java.util.regex.Pattern.CASE_INSENSITIVE);
    /** Penanda "pure music" KuGou untuk lagu instrumental. Tidak ada lirik yang boleh ditampilkan. */
    private static final String INSTRUMENTAL = "纯音乐";

    /**
     * Membuang baris kredit di awal dan akhir (hanya 30 baris pertama/terakhir, hanya kata kunci kredit),
     * dan mengembalikan null untuk penanda instrumental. Baris lirik di tengah tidak pernah disentuh.
     */
    static String cleanKugouLrc(String lrc) {
        if (lrc == null || lrc.isEmpty()) return null;
        String[] lines = lrc.split("\\r?\\n", -1);
        java.util.List<String> sung = new ArrayList<>();
        boolean instrumental = true;
        for (String line : lines) {
            String text = line.replaceAll("\\[[^\\]]*\\]", "").trim();
            if (!text.isEmpty() && !text.contains(INSTRUMENTAL)) instrumental = false;
            sung.add(line);
        }
        if (instrumental && !lrc.trim().isEmpty() && lrc.contains(INSTRUMENTAL)) return null;

        // Baris kosong di ujung (akibat \n terakhir) tidak boleh menghentikan pemangkasan kredit.
        while (!sung.isEmpty() && sung.get(sung.size() - 1).trim().isEmpty()) sung.remove(sung.size() - 1);
        int head = 0;
        while (head < sung.size() && head < 30 && isCredit(sung.get(head))) head++;
        int tail = sung.size();
        while (tail > head && tail > sung.size() - 30 && isCredit(sung.get(tail - 1))) tail--;
        StringBuilder out = new StringBuilder();
        for (int i = head; i < tail; i++) out.append(sung.get(i)).append('\n');
        return out.toString();
    }

    private static boolean isCredit(String line) {
        String text = line.replaceAll("^\\s*\\[[^\\]]*\\]", "");
        return CREDIT_LINE.matcher(text).matches();
    }

    private static String stripParenthetical(String s) {
        if (s == null) return "";
        String t = PARENTHETICAL.matcher(s).replaceAll("").trim();
        return t.isEmpty() ? s.trim() : t;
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
            // Semua artis, bukan hanya yang pertama: TrackIdentity cukup menemukan satu nama yang sama.
            StringBuilder artistBuilder = new StringBuilder();
            JSONArray artists = song.optJSONArray("artists");
            if (artists != null) {
                for (int a = 0; a < artists.length(); a++) {
                    String name = artists.getJSONObject(a).optString("name", "").trim();
                    if (name.isEmpty()) continue;
                    if (artistBuilder.length() > 0) artistBuilder.append(", ");
                    artistBuilder.append(name);
                }
            }
            String artistName = artistBuilder.toString();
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
