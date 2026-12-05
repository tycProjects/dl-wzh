package com.unplug.x.kervii.focus;

import android.content.Context;

import com.unplug.x.kervii.core.Db;
import com.unplug.x.kervii.core.Prefs;
import com.unplug.x.kervii.core.TimeLock;
import com.unplug.x.kervii.notifications.Notif;
import com.unplug.x.kervii.services.MonitorService;

/** Focus timer: persistent, pausable, survives process death and reboot. State: 0 idle, 1 running, 2 paused. */
public final class FocusManager {
    public static int state() { return Prefs.sp().getInt("focus_state", 0); }
    public static boolean running() { return state() == 1; }
    public static boolean paused() { return state() == 2; }
    public static long planned() { return Prefs.sp().getLong("focus_planned", 0); }

    public static long remaining() {
        if (state() == 1) return TimeLock.remaining("focus");
        if (state() == 2) return Prefs.sp().getLong("focus_paused_rem", 0);
        return 0;
    }

    public static boolean blocking() {
        return running() && Prefs.sp().getBoolean("focus_block_session", false);
    }

    public static void start(Context c, int minutes, boolean block) {
        long ms = minutes * 60000L;
        TimeLock.start("focus", ms);
        Prefs.sp().edit().putInt("focus_state", 1).putLong("focus_planned", ms)
                .putLong("focus_start", System.currentTimeMillis())
                .putBoolean("focus_block_session", block).apply();
        Db.get().event("FOCUS_START", null);
        if (Prefs.monitoring()) MonitorService.start(c);
    }

    public static void pause() {
        if (state() != 1) return;
        long rem = TimeLock.remaining("focus");
        TimeLock.clear("focus");
        Prefs.sp().edit().putInt("focus_state", 2).putLong("focus_paused_rem", rem).apply();
    }

    public static void resume() {
        if (state() != 2) return;
        TimeLock.start("focus", Prefs.sp().getLong("focus_paused_rem", 0));
        Prefs.sp().edit().putInt("focus_state", 1).apply();
    }

    /** Ends the session. natural=true when the countdown finished; false when the user finishes early. */
    public static void finish(Context c, boolean natural) {
        if (state() == 0) return;
        long rem = remaining();
        long planned = planned();
        long actual = natural ? planned : Math.max(0, planned - rem);
        long start = Prefs.sp().getLong("focus_start", System.currentTimeMillis());
        Db.get().addSession("focus", start, planned, actual, natural, Prefs.sp().getBoolean("focus_block_session", false) ? "block" : "");
        TimeLock.clear("focus");
        Prefs.sp().edit().putInt("focus_state", 0).putLong("focus_paused_rem", 0).apply();
        if (natural) Notif.alert(c, 2003, "Focus complete", "Session finished. Well done.");
    }

    public static void tick(Context c) {
        if (state() == 1 && TimeLock.expired("focus")) finish(c, true);
    }
}
