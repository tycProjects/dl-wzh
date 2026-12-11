package com.myautodraw;

import android.graphics.Bitmap;

/**
 * Du lieu ve dung chung giua MainActivity (tao) va AutoDrawService (doc).
 * Moi lop mau = mang diem dong goi (y << 16) | x, sap xep theo hang.
 */
public final class DrawData {
    private DrawData() {}

    public static volatile int[] keys = new int[0];
    public static volatile int[][] layers = new int[0][];
    public static volatile Bitmap preview;
    public static volatile int w, h;

    public static synchronized void set(int[] k, int[][] l, Bitmap p, int width, int height) {
        keys = k;
        layers = l;
        preview = p;
        w = width;
        h = height;
    }

    public static boolean isEmpty() {
        return keys == null || keys.length == 0;
    }
}
