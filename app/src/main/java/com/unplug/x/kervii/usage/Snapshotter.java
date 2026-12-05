package com.unplug.x.kervii.usage;

import android.content.Context;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.permissions.Perms;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/**
 * Persists measured usage into our own database. Android only keeps a few days of raw events,
 * so longer history (30 days, trends) exists only from the moment UNPLUG X first ran.
 */
public final class Snapshotter {

    public static synchronized void snapshot(Context c, int daysBack) {
        if (!Perms.usageAccess(c)) return;
        long now = System.currentTimeMillis();
        for (int d = 0; d < daysBack; d++) {
            long from = Util.dayStart(d);
            long to = d == 0 ? now : Util.dayStart(d - 1);
            String day = Util.day(from);
            String doneKey = "snap_done_" + day;
            if (d > 0 && Prefs.sp().getBoolean(doneKey, false)) continue;
            UsageRepo.Result r = UsageRepo.query(c, from, to);
            if (r.segs.isEmpty()) continue; // never wipe stored history with an empty (expired) event window
            Map<String, long[]> apps = new HashMap<>();
            Map<String, Long> hours = new HashMap<>();
            for (UsageRepo.Seg s : r.segs) {
                long[] a = apps.get(s.pkg);
                if (a == null) { a = new long[]{0, 0}; apps.put(s.pkg, a); }
                a[0] += s.e - s.s;
                splitByHour(s, hours);
            }
            for (Map.Entry<String, Integer> o : r.opens.entrySet()) {
                long[] a = apps.get(o.getKey());
                if (a != null) a[1] = o.getValue();
            }
            Db.get().replaceDay(day, apps, hours);
            if (d > 0) Prefs.sp().edit().putBoolean(doneKey, true).apply();
        }
    }

    private static void splitByHour(UsageRepo.Seg s, Map<String, Long> hours) {
        Calendar cal = Calendar.getInstance();
        long t = s.s;
        while (t < s.e) {
            cal.setTimeInMillis(t);
            int h = cal.get(Calendar.HOUR_OF_DAY);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            cal.add(Calendar.HOUR_OF_DAY, 1);
            long end = Math.min(s.e, cal.getTimeInMillis());
            String key = h + "|" + s.pkg;
            Long v = hours.get(key);
            hours.put(key, (v == null ? 0 : v) + (end - t));
            t = end;
        }
    }
}
