package com.unplug.x.kervii.analytics;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Util;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All numbers here come from recorded rows. Anything derived is labelled "estimated" in the UI. */
public final class Analytics {

    public static final class AppUse { public String pkg; public long ms; public int opens; }

    public static final class Summary {
        public int days, daysWithData, opens, focusN, focusDone, detoxN, detoxDone, blocks, delayLeaves;
        public long totalMs, avgMs, focusMs, detoxMs, restrictedMs, savedMs;
        public long[] series;
        public String[] labels;
        public List<AppUse> top = new ArrayList<>();
    }

    static String placeholders(int n) {
        StringBuilder b = new StringBuilder("(");
        for (int i = 0; i < n; i++) b.append(i == 0 ? "?" : ",?");
        return b.append(")").toString();
    }

    static String[] args(String first, Set<String> set) {
        String[] a = new String[set.size() + 1];
        a[0] = first;
        int i = 1;
        for (String s : set) a[i++] = s;
        return a;
    }

    public static Summary summary(Context c, int days) {
        Summary s = new Summary();
        s.days = days;
        long fromMs = Util.dayStart(days - 1);
        String fromDay = Util.day(fromMs);
        SQLiteDatabase d = Db.get().getReadableDatabase();

        Map<String, Long> byDay = new HashMap<>();
        Cursor q = d.rawQuery("SELECT day,SUM(fg_ms),SUM(opens) FROM usage_daily WHERE day>=? GROUP BY day", new String[]{fromDay});
        while (q.moveToNext()) {
            byDay.put(q.getString(0), q.getLong(1));
            s.totalMs += q.getLong(1);
            s.opens += q.getInt(2);
            s.daysWithData++;
        }
        q.close();

        s.series = new long[days];
        s.labels = new String[days];
        String[] dow = {"S", "M", "T", "W", "T", "F", "S"};
        Calendar cal = Calendar.getInstance();
        for (int i = 0; i < days; i++) {
            long t = Util.dayStart(days - 1 - i);
            Long v = byDay.get(Util.day(t));
            s.series[i] = v == null ? 0 : v;
            cal.setTimeInMillis(t);
            if (days <= 7) s.labels[i] = dow[cal.get(Calendar.DAY_OF_WEEK) - 1];
            else s.labels[i] = cal.get(Calendar.DAY_OF_MONTH) % 5 == 0 ? String.valueOf(cal.get(Calendar.DAY_OF_MONTH)) : "";
        }
        s.avgMs = s.daysWithData == 0 ? 0 : s.totalMs / s.daysWithData;

        q = d.rawQuery("SELECT pkg,SUM(fg_ms),SUM(opens) FROM usage_daily WHERE day>=? GROUP BY pkg ORDER BY 2 DESC LIMIT 8", new String[]{fromDay});
        while (q.moveToNext()) {
            AppUse a = new AppUse();
            a.pkg = q.getString(0); a.ms = q.getLong(1); a.opens = q.getInt(2);
            s.top.add(a);
        }
        q.close();

        long[] f = sessionStats(d, "focus", fromMs);
        s.focusN = (int) f[0]; s.focusDone = (int) f[1]; s.focusMs = f[2];
        long[] x = sessionStats(d, "detox", fromMs);
        s.detoxN = (int) x[0]; s.detoxDone = (int) x[1]; s.detoxMs = x[2];

        Set<String> restricted = Db.get().restricted();
        if (!restricted.isEmpty()) {
            q = d.rawQuery("SELECT SUM(fg_ms) FROM usage_daily WHERE day>=? AND pkg IN " + placeholders(restricted.size()), args(fromDay, restricted));
            if (q.moveToFirst()) s.restrictedMs = q.getLong(0);
            q.close();
        }

        q = d.rawQuery("SELECT type,COUNT(*) FROM events WHERE ts>=? AND type IN ('BLOCK','DELAY_LEAVE') GROUP BY type", new String[]{String.valueOf(fromMs)});
        while (q.moveToNext()) {
            if ("BLOCK".equals(q.getString(0))) s.blocks = q.getInt(1); else s.delayLeaves = q.getInt(1);
        }
        q.close();
        s.savedMs = estimatedSaved(d, fromMs);
        return s;
    }

