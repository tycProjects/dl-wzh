package com.unplug.x.kervii.blocking;

import android.content.Context;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.TimeLock;
import com.unplug.x.kervii.core.Util;
import com.unplug.x.kervii.detox.DetoxManager;
import com.unplug.x.kervii.focus.FocusManager;
import com.unplug.x.kervii.notifications.Notif;

/** Decides whether an app must be blocked right now, and owns the 10-minute-rule lock. */
public final class Restrictions {
    public static final int NONE = 0, LIMIT = 1, LOCK = 2, DETOX = 3, FOCUS = 4;

    public static boolean lockActive() { return TimeLock.active("lock"); }
    public static long lockRemaining() { return TimeLock.remaining("lock"); }

    /** User picked a detox length after the shared allowance ran out. */
    public static void startLock(Context c, int minutes) {
        TimeLock.start("lock", minutes * 60000L);
        Prefs.setPending(false);
        Db.get().event("LOCK_START", null);
    }

    public static void onLimitReached(Context c) {
        if (Prefs.pending() || lockActive()) return;
        Prefs.setPending(true);
        Db.get().event("LIMIT", null);
    }

    /** Called every second by the monitor. Finishes the lock when its countdown is over. */
    public static void tickLock(Context c) {
        if (!TimeLock.expired("lock")) return;
        long start = TimeLock.startWall("lock");
        long dur = TimeLock.duration("lock");
        Db.get().addSession("lock", start, dur, dur, true, "10-minute rule");
        TimeLock.clear("lock");
        Prefs.resetPool();
        Notif.alert(c, 2001, "Detox finished", "Your allowance is restored.");
    }

    public static boolean detoxBlocked(Context c, String pkg) {
        Db db = Db.get();
        if (Prefs.detoxAll()) return !db.allow().contains(pkg) && !Util.isEssential(c, pkg);
        return db.detox().contains(pkg);
    }

    /** Why this package must be blocked now, or NONE. Strict reasons first. */
    public static int reason(Context c, String pkg) {
        if (pkg == null || Util.isEssential(c, pkg)) return NONE;
        Db db = Db.get();
        boolean restricted = db.restricted().contains(pkg);
        if (restricted && lockActive()) return LOCK;
        if (restricted && Prefs.pending()) return LIMIT;
        if (DetoxManager.active() && detoxBlocked(c, pkg)) return DETOX;
        if (FocusManager.blocking() && db.detox().contains(pkg)) return FOCUS;
        return NONE;
    }

    /** Reason shown when the block screen is opened without a specific app. */
    public static int anyReason() {
        if (lockActive()) return LOCK;
        if (Prefs.pending()) return LIMIT;
        if (DetoxManager.active()) return DETOX;
        if (FocusManager.blocking()) return FOCUS;
        return NONE;
    }
}
