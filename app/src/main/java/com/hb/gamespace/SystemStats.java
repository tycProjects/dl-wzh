package com.hb.gamespace;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;

import java.util.Locale;

/** Read-only helpers for battery, RAM and storage. Nothing here needs a special permission. */
public final class SystemStats {

    private SystemStats() {
    }

    public static Intent battery(Context c) {
        return c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    public static int batteryPercent(Intent i) {
        if (i == null) return -1;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) return -1;
        return Math.round(level * 100f / scale);
    }

    /** Battery temperature in °C, or -1 if unavailable. */
    public static float batteryTempC(Intent i) {
        if (i == null) return -1f;
        int t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        if (t == Integer.MIN_VALUE) return -1f;
        return t / 10f;
    }

    public static int batteryMv(Intent i) {
        return i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
    }

    public static boolean isCharging(Intent i) {
        if (i == null) return false;
        int s = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        return s == BatteryManager.BATTERY_STATUS_CHARGING || s == BatteryManager.BATTERY_STATUS_FULL;
    }

    public static String healthText(Intent i) {
        if (i == null) return "Unknown";
        switch (i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return "Good";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return "Overheating";
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return "Dead";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return "Over voltage";
            case BatteryManager.BATTERY_HEALTH_COLD:
                return "Cold";
            default:
                return "Unknown";
        }
    }

    public static String batteryLine(Intent i) {
        int pct = batteryPercent(i);
        String s = "Battery: " + (pct < 0 ? "n/a" : pct + "%") + (isCharging(i) ? " (charging)" : "");
        float t = batteryTempC(i);
        if (t >= 0) s += " · " + String.format(Locale.US, "%.1f", t) + "°C";
        return s;
    }

    /** {total, available} in bytes. */
    public static long[] ram(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return new long[]{mi.totalMem, mi.availMem};
    }

    public static int ramUsedPercent(long[] r) {
        if (r[0] <= 0) return 0;
        return (int) (100L * (r[0] - r[1]) / r[0]);
    }

    public static String ramLine(long[] r) {
        return "RAM: " + fmt(r[0] - r[1]) + " used of " + fmt(r[0]) + " (" + ramUsedPercent(r) + "%)";
    }

    /** {total, free} in bytes for internal storage. */
    public static long[] storage() {
        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        return new long[]{sf.getTotalBytes(), sf.getAvailableBytes()};
    }

    public static String fmt(long bytes) {
        double gb = bytes / (1024.0 * 1024.0 * 1024.0);
        if (gb >= 1.0) return String.format(Locale.US, "%.2f GB", gb);
        return String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0));
    }

    public static String fmtDuration(long ms) {
        long min = ms / 60000L;
        long h = min / 60L;
        long m = min % 60L;
        if (h > 0) return h + "h " + (m < 10 ? "0" : "") + m + "m";
        return m + "m";
    }
}
