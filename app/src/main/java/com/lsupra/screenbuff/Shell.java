package com.lsupra.screenbuff;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.Display;
import java.io.*;
import rikka.shizuku.Shizuku;

final class Shell {
    static final Handler H = new Handler(Looper.getMainLooper());
    static volatile boolean pending;
    private static Context app;
    static final Runnable REVERT = () -> new Thread(() -> resetRes(app)).start();

    static boolean ready() {
        try { return Shizuku.pingBinder() && Shizuku.checkSelfPermission() == 0; }
        catch (Exception e) { return false; }
    }

    static String run(String cmd) {
        if (!ready()) return "Chưa kết nối Shizuku";
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess",
                    String[].class, String[].class, String.class);
            m.setAccessible(true);
            java.lang.Process p = (java.lang.Process) m.invoke(null, new String[]{"sh", "-c", cmd + " 2>&1"}, null, null);
            String out = new BufferedReader(new InputStreamReader(p.getInputStream())).readLine();
            return p.waitFor() == 0 ? "OK" : "Lỗi: " + out;
        } catch (Exception e) { return "Lỗi: " + e.getMessage(); }
    }

    static String out(String cmd) {
        if (!ready()) return "";
        try {
            java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess",
                    String[].class, String[].class, String.class);
            m.setAccessible(true);
            java.lang.Process p = (java.lang.Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            StringBuilder s = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                for (String l; (l = r.readLine()) != null; ) s.append(l).append('\n');
            }
            p.waitFor();
            return s.toString();
        } catch (Exception e) { return ""; }
    }

    static String hz(int n) {
        String[] keys = {"system peak_refresh_rate", "system min_refresh_rate",
                "system user_refresh_rate", "secure miui_refresh_rate"};
        StringBuilder c = new StringBuilder();
        for (String k : keys)
            c.append(n > 0 ? "settings put " + k + " " + n : "settings delete " + k).append(';');
        return run(c.toString());
    }

    static String setRes(Context ctx, int w, int h, int d) {
        Display.Mode m = ctx.getSystemService(DisplayManager.class).getDisplay(0).getMode();
        int pw = Math.min(m.getPhysicalWidth(), m.getPhysicalHeight());
        int ph = Math.max(m.getPhysicalWidth(), m.getPhysicalHeight());
        boolean size = w != 0 || h != 0;
        if (d != 0 && (d < 120 || d > 800)) return "DPI chỉ từ 120 đến 800";
        if (!size && d == 0) return "Nhập độ phân giải hoặc DPI";
        if (size && (w < pw / 2 || w > pw * 5 / 4 || h < ph / 2 || h > ph * 5 / 4))
            return "Chỉ cho phép 50%–125% độ phân giải gốc " + pw + "x" + ph;
        app = ctx.getApplicationContext();
        int dpi = d != 0 ? d : DisplayMetrics.DENSITY_DEVICE_STABLE * w / pw;
        if (!ready()) return "Chưa kết nối Shizuku";
        mark(true);
        H.removeCallbacks(REVERT);
        H.postDelayed(REVERT, 15000);
        return run((size ? "wm size " + w + "x" + h + " && " : "") + "wm density " + dpi);
    }

    static void keep(Context c) { app = c.getApplicationContext(); H.removeCallbacks(REVERT); mark(false); }

    static String resetRes(Context c) {
        app = c.getApplicationContext();
        H.removeCallbacks(REVERT);
        String r = run("wm size reset && wm density reset");
        if (r.equals("OK")) mark(false);
        return r;
    }

    private static void mark(boolean b) {
        pending = b;
        app.getSharedPreferences("s", 0).edit().putBoolean("pending", b).commit();
    }
}
