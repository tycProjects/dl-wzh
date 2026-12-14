package com.faris.island.engine.lyrics;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Cache lirik di disk, dibatasi MAX_ENTRIES file. Yang paling lama tidak dipakai dibuang.
 * Hasil "tidak ada lirik" disimpan kosong dan berlaku MISS_TTL_MS, supaya tidak dicari terus.
 */
public final class LyricsCache {
    public static final int MAX_ENTRIES = 400;
    public static final long MISS_TTL_MS = 10 * 60_000L;

    private final File dir;

    public LyricsCache(File dir) {
        this.dir = dir;
        dir.mkdirs();
    }

    /** Teks LRC tersimpan, null bila tidak ada, atau "" bila sudah pernah dicari dan tidak ada lirik (masih berlaku). */
    public String get(String key, long nowMs) {
        File f = fileFor(key);
        if (!f.isFile()) return null;
        String text = read(f);
        if (text.isEmpty() && nowMs - f.lastModified() > MISS_TTL_MS) {
            f.delete();
            return null;
        }
        // Hanya hasil nyata yang disegarkan. Miss tidak disegarkan, supaya masa berlakunya habis.
        if (!text.isEmpty()) f.setLastModified(nowMs);
        return text;
    }

    public void put(String key, String lrcOrEmpty, long nowMs) {
        File f = fileFor(key);
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(lrcOrEmpty.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            return;
        }
        f.setLastModified(nowMs);
        prune();
    }

    private void prune() {
        File[] files = dir.listFiles();
        if (files == null || files.length <= MAX_ENTRIES) return;
        Arrays.sort(files, new Comparator<File>() {
            @Override public int compare(File a, File b) { return Long.compare(a.lastModified(), b.lastModified()); }
        });
        for (int i = 0; i < files.length - MAX_ENTRIES; i++) files[i].delete();
    }

    private File fileFor(String key) {
        return new File(dir, hash(key) + ".lrc");
    }

    static String hash(String key) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.substring(0, 32);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String read(File f) {
        try (InputStream in = new java.io.FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int n = 0;
            while (n < b.length) {
                int r = in.read(b, n, b.length - n);
                if (r < 0) break;
                n += r;
            }
            return new String(b, 0, n, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}
