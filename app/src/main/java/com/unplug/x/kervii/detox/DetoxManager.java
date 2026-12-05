package com.unplug.x.kervii.detox;

import android.content.Context;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.TimeLock;
import com.unplug.x.kervii.notifications.Notif;
import com.unplug.x.kervii.services.MonitorService;

/** Detox sessions. Once started they cannot be cancelled; they only end by countdown. */
public final class DetoxManager {
    public static boolean active() { return TimeLock.active("detox"); }
    public static long remaining() { return TimeLock.remaining("detox"); }
    public static long planned() { return Prefs.sp().getLong("detox_planned", 0); }
    public static String source() { return Prefs.sp().getString("detox_source", ""); }

    /** Starts a session. If one is already running it is only ever extended, never shortened. */
    public static void start(Context c, long durMs, String source) {
        long now = System.currentTimeMillis();
        if (active()) {
            if (durMs <= remaining()) return;
            long begun = Prefs.sp().getLong("detox_start", now);
            TimeLock.start("detox", durMs);
            Prefs.sp().edit().putLong("detox_planned", (now - begun) + durMs).apply();
        } else {
            TimeLock.start("detox", durMs);
            Prefs.sp().edit().putLong("detox_start", now).putLong("detox_planned", durMs)
                    .putString("detox_source", source).apply();
            Db.get().event("DETOX_START", null);
        }
        if (Prefs.monitoring()) MonitorService.start(c);
    }

    /** Records and clears the session once its countdown has run out. Safe to call from anywhere. */
    public static void checkExpiry(Context c) {
        if (!TimeLock.expired("detox")) return;
        long start = Prefs.sp().getLong("detox_start", TimeLock.startWall("detox"));
        long planned = planned();
        Db.get().addSession("detox", start, planned, planned, true, source());
        TimeLock.clear("detox");
        Notif.alert(c, 2002, "Detox complete", "Nice. Restricted apps are available again.");
    }
}
