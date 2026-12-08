package com.faris.island.engine.lyrics;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Kunci identitas nama lagu dan artis.
 *
 * - Huruf besar-kecil, aksen, spasi, dan tanda baca diabaikan.
 * - Tag "feat." / "ft." dibuang dari judul.
 * - Judul harus sama persis setelah normalisasi ("Dia" tidak cocok dengan "Diana").
 * - Artis boleh berupa daftar: "A, B & C", "A feat. B", "A x B", "A and B". Setiap nama dibandingkan
 *   sebagai satu identitas, jadi cukup satu artis yang sama untuk dianggap cocok (dengan skor lebih rendah).
 */
public final class TrackIdentity {
    private static final Pattern FEAT =
            Pattern.compile("(?i)\\s*[(\\[]\\s*(feat|ft)\\.?\\s[^)\\]]*[)\\]]|\\s+(feat|ft)\\.?\\s.*$");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    /** Pemisah antar nama artis. Spasi wajib untuk "x" dan "and" agar nama seperti "Xavier" aman. */
    private static final Pattern ARTIST_SPLIT = Pattern.compile(
            "(?i)\\s*[,;/&+]\\s*|\\s+x\\s+|\\s+feat\\.?\\s+|\\s+ft\\.?\\s+|\\s+with\\s+|\\s+and\\s+|\\s+&\\s+");

    /** Skor kecocokan artis: penuh (semua nama sama), sebagian (ada yang sama), atau tidak cocok. */
    public static final int ARTIST_FULL = 2;
    public static final int ARTIST_PARTIAL = 1;
    public static final int ARTIST_NONE = 0;

    private TrackIdentity() {}

    public static String key(String raw) {
        if (raw == null) return "";
        String t = FEAT.matcher(raw).replaceAll("");
        t = Normalizer.normalize(t.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        t = MARKS.matcher(t).replaceAll("");
        StringBuilder sb = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isLetterOrDigit(c)) sb.append(c);
        }
        return sb.toString();
    }

    private static final Pattern CREDIT_BRACKET = Pattern.compile(
            "(?i)\\s*[(\\[]\\s*(feat|ft|featuring|with)\\b[^)\\]]*[)\\]]");
    private static final Pattern CREDIT_TAIL = Pattern.compile("(?i)\\s+(feat|ft|featuring)\\.?\\s+.*$");
    /** Label unggahan, bukan nama rekaman: "(Official Video)", "[Lyrics]", "(HD)". Remix/Live/Acoustic TIDAK termasuk. */
    private static final Pattern UPLOAD_LABEL = Pattern.compile(
            "(?i)\\s*[(\\[]\\s*(official\\s*)?(music\\s*)?"
                    + "(video|audio|visuali[sz]er|lyrics?\\s*video|lyrics?|m/?v|hd|hq|4k|full\\s*song|official)\\s*[)\\]]");
    private static final Pattern TRAILING_SEP = Pattern.compile("[,\\-\u2013\u2014]+$");

    /**
     * Judul sebagaimana katalog lirik menyimpannya: kredit (feat.) dan label unggahan dibuang.
     * Versi (Remix, Live, Acoustic, Remastered) tetap ada karena itu rekaman yang berbeda.
     */
    public static String cleanTitle(String raw) {
        if (raw == null) return "";
        String t = CREDIT_BRACKET.matcher(raw).replaceAll(" ");
        t = CREDIT_TAIL.matcher(t).replaceAll(" ");
        t = UPLOAD_LABEL.matcher(t).replaceAll(" ");
        t = t.replaceAll("\\s+", " ").trim();
        t = TRAILING_SEP.matcher(t).replaceAll("").trim();
        return t.isEmpty() ? raw.trim() : t;
    }

    /** Artis dari YouTube: sufiks " - Topic" (kanal otomatis) dibuang. */
    public static String cleanArtist(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.endsWith(" - Topic")) t = t.substring(0, t.length() - " - Topic".length()).trim();
        return t.isEmpty() ? raw.trim() : t;
    }

    /** True hanya bila kedua judul tidak kosong dan kuncinya sama persis. */
    public static boolean same(String a, String b) {
        String x = key(a);
        return !x.isEmpty() && x.equals(key(b));
    }

    /** Daftar nama artis (sudah dipisah), dalam bentuk asli. Kosong bila input kosong. */
    public static List<String> artistNames(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        for (String part : ARTIST_SPLIT.split(raw.trim())) {
            String p = part.trim();
            if (!p.isEmpty()) out.add(p);
        }
        return out;
    }

    /** Kunci setiap nama artis, tanpa duplikat dan tanpa kosong. */
    public static Set<String> artistKeys(String raw) {
        Set<String> keys = new LinkedHashSet<>();
        for (String name : artistNames(raw)) {
            String k = key(name);
            if (!k.isEmpty()) keys.add(k);
        }
        return keys;
    }

    /** Nama artis utama (pertama), untuk pencarian ulang bila nama gabungan tidak dikenal penyedia. */
    public static String primaryArtist(String raw) {
        List<String> names = artistNames(raw);
        return names.isEmpty() ? "" : names.get(0);
    }

    /**
     * Membandingkan artis kandidat dengan artis yang diminta.
     * ARTIST_FULL bila himpunan nama sama, ARTIST_PARTIAL bila setidaknya satu nama sama.
     * Artis yang kosong dianggap cocok penuh (tidak ada yang bisa dibandingkan).
     */
    public static int artistMatch(String candidateArtist, String requestedArtist) {
        Set<String> want = artistKeys(requestedArtist);
        if (want.isEmpty()) return ARTIST_FULL;
        Set<String> have = artistKeys(candidateArtist);
        if (have.isEmpty()) return ARTIST_NONE;
        if (have.equals(want)) return ARTIST_FULL;
        for (String k : want) {
            if (have.contains(k)) return ARTIST_PARTIAL;
        }
        return ARTIST_NONE;
    }

}
