package com.unplug.x.kervii.scheduler;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.profiles.Profiles;
import com.unplug.x.kervii.receivers.ScheduleReceiver;

import java.util.Calendar;
import java.util.List;

/** Recurring detox windows driven by AlarmManager, recovered after reboot by BootReceiver. */
public final class Scheduler {
    public static final String A_START = "com.unplug.x.kervii.SCHED_START";
    public static final String A_END = "com.unplug.x.kervii.SCHED_END";
    public static final String A_UP = "com.unplug.x.kervii.SCHED_UPCOMING";
    private static final long LEAD = 5 * 60000L;

    static long dayAt(long base, int dayOffset, int minOfDay) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(base);
        c.add(Calendar.DAY_OF_YEAR, dayOffset);
        c.set(Calendar.HOUR_OF_DAY, minOfDay / 60);
        c.set(Calendar.MINUTE, minOfDay % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Monday = bit 0 ... Sunday = bit 6. */
    static boolean runsOn(Db.Schedule s, long dayMs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dayMs);
        int bit = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        return (s.days & (1 << bit)) != 0;
    }

    public static long lengthMs(Db.Schedule s) {
        int l = s.endMin - s.startMin;
        if (l <= 0) l += 1440;
        return l * 60000L;
    }

    /** End time of the window that is active right now, or 0. Handles windows that cross midnight. */
    public static long activeEnd(Db.Schedule s, long now) {
        for (int off = 0; off >= -1; off--) {
            long st = dayAt(now, off, s.startMin);
            if (!runsOn(s, st)) continue;
            long en = st + lengthMs(s);
            if (now >= st && now < en) return en;
        }
        return 0;
    }

    public static long nextStart(Db.Schedule s, long from) {
        for (int off = 0; off <= 7; off++) {
            long st = dayAt(from, off, s.startMin);
            if (runsOn(s, st) && st > from) return st;
        }
        return 0;
    }

    private static PendingIntent pi(Context c, String action, long id, int k) {
        Intent i = new Intent(c, ScheduleReceiver.class).setAction(action).putExtra("id", id);
        return PendingIntent.getBroadcast(c, (int) (id * 10 + k), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static void set(Context c, AlarmManager am, long at, PendingIntent p) {
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        }
    }

    /** Re-arms every alarm from the database. Idempotent. */
    public static void rescheduleAll(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long now = System.currentTimeMillis();
        List<Db.Schedule> all = Db.get().schedules();
        for (Db.Schedule s : all) {
            am.cancel(pi(c, A_START, s.id, 1));
            am.cancel(pi(c, A_END, s.id, 2));
            am.cancel(pi(c, A_UP, s.id, 3));
            if (!s.enabled) continue;
            long next = nextStart(s, now);
            if (next > 0) {
                set(c, am, next, pi(c, A_START, s.id, 1));
                if (next - LEAD > now) set(c, am, next - LEAD, pi(c, A_UP, s.id, 3));
            }
            long active = activeEnd(s, now);
            long end = active > 0 ? active : (next > 0 ? next + lengthMs(s) : 0);
            if (end > 0) set(c, am, end, pi(c, A_END, s.id, 2));
        }
    }

    /** Starts detox if we are inside any enabled window (used at boot, app start and alarm time). */
    public static void reconcile(Context c) {
        long now = System.currentTimeMillis();
        for (Db.Schedule s : Db.get().schedules()) {
            if (!s.enabled) continue;
            long end = activeEnd(s, now);
            if (end > now) {
                if (s.profile > 0 && !DetoxManager.active()) Profiles.applyById(c, s.profile);
                DetoxManager.start(c, end - now, "Schedule: " + s.name);
            }
        }
    }

    /** Human text for the next upcoming scheduled start. */
    public static String nextText() {
        long now = System.currentTimeMillis();
        long best = 0;
        String name = "";
        for (Db.Schedule s : Db.get().schedules()) {
            if (!s.enabled) continue;
            long n = nextStart(s, now);
            if (n > 0 && (best == 0 || n < best)) { best = n; name = s.name; }
        }
        if (best == 0) return "No active schedules";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(best);
        return "Next: " + name + " at " + String.format(java.util.Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
                + " (" + new java.text.SimpleDateFormat("EEE", java.util.Locale.US).format(c.getTime()) + ")";
    }
}
