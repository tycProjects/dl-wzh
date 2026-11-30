package com.hb.gamespace;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;

/**
 * Gaming Mode is just a saved on/off state plus (optionally) Do Not Disturb.
 * There is no background service; screens poll only while they are visible and Gaming Mode is ON.
 */
public final class GameModeController {

    private GameModeController() {
    }

    public static boolean isOn(Context c) {
        return Prefs.get(c).getBoolean(Prefs.K_MODE_ON, false);
    }

    public static boolean dndGranted(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm.isNotificationPolicyAccessGranted();
    }

    public static void enable(Context c) {
        SharedPreferences p = Prefs.get(c);
        if (p.getBoolean(Prefs.K_MODE_ON, false)) return;
        SharedPreferences.Editor e = p.edit();
        e.putBoolean(Prefs.K_MODE_ON, true);
        e.putLong(Prefs.K_MODE_START, System.currentTimeMillis());
        e.putInt(Prefs.K_PREV_FILTER, -1);
        if (p.getBoolean(Prefs.K_AUTO_DND, false) && dndGranted(c)) {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            try {
                int previous = nm.getCurrentInterruptionFilter();
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                e.putInt(Prefs.K_PREV_FILTER, previous);
            } catch (SecurityException ignored) {
                // permission was revoked; carry on without DND
            }
        }
        e.apply();
    }

    public static void disable(Context c) {
        SharedPreferences p = Prefs.get(c);
        if (!p.getBoolean(Prefs.K_MODE_ON, false)) return;
        SharedPreferences.Editor e = p.edit();
        long elapsed = System.currentTimeMillis() - p.getLong(Prefs.K_MODE_START, System.currentTimeMillis());
        if (elapsed < 0) elapsed = 0;
        e.putLong(Prefs.K_MODE_TOTAL, p.getLong(Prefs.K_MODE_TOTAL, 0L) + elapsed);
        e.putInt(Prefs.K_MODE_SESSIONS, p.getInt(Prefs.K_MODE_SESSIONS, 0) + 1);
        int prev = p.getInt(Prefs.K_PREV_FILTER, -1);
        if (prev != -1 && dndGranted(c)) {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            try {
                nm.setInterruptionFilter(prev);
            } catch (SecurityException ignored) {
                // nothing else we can do
            }
        }
        e.putInt(Prefs.K_PREV_FILTER, -1);
        e.putBoolean(Prefs.K_MODE_ON, false);
        e.apply();
    }

    /** Total time spent in Gaming Mode, including the current session. */
    public static long totalMs(Context c) {
        SharedPreferences p = Prefs.get(c);
        long total = p.getLong(Prefs.K_MODE_TOTAL, 0L);
        if (p.getBoolean(Prefs.K_MODE_ON, false)) {
            long run = System.currentTimeMillis() - p.getLong(Prefs.K_MODE_START, System.currentTimeMillis());
            if (run > 0) total += run;
        }
        return total;
    }
}
