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
    /** Satu stempel waktu di awal baris: [mm:ss], [mm:ss.xx], atau [mm:ss:xx]. */
    private static final Pattern STAMP =
            Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
    /** Tag offset standar LRC: [offset:+500] berarti lirik tampil 500 ms lebih awal. */
    private static final Pattern OFFSET =
            Pattern.compile("^\\[offset:\\s*([+-]?\\d+)\\s*\\]$", Pattern.CASE_INSENSITIVE);

    public static final class Line {
        public final long timeMs;
        public final String text;

        Line(long timeMs, String text) {
            this.timeMs = timeMs;
            this.text = text;
        }
    }

    private LrcParser() {}

    /**
     * Kosong bila lirik tidak layak (terlalu sedikit baris, atau baris terakhir jauh melewati durasi).
     *
     * Satu baris boleh punya beberapa stempel waktu, misalnya [00:12.00][00:45.00]Reff. Setiap stempel
     * menghasilkan satu baris dengan teks yang sama. Stempel dihitung hanya bila berurutan di awal baris;
     * tag offset diterapkan ke semua baris.
     */
    public static List<Line> parse(String lrc, long durationMs) {
        List<Line> out = new ArrayList<>();
        if (lrc == null || lrc.isEmpty()) return out;
        long offsetMs = 0L;
        for (String raw : lrc.split("\\r?\\n")) {
            String line = raw.trim();
            Matcher off = OFFSET.matcher(line);
            if (off.matches()) {
                try {
                    offsetMs = Long.parseLong(off.group(1).replace("+", ""));
                } catch (NumberFormatException ignored) {
                    offsetMs = 0L;
                }
                continue;
            }
            List<Long> times = new ArrayList<>();
            Matcher m = STAMP.matcher(line);
            int end = 0;
            while (m.find(end) && m.start() == end) {
                long min = Long.parseLong(m.group(1));
                long sec = Long.parseLong(m.group(2));
                long ms = 0L;
                String frac = m.group(3);
                if (frac != null) {
                    ms = Long.parseLong((frac + "00").substring(0, 3));
                }
                times.add(min * 60_000L + sec * 1_000L + ms);
                end = m.end();
            }
            if (times.isEmpty()) continue;
            String text = line.substring(end).trim();
            if (text.isEmpty()) continue;
            for (long t : times) {
                out.add(new Line(Math.max(0L, t - offsetMs), text));
            }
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
