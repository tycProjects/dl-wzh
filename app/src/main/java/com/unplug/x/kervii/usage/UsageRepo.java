package com.unplug.x.kervii.usage;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;

import com.unplug.x.kervii.core.Util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads real foreground sessions from UsageStatsManager events. No estimation, no fake data. */
public final class UsageRepo {
    // Numeric values are stable across API levels (ACTIVITY_RESUMED == MOVE_TO_FOREGROUND, etc.)
    private static final int RESUMED = 1, PAUSED = 2, SCREEN_OFF = 16, SHUTDOWN = 26;

    public static final class Seg {
        public final String pkg;
        public final long s, e;
        Seg(String p, long s, long e) { pkg = p; this.s = s; this.e = e; }
    }

    public static final class Result {
        public final List<Seg> segs = new ArrayList<>();
        public final Map<String, Integer> opens = new HashMap<>();
    }

    private static void close(Context c, Result r, String pkg, long s, long e) {
        if (pkg == null || e <= s || Util.isExcluded(c, pkg)) return;
        r.segs.add(new Seg(pkg, s, e));
    }

    /** Foreground segments and app-open counts between from and to. */
    public static Result query(Context c, long from, long to) {
        Result r = new Result();
        UsageStatsManager u = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents ev = u.queryEvents(from, to);
        if (ev == null) return r;
        UsageEvents.Event e = new UsageEvents.Event();
        String cur = null, lastPkg = null;
        long cs = 0, lastEnd = 0;
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            int t = e.getEventType();
            long ts = e.getTimeStamp();
            String p = e.getPackageName();
            if (t == RESUMED) {
                if (cur != null && cur.equals(p)) continue;
                if (cur != null) { close(c, r, cur, cs, ts); lastPkg = cur; lastEnd = ts; }
                boolean continuation = p.equals(lastPkg) && ts - lastEnd < 1500; // activity change inside same app
                cur = p; cs = ts;
                if (!continuation && !Util.isExcluded(c, p)) {
                    Integer n = r.opens.get(p);
                    r.opens.put(p, n == null ? 1 : n + 1);
                }
            } else if (t == PAUSED) {
                if (cur != null && cur.equals(p)) { close(c, r, cur, cs, ts); lastPkg = cur; lastEnd = ts; cur = null; }
            } else if (t == SCREEN_OFF || t == SHUTDOWN) {
                if (cur != null) { close(c, r, cur, cs, ts); lastPkg = cur; lastEnd = ts; cur = null; }
            }
        }
        if (cur != null) close(c, r, cur, cs, to);
        return r;
    }

    /** Package of the most recent RESUMED event in the window, or null if none. Used by the 1 s monitor loop. */
    public static String latestResumed(Context c, long from, long to) {
        UsageStatsManager u = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents ev = u.queryEvents(from, to);
        if (ev == null) return null;
        UsageEvents.Event e = new UsageEvents.Event();
        String last = null;
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            if (e.getEventType() == RESUMED) last = e.getPackageName();
        }
        return last;
    }
}
