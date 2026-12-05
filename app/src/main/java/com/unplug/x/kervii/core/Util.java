package com.unplug.x.kervii.core;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Util {
    private static Set<String> home;
    private static Set<String> dialers;
    private static final Map<String, String> labels = new HashMap<>();

    public static String day(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(ms));
    }

    public static long startOfDay(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static long dayStart(int daysAgo) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(startOfDay(System.currentTimeMillis()));
        c.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return c.getTimeInMillis();
    }

    /** MM:SS or H:MM:SS countdown text. */
    public static String clock(long ms) {
        long s = (ms + 999) / 1000;
        long h = s / 3600, m = (s % 3600) / 60, x = s % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, x);
        return String.format(Locale.US, "%02d:%02d", m, x);
    }

    /** Short human duration: 45s, 12m, 1h 05m. */
    public static String dur(long ms) {
        if (ms < 60000) return (ms / 1000) + "s";
        long m = Math.round(ms / 60000.0);
        if (m < 60) return m + "m";
        return (m / 60) + "h " + String.format(Locale.US, "%02d", m % 60) + "m";
    }

    public static String hhmm(int minOfDay) {
        return String.format(Locale.US, "%02d:%02d", minOfDay / 60, minOfDay % 60);
    }

    public static synchronized String label(Context c, String pkg) {
        String l = labels.get(pkg);
        if (l != null) return l;
        try {
            PackageManager pm = c.getPackageManager();
            l = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            l = pkg;
        }
        labels.put(pkg, l);
        return l;
    }

    public static synchronized Set<String> homePkgs(Context c) {
        if (home == null) {
            home = new HashSet<>();
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(i, 0)) home.add(r.activityInfo.packageName);
        }
        return home;
    }

    private static synchronized Set<String> dialerPkgs(Context c) {
        if (dialers == null) {
            dialers = new HashSet<>();
            Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:123"));
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(i, 0)) dialers.add(r.activityInfo.packageName);
        }
        return dialers;
    }

    /** Never counted in statistics. */
    public static boolean isExcluded(Context c, String pkg) {
        return pkg == null || pkg.equals(c.getPackageName()) || pkg.equals("android")
                || pkg.equals("com.android.systemui") || homePkgs(c).contains(pkg);
    }

    /** Never blocked, so the phone can always be used to call, change settings or leave the lock screen. */
    public static boolean isEssential(Context c, String pkg) {
        if (isExcluded(c, pkg)) return true;
        return pkg.equals("com.android.settings") || pkg.equals("com.android.permissioncontroller")
                || pkg.equals("com.google.android.permissioncontroller") || pkg.equals("com.android.incallui")
                || pkg.equals("com.android.emergency") || dialerPkgs(c).contains(pkg);
    }

    public static String csv(Set<String> s) {
        StringBuilder b = new StringBuilder();
        for (String x : s) {
            if (b.length() > 0) b.append(',');
            b.append(x);
        }
        return b.toString();
    }

    public static Set<String> parse(String s) {
        Set<String> r = new HashSet<>();
        if (s == null) return r;
        for (String x : s.split(",")) if (!x.trim().isEmpty()) r.add(x.trim());
        return r;
    }
}
