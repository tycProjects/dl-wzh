package com.unplug.x.kervii.core;

import android.os.SystemClock;
import android.provider.Settings;

/**
 * Persistent countdown. Uses the monotonic clock while the same boot is running (immune to
 * wall-clock changes) and falls back to wall-clock time after a reboot.
 */
public final class TimeLock {
    private static int boot() {
        try {
            return Settings.Global.getInt(App.ctx().getContentResolver(), "boot_count", -1);
        } catch (Exception e) {
            return -1;
        }
    }

    public static void start(String key, long durMs) {
        long e = SystemClock.elapsedRealtime();
        long w = System.currentTimeMillis();
        Prefs.sp().edit()
                .putLong(key + "_endE", e + durMs)
                .putLong(key + "_endW", w + durMs)
                .putInt(key + "_boot", boot())
                .putLong(key + "_dur", durMs)
                .putLong(key + "_startW", w)
                .apply();
    }

    public static boolean isSet(String key) { return Prefs.sp().getLong(key + "_endW", 0) > 0; }

    public static long remaining(String key) {
        if (!isSet(key)) return 0;
        int b = Prefs.sp().getInt(key + "_boot", -1);
        long r;
        if (b != -1 && b == boot()) r = Prefs.sp().getLong(key + "_endE", 0) - SystemClock.elapsedRealtime();
        else r = Prefs.sp().getLong(key + "_endW", 0) - System.currentTimeMillis();
        return Math.max(0, r);
    }

    public static boolean active(String key) { return isSet(key) && remaining(key) > 0; }
    public static boolean expired(String key) { return isSet(key) && remaining(key) <= 0; }
    public static long duration(String key) { return Prefs.sp().getLong(key + "_dur", 0); }
    public static long startWall(String key) { return Prefs.sp().getLong(key + "_startW", 0); }

    public static void clear(String key) {
        Prefs.sp().edit().remove(key + "_endE").remove(key + "_endW").remove(key + "_boot")
                .remove(key + "_dur").remove(key + "_startW").apply();
    }
}
