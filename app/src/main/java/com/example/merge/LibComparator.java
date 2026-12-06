package com.example.merge;

import android.content.ContentResolver;
import android.net.Uri;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Locale;

/** Streaming, read-only comparison for two ELF library files. */
public final class LibComparator {
    private LibComparator() {}
    public static String compare(ContentResolver resolver, Uri original, Uri modded, String originalName, String moddedName) {
        try (InputStream a = resolver.openInputStream(original); InputStream b = resolver.openInputStream(modded)) {
            if (a == null || b == null) throw new Exception("Unable to open one of the selected files.");
            MessageDigest shaA = MessageDigest.getInstance("SHA-256");
            MessageDigest shaB = MessageDigest.getInstance("SHA-256");
            byte[] ba = new byte[65536], bb = new byte[65536];
            long totalA = 0, totalB = 0, differingBytes = 0, firstDiff = -1;
            boolean aEnd = false, bEnd = false;
            while (!aEnd || !bEnd) {
                int na = readBlock(a, ba), nb = readBlock(b, bb);
                if (na < 0) { aEnd = true; na = 0; }
                if (nb < 0) { bEnd = true; nb = 0; }
                if (na > 0) { shaA.update(ba, 0, na); totalA += na; }
                if (nb > 0) { shaB.update(bb, 0, nb); totalB += nb; }
                int common = Math.min(na, nb);
                for (int i = 0; i < common; i++) if (ba[i] != bb[i]) {
                    differingBytes++;
                    if (firstDiff < 0) firstDiff = Math.min(totalA - na, totalB - nb) + i;
                }
                if (na != nb) differingBytes += Math.abs(na - nb);
            }
            String hashA = hex(shaA.digest()), hashB = hex(shaB.digest());
            boolean same = totalA == totalB && hashA.equals(hashB);
            StringBuilder out = new StringBuilder();
            out.append("JM2K LIB COMPARISON REPORT\n==========================\n");
            out.append("CLEAN / BASELINE: ").append(originalName).append("\n");
            out.append("MODDED / COMPARISON: ").append(moddedName).append("\n\n");
            out.append(String.format(Locale.US, "Original size: %,d bytes\nModded size: %,d bytes\n", totalA, totalB));
            out.append("Original SHA-256: ").append(hashA).append("\n");
            out.append("Modded SHA-256:   ").append(hashB).append("\n\n");
            out.append("Byte-identical: ").append(same ? "YES" : "NO").append("\n");
            out.append("Different byte positions / length delta count: ").append(differingBytes).append("\n");
            out.append("First differing offset: ").append(firstDiff < 0 ? "None" : "0x" + Long.toHexString(firstDiff)).append("\n\n");
            out.append("INTERPRETATION\n");
            if (same) out.append("The two files are byte-identical. No modded changes were detected.");
            else out.append("The files differ. This report identifies byte-level differences only; it does not identify which changes implement a feature or prove the mod works in-game.");
            out.append("\n\nREAD-ONLY: Neither input file was modified. No patch or injection was performed.");
            return out.toString();
        } catch (Exception e) {
            return "Comparison failed: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }
    private static int readBlock(InputStream in, byte[] buffer) throws Exception {
        int total = 0, n;
        while (total < buffer.length && (n = in.read(buffer, total, buffer.length - total)) != -1) total += n;
        return total == 0 ? -1 : total;
    }
    private static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) s.append(String.format(Locale.US, "%02x", b & 255));
        return s.toString();
    }
}
