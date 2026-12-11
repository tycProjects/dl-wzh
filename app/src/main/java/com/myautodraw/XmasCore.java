package com.myautodraw;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Loi xu ly anh / nen / net ve.
 *
 * Co 2 ban CUNG thuat toan, cho ket qua giong het nhau:
 *   - C++  (libxmasdraw.so, xem src/main/cpp/xmasdraw.cpp)  -> nhanh, dung khi nap duoc
 *   - Java (cac ham *Java ben duoi)                          -> tu dong dung khi khong co .so
 *
 * File nay KHONG import gi cua Android de co the test thang tren may tinh.
 *
 * Toa do diem dong goi: (y << 16) | x.
 */
public final class XmasCore {
    private XmasCore() {}

    private static boolean nativeOk;

    static {
        try {
            System.loadLibrary("xmasdraw");
            nativeOk = true;
        } catch (Throwable t) {
            nativeOk = false;
        }
    }

    /** true neu dang chay ban C++. */
    public static boolean isNative() {
        return nativeOk;
    }

    /** Chi dung de test: ep dung ban Java. */
    static void forceJava(boolean java) {
        nativeOk = !java && nativeOk;
    }

    // ------------------------------------------------------------ native

    private static native int nRemoveBg(int[] px, int w, int h, int mode, int tol, int key, int shrink, int minIsland);

    private static native int[] nBuildLayers(int[] px, int w, int h, int maxColors, int alphaCut);

    private static native int[] nBuildStrokes(int[] pts, int count, int gapLink, int maxPts);

    // ------------------------------------------------------------ public API

    public static final int BG_OFF = 0;
    public static final int BG_AUTO = 1;
    public static final int BG_PICK = 2;

    /**
     * Xoa nen tren mang pixel ARGB (khong premultiplied), sua truc tiep.
     * @param mode BG_AUTO: lan tu vien vao theo mau nen tu dong; BG_PICK: xoa moi pixel gan mau `key`
     * @param tol 0..100 do dung sai mau
     * @param shrink 0..4 so lan an vien (bo vien bi viền nen)
     * @param minIsland dam pixel con lai nho hon so nay bi xoa (bo bui)
     * @return so pixel da xoa
     */
    public static int removeBackground(int[] px, int w, int h, int mode, int tol, int key, int shrink, int minIsland) {
        if (mode == BG_OFF || px == null || w <= 0 || h <= 0 || px.length < w * h) return 0;
        tol = Math.max(0, Math.min(100, tol));
        shrink = Math.max(0, Math.min(8, shrink));
        minIsland = Math.max(0, minIsland);
        if (nativeOk) {
            try {
                return nRemoveBg(px, w, h, mode, tol, key, shrink, minIsland);
            } catch (Throwable t) {
                nativeOk = false;
            }
        }
        return removeBackgroundJava(px, w, h, mode, tol, key, shrink, minIsland);
    }

    /**
     * Luong tu hoa mau + tach lop.
     * @return [n, key0,count0, key1,count1, ..., diem lop0..., diem lop1...]; lop sap xep nhieu diem nhat truoc
     */
    public static int[] buildLayers(int[] px, int w, int h, int maxColors, int alphaCut) {
        maxColors = Math.max(0, maxColors);
        alphaCut = Math.max(1, Math.min(255, alphaCut));
        if (nativeOk) {
            try {
                int[] r = nBuildLayers(px, w, h, maxColors, alphaCut);
                if (r != null) return r;
            } catch (Throwable t) {
                nativeOk = false;
            }
        }
        return buildLayersJava(px, w, h, maxColors, alphaCut);
    }

    /**
     * Gop cac diem (da sap xep theo hang) thanh net ve lien.
     * @return [nStrokes, (nPts, cells, p0..p(nPts-1))...]
     */
    public static int[] buildStrokes(int[] pts, int count, int gapLink, int maxPts) {
        gapLink = Math.max(1, Math.min(6, gapLink));
        maxPts = Math.max(2, maxPts);
        if (nativeOk) {
            try {
                int[] r = nBuildStrokes(pts, count, gapLink, maxPts);
                if (r != null) return r;
            } catch (Throwable t) {
                nativeOk = false;
            }
        }
        return buildStrokesJava(pts, count, gapLink, maxPts);
    }

