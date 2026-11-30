package com.hb.gamespace;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.provider.Settings;

/**
 * Per-game preferences. When a game session starts, the profile is applied (Do Not Disturb, brightness,
 * media volume); when the session ends, the previous values are restored.
 */
public final class GameProfiles {

    private static final String K_PREV_DND = "prof_prev_dnd";
    private static final String K_PREV_BRIGHT = "prof_prev_bright";
    private static final String K_PREV_BMODE = "prof_prev_bmode";
    private static final String K_PREV_VOL = "prof_prev_vol";

    public static class Profile {
        public boolean dnd = false;
        public int brightness = -1;   // -1 = leave unchanged, else 10..255
        public int mediaVolume = -1;  // -1 = leave unchanged, else 0..max

        public boolean any() {
            return dnd || brightness >= 0 || mediaVolume >= 0;
        }
    }

    private GameProfiles() {
    }

    public static Profile get(Context c, String pkg) {
        SharedPreferences p = Prefs.get(c);
        Profile r = new Profile();
        r.dnd = p.getBoolean("prof_" + pkg + "_dnd", false);
        r.brightness = p.getInt("prof_" + pkg + "_bright", -1);
        r.mediaVolume = p.getInt("prof_" + pkg + "_vol", -1);
        return r;
    }

    public static void save(Context c, String pkg, Profile r) {
        Prefs.get(c).edit()
                .putBoolean("prof_" + pkg + "_dnd", r.dnd)
                .putInt("prof_" + pkg + "_bright", r.brightness)
                .putInt("prof_" + pkg + "_vol", r.mediaVolume)
                .apply();
    }

    public static void apply(Context c, String pkg) {
        Profile r = get(c, pkg);
        if (!r.any()) return;
        SharedPreferences sp = Prefs.get(c);
        SharedPreferences.Editor e = sp.edit();
        try {
            if (r.dnd && GameModeController.dndGranted(c)) {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (!sp.contains(K_PREV_DND)) e.putInt(K_PREV_DND, nm.getCurrentInterruptionFilter());
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
            }
            if (r.brightness >= 0 && Settings.System.canWrite(c)) {
                if (!sp.contains(K_PREV_BRIGHT)) {
                    e.putInt(K_PREV_BRIGHT, Settings.System.getInt(c.getContentResolver(),
                            Settings.System.SCREEN_BRIGHTNESS, 128));
                    e.putInt(K_PREV_BMODE, Settings.System.getInt(c.getContentResolver(),
                            Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL));
                }
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, r.brightness);
            }
            if (r.mediaVolume >= 0) {
                AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
                if (!sp.contains(K_PREV_VOL)) e.putInt(K_PREV_VOL, am.getStreamVolume(AudioManager.STREAM_MUSIC));
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(0, Math.min(max, r.mediaVolume)), 0);
            }
        } catch (Exception ignored) {
            // a permission was revoked; skip silently
        }
        e.apply();
    }

    public static void restore(Context c) {
        SharedPreferences sp = Prefs.get(c);
        SharedPreferences.Editor e = sp.edit();
        try {
            if (sp.contains(K_PREV_DND) && GameModeController.dndGranted(c)) {
                NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
                nm.setInterruptionFilter(sp.getInt(K_PREV_DND, NotificationManager.INTERRUPTION_FILTER_ALL));
            }
            if (sp.contains(K_PREV_BRIGHT) && Settings.System.canWrite(c)) {
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                        sp.getInt(K_PREV_BMODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL));
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS,
                        sp.getInt(K_PREV_BRIGHT, 128));
            }
            if (sp.contains(K_PREV_VOL)) {
                AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
                am.setStreamVolume(AudioManager.STREAM_MUSIC, sp.getInt(K_PREV_VOL, 5), 0);
            }
        } catch (Exception ignored) {
            // nothing else we can do
        }
        e.remove(K_PREV_DND).remove(K_PREV_BRIGHT).remove(K_PREV_BMODE).remove(K_PREV_VOL);
        e.apply();
    }
}