    public static long[] sessionStats(SQLiteDatabase d, String kind, long fromMs) {
        long[] r = new long[3];
        Cursor q = d.rawQuery("SELECT COUNT(*),SUM(completed),SUM(CASE WHEN completed=1 THEN actual_ms ELSE 0 END) FROM sessions WHERE kind=? AND start>=?",
                new String[]{kind, String.valueOf(fromMs)});
        if (q.moveToFirst()) { r[0] = q.getLong(0); r[1] = q.getLong(1); r[2] = q.getLong(2); }
        q.close();
        return r;
    }

    /**
     * ESTIMATE: every blocked or abandoned opening is assumed to have lasted as long as that app's
     * measured average session (capped at 20 min). It is not a measurement.
     */
    static long estimatedSaved(SQLiteDatabase d, long fromMs) {
        long total = 0;
        Cursor q = d.rawQuery("SELECT pkg,COUNT(*) FROM events WHERE ts>=? AND type IN ('BLOCK','DELAY_LEAVE') AND pkg IS NOT NULL GROUP BY pkg",
                new String[]{String.valueOf(fromMs)});
        Map<String, Integer> counts = new HashMap<>();
        while (q.moveToNext()) counts.put(q.getString(0), q.getInt(1));
        q.close();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Cursor u = d.rawQuery("SELECT SUM(fg_ms),SUM(opens) FROM usage_daily WHERE pkg=?", new String[]{e.getKey()});
            if (u.moveToFirst() && u.getLong(1) > 0) {
                long avg = Math.min(20 * 60000L, u.getLong(0) / u.getLong(1));
                total += avg * e.getValue();
            }
            u.close();
        }
        return total;
    }

    /** Foreground ms per hour of day for the given apps over the last N days (measured). */
    public static long[] hourly(Set<String> pkgs, int days) {
        long[] h = new long[24];
        if (pkgs.isEmpty()) return h;
        String from = Util.day(Util.dayStart(days - 1));
        Cursor q = Db.get().getReadableDatabase().rawQuery(
                "SELECT hour,SUM(fg_ms) FROM usage_hour WHERE day>=? AND pkg IN " + placeholders(pkgs.size()) + " GROUP BY hour", args(from, pkgs));
        while (q.moveToNext()) h[q.getInt(0)] = q.getLong(1);
        q.close();
        return h;
    }

    /** Daily foreground ms of a set of apps for a day range [fromDay, toDay) (toDay null = open). */
    public static Map<String, Long> dailyFor(Set<String> pkgs, String fromDay, String toDay) {
        Map<String, Long> m = new HashMap<>();
        if (pkgs.isEmpty()) return m;
        String sql = "SELECT day,SUM(fg_ms) FROM usage_daily WHERE day>=? " + (toDay != null ? "AND day<? " : "") + "AND pkg IN " + placeholders(pkgs.size()) + " GROUP BY day";
        List<String> a = new ArrayList<>();
        a.add(fromDay);
        if (toDay != null) a.add(toDay);
        a.addAll(pkgs);
        Cursor q = Db.get().getReadableDatabase().rawQuery(sql, a.toArray(new String[0]));
        while (q.moveToNext()) m.put(q.getString(0), q.getLong(1));
        q.close();
        return m;
    }

    /** Number of distinct days in range with any recorded usage. */
    public static int daysWithData(String fromDay, String toDay) {
        Cursor q = Db.get().getReadableDatabase().rawQuery("SELECT COUNT(DISTINCT day) FROM usage_daily WHERE day>=? AND day<?", new String[]{fromDay, toDay});
        int n = q.moveToFirst() ? q.getInt(0) : 0;
        q.close();
        return n;
    }

    /** Days (of the last 7) on which at least one focus or detox session was completed. */
    public static int activeDays(long fromMs) {
        Cursor q = Db.get().getReadableDatabase().rawQuery(
                "SELECT start FROM sessions WHERE completed=1 AND kind IN ('focus','detox') AND start>=?", new String[]{String.valueOf(fromMs)});
        java.util.HashSet<String> days = new java.util.HashSet<>();
        while (q.moveToNext()) days.add(Util.day(q.getLong(0)));
        q.close();
        return days.size();
    }

    /** Average length (minutes, rounded to 5) of completed focus sessions, or 0 if none. */
    public static int avgFocusMinutes() {
        Cursor q = Db.get().getReadableDatabase().rawQuery("SELECT AVG(actual_ms) FROM sessions WHERE kind='focus' AND completed=1", null);
        long v = q.moveToFirst() ? q.getLong(0) : 0;
        q.close();
        return v == 0 ? 0 : (int) (Math.round(v / 60000.0 / 5.0) * 5);
    }
}