    // ================================================================ JAVA IMPLEMENTATION

    private static int dist2(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255);
        int dg = ((a >> 8) & 255) - ((b >> 8) & 255);
        int db = (a & 255) - (b & 255);
        return dr * dr + dg * dg + db * db;
    }

    static int removeBackgroundJava(int[] px, int w, int h, int mode, int tol, int key, int shrink, int minIsland) {
        final int n = w * h;
        int t = tol * 441 / 100;
        final int thr2 = t * t;
        int bg;
        if (mode == BG_AUTO) {
            int[] cnt = new int[4096];
            long[] sr = new long[4096], sg = new long[4096], sb = new long[4096];
            int any = 0;
            // quet vien: hang tren, hang duoi, roi cot trai/phai
            for (int x = 0; x < w; x++) {
                any += tally(px[x], cnt, sr, sg, sb);
                if (h > 1) any += tally(px[(h - 1) * w + x], cnt, sr, sg, sb);
            }
            for (int y = 1; y < h - 1; y++) {
                any += tally(px[y * w], cnt, sr, sg, sb);
                if (w > 1) any += tally(px[y * w + w - 1], cnt, sr, sg, sb);
            }
            if (any == 0) return 0;
            int best = 0;
            for (int i = 1; i < 4096; i++) if (cnt[i] > cnt[best]) best = i;
            int cc = cnt[best];
            bg = 0xFF000000 | ((int) ((sr[best] + cc / 2) / cc) << 16) | ((int) ((sg[best] + cc / 2) / cc) << 8)
                    | (int) ((sb[best] + cc / 2) / cc);
        } else {
            bg = key | 0xFF000000;
        }

        boolean[] mark = new boolean[n];
        if (mode == BG_AUTO) {
            int[] q = new int[n];
            int qh = 0, qt = 0;
            for (int x = 0; x < w; x++) {
                int a = x, b = (h - 1) * w + x;
                if (!mark[a] && isBg(px[a], bg, thr2)) { mark[a] = true; q[qt++] = a; }
                if (!mark[b] && isBg(px[b], bg, thr2)) { mark[b] = true; q[qt++] = b; }
            }
            for (int y = 0; y < h; y++) {
                int a = y * w, b = y * w + w - 1;
                if (!mark[a] && isBg(px[a], bg, thr2)) { mark[a] = true; q[qt++] = a; }
                if (!mark[b] && isBg(px[b], bg, thr2)) { mark[b] = true; q[qt++] = b; }
            }
            while (qh < qt) {
                int i = q[qh++];
                int x = i % w, y = i / w;
                if (x > 0 && !mark[i - 1] && isBg(px[i - 1], bg, thr2)) { mark[i - 1] = true; q[qt++] = i - 1; }
                if (x < w - 1 && !mark[i + 1] && isBg(px[i + 1], bg, thr2)) { mark[i + 1] = true; q[qt++] = i + 1; }
                if (y > 0 && !mark[i - w] && isBg(px[i - w], bg, thr2)) { mark[i - w] = true; q[qt++] = i - w; }
                if (y < h - 1 && !mark[i + w] && isBg(px[i + w], bg, thr2)) { mark[i + w] = true; q[qt++] = i + w; }
            }
        } else {
            for (int i = 0; i < n; i++) if (isBg(px[i], bg, thr2)) mark[i] = true;
        }

        for (int s = 0; s < shrink; s++) {
            boolean[] nm = mark.clone();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (mark[i]) continue;
                    if ((x > 0 && mark[i - 1]) || (x < w - 1 && mark[i + 1])
                            || (y > 0 && mark[i - w]) || (y < h - 1 && mark[i + w])) {
                        nm[i] = true;
                    }
                }
            }
            mark = nm;
        }

        if (minIsland > 1) {
            int[] q = new int[n];
            boolean[] seen = new boolean[n];
            for (int s0 = 0; s0 < n; s0++) {
                if (mark[s0] || seen[s0]) continue;
                int qh = 0, qt = 0;
                q[qt++] = s0;
                seen[s0] = true;
                while (qh < qt) {
                    int i = q[qh++];
                    int x = i % w, y = i / w;
                    if (x > 0 && !mark[i - 1] && !seen[i - 1]) { seen[i - 1] = true; q[qt++] = i - 1; }
                    if (x < w - 1 && !mark[i + 1] && !seen[i + 1]) { seen[i + 1] = true; q[qt++] = i + 1; }
                    if (y > 0 && !mark[i - w] && !seen[i - w]) { seen[i - w] = true; q[qt++] = i - w; }
                    if (y < h - 1 && !mark[i + w] && !seen[i + w]) { seen[i + w] = true; q[qt++] = i + w; }
                }
                if (qt < minIsland) {
                    for (int k = 0; k < qt; k++) mark[q[k]] = true;
                }
            }
        }

        int removed = 0;
        for (int i = 0; i < n; i++) {
            if (mark[i]) {
                px[i] = 0;
                removed++;
            }
        }
        return removed;
    }

    private static int tally(int c, int[] cnt, long[] sr, long[] sg, long[] sb) {
        if ((c >>> 24) < 128) return 0;
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
        cnt[bin]++;
        sr[bin] += r;
        sg[bin] += g;
        sb[bin] += b;
        return 1;
    }

    private static boolean isBg(int c, int bg, int thr2) {
        return (c >>> 24) < 128 || dist2(c, bg) <= thr2;
    }

    static int[] buildLayersJava(int[] px, int w, int h, int maxColors, int alphaCut) {
        final int n = w * h;
        int[] cnt = new int[4096];
        long[] sr = new long[4096], sg = new long[4096], sb = new long[4096];
        for (int i = 0; i < n; i++) {
            int c = px[i];
            if ((c >>> 24) < alphaCut) continue;
            int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
            cnt[bin]++;
            sr[bin] += r;
            sg[bin] += g;
            sb[bin] += b;
        }
        // palette = cac bin, nhieu nhat truoc (hoa: bin nho truoc)
        ArrayList<Integer> bins = new ArrayList<Integer>();
        for (int i = 0; i < 4096; i++) if (cnt[i] > 0) bins.add(i);
        final int[] cntF = cnt;
        java.util.Collections.sort(bins, new java.util.Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                if (cntF[a] != cntF[b]) return cntF[b] > cntF[a] ? 1 : -1;
                return a < b ? -1 : (a > b ? 1 : 0);
            }
        });
        int k = bins.size();
        if (maxColors > 0 && k > maxColors) k = maxColors;
        if (k == 0) return new int[]{0};
        int[] palRgb = new int[k];
        int[] binToPal = new int[4096];
        Arrays.fill(binToPal, -1);
        for (int i = 0; i < k; i++) {
            int b = bins.get(i);
            int c = cnt[b];
            palRgb[i] = ((int) ((sr[b] + c / 2) / c) << 16) | ((int) ((sg[b] + c / 2) / c) << 8) | (int) ((sb[b] + c / 2) / c);
            binToPal[b] = i;
        }
        short[] asg = new short[n];
        int[] pc = new int[k];
        for (int i = 0; i < n; i++) {
            int c = px[i];
            if ((c >>> 24) < alphaCut) {
                asg[i] = -1;
                continue;
            }
            int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
            int p = binToPal[bin];
            if (p < 0) {
                int best = 0, bd = Integer.MAX_VALUE;
                for (int j = 0; j < k; j++) {
                    int d = dist2(c, palRgb[j]);
                    if (d < bd) {
                        bd = d;
                        best = j;
                    }
                }
                p = best;
            }
            asg[i] = (short) p;
            pc[p]++;
        }
        Integer[] order = new Integer[k];
        for (int i = 0; i < k; i++) order[i] = i;
        final int[] pcF = pc;
        Arrays.sort(order, new java.util.Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                if (pcF[a] != pcF[b]) return pcF[b] > pcF[a] ? 1 : -1;
                return a < b ? -1 : (a > b ? 1 : 0);
            }
        });
        int used = 0;
        for (int i = 0; i < k; i++) if (pc[i] > 0) used++;
        int head = 1 + used * 2;
        int total = 0;
        for (int i = 0; i < k; i++) total += pc[i];
        int[] out = new int[head + total];
        out[0] = used;
        int[] off = new int[k];
        int pos = head, hi = 1;
        for (int oi = 0; oi < k; oi++) {
            int p = order[oi];
            if (pc[p] == 0) continue;
            out[hi++] = 0xFF000000 | palRgb[p];
            out[hi++] = pc[p];
            off[p] = pos;
            pos += pc[p];
        }
        for (int y = 0, i = 0; y < h; y++) {
            for (int x = 0; x < w; x++, i++) {
                int p = asg[i];
                if (p >= 0) out[off[p]++] = (y << 16) | x;
            }
        }
        return out;
    }

    static int[] buildStrokesJava(int[] pts, int count, int gapLink, int maxPts) {
        if (count <= 0) return new int[]{0};
        // 1) run ngang: x lien tiep tren cung hang
        int[] runY = new int[count], runX0 = new int[count], runX1 = new int[count];
        int nr = 0;
        for (int i = 0; i < count; ) {
            int y = pts[i] >> 16, x0 = pts[i] & 0xFFFF;
            int x1 = x0;
            int j = i + 1;
            while (j < count && (pts[j] >> 16) == y && (pts[j] & 0xFFFF) == x1 + 1) {
                x1++;
                j++;
            }
            runY[nr] = y;
            runX0[nr] = x0;
            runX1[nr] = x1;
            nr++;
            i = j;
        }
        // 2) noi cac run thanh chuoi net
        int[] cEx = new int[nr], cEy = new int[nr], cN = new int[nr], cCells = new int[nr];
        int[][] cPts = new int[nr][];
        int[] active = new int[nr];
        int na = 0, nc = 0;
        for (int r = 0; r < nr; r++) {
            int y = runY[r], x0 = runX0[r], x1 = runX1[r];
            // bo chuoi da qua xa
            int w2 = 0;
            for (int a = 0; a < na; a++) {
                if (cEy[active[a]] >= y - gapLink) active[w2++] = active[a];
            }
            na = w2;
            int best = -1, bestD = Integer.MAX_VALUE;
            boolean fromStart = true;
            for (int a = 0; a < na; a++) {
                int c = active[a];
                if (cN[c] + 2 > maxPts) continue;
                int dy = Math.abs(cEy[c] - y);
                int dx0 = Math.abs(cEx[c] - x0), dx1 = Math.abs(cEx[c] - x1);
                int dxm = Math.min(dx0, dx1);
                if (Math.max(dxm, dy) > gapLink) continue;
                int d = dxm + dy;
                if (d < bestD) {
                    bestD = d;
                    best = c;
                    fromStart = dx0 <= dx1;
                }
            }
            int c;
            if (best < 0) {
                c = nc++;
                cPts[c] = new int[16];
                cN[c] = 0;
                cCells[c] = 0;
                active[na++] = c;
            } else {
                c = best;
            }
            int len = x1 - x0 + 1;
            int a0 = fromStart ? x0 : x1, a1 = fromStart ? x1 : x0;
            if (cN[c] + 2 > cPts[c].length) cPts[c] = Arrays.copyOf(cPts[c], cPts[c].length * 2);
            cPts[c][cN[c]++] = (y << 16) | a0;
            if (len > 1) cPts[c][cN[c]++] = (y << 16) | a1;
            cCells[c] += len;
            cEx[c] = len > 1 ? a1 : a0;
            cEy[c] = y;
        }
        int total = 1;
        for (int c = 0; c < nc; c++) total += 2 + cN[c];
        int[] out = new int[total];
        out[0] = nc;
        int p = 1;
        for (int c = 0; c < nc; c++) {
            out[p++] = cN[c];
            out[p++] = cCells[c];
            System.arraycopy(cPts[c], 0, out, p, cN[c]);
            p += cN[c];
        }
        return out;
    }
}
