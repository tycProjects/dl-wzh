package com.faris.island.engine.lyrics;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Kunci identitas nama lagu/artis: huruf besar-kecil, aksen, spasi, dan tanda baca diabaikan.
 * Tag "feat." (di dalam kurung atau di belakang) dibuang di kedua sisi.
 * Pencocokan harus SAMA PERSIS, bukan "mengandung": "Dia" tidak cocok dengan "Diana".
 */
public final class TrackIdentity {
    private static final Pattern FEAT =
            Pattern.compile("(?i)\\s*[(\\[]\\s*(feat|ft)\\.?\\s[^)\\]]*[)\\]]|\\s+(feat|ft)\\.?\\s.*$");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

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

    /** True hanya bila kedua nama tidak kosong dan kuncinya sama persis. */
    public static boolean same(String a, String b) {
        String x = key(a);
        return !x.isEmpty() && x.equals(key(b));
    }
}
