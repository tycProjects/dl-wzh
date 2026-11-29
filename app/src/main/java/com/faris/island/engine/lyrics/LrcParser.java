package com.faris.island.engine.lyrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mengurai teks LRC berstempel waktu menjadi baris terurut. Baris tanpa teks dilewati. */
public final class LrcParser {
    /** Di bawah jumlah ini dianggap tidak layak tampil. */
    public static final int MIN_LINES = 2;
    /** Lirik boleh melewati durasi lagu hanya sedikit (toleransi tag penutup). */
    private static final long END_TOLERANCE_MS = 30_000L;
    private static final Pattern LINE =
            Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\](.*)");

    public static final class Line {
        public final long timeMs;
        public final String text;

        Line(long timeMs, String text) {
            this.timeMs = timeMs;
            this.text = text;
        }
    }

    private LrcParser() {}

    /** Kosong bila lirik tidak layak (terlalu sedikit baris, atau baris terakhir jauh melewati durasi). */
    public static List<Line> parse(String lrc, long durationMs) {
        List<Line> out = new ArrayList<>();
        if (lrc == null || lrc.isEmpty()) return out;
        for (String raw : lrc.split("\\r?\\n")) {
            Matcher m = LINE.matcher(raw.trim());
            if (!m.matches()) continue;
            String text = m.group(4).trim();
            if (text.isEmpty()) continue;
            long min = Long.parseLong(m.group(1));
            long sec = Long.parseLong(m.group(2));
            long ms = 0L;
            String frac = m.group(3);
            if (frac != null) {
                String f = (frac + "00").substring(0, 3);
                ms = Long.parseLong(f);
            }
            out.add(new Line(min * 60_000L + sec * 1_000L + ms, text));
        }
        if (out.size() < MIN_LINES) return new ArrayList<>();
        Collections.sort(out, new Comparator<Line>() {
            @Override public int compare(Line a, Line b) { return Long.compare(a.timeMs, b.timeMs); }
        });
        if (durationMs > 0 && out.get(out.size() - 1).timeMs > durationMs + END_TOLERANCE_MS) {
            return new ArrayList<>();
        }
        return out;
    }
}
