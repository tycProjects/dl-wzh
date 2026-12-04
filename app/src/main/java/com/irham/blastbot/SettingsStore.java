package com.irham.blastbot;

import android.content.Context;
import android.content.SharedPreferences;

public final class SettingsStore {
    private static final String PREFS = "blastbot_settings";
    private static final String KEY_AUTO_RESOLUTION = "auto_resolution";
    private static final String KEY_WIDTH = "reference_width";
    private static final String KEY_HEIGHT = "reference_height";
    private static final String KEY_MODE = "play_mode";
    private static final String KEY_SPEED = "play_speed_ms";

    public static final String MODE_AUTO = "auto";
    public static final String MODE_RECOMMEND = "recommend";

    private SettingsStore() { }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isAutoResolution(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_RESOLUTION, false);
    }

    public static int getReferenceWidth(Context context) {
        return clamp(prefs(context).getInt(KEY_WIDTH, 473), 240, 4320);
    }

    public static int getReferenceHeight(Context context) {
        return clamp(prefs(context).getInt(KEY_HEIGHT, 1058), 400, 7680);
    }

    public static String getMode(Context context) {
        String value = prefs(context).getString(KEY_MODE, MODE_AUTO);
        return MODE_RECOMMEND.equals(value) ? MODE_RECOMMEND : MODE_AUTO;
    }

    public static int getSpeedMs(Context context) {
        return clamp(prefs(context).getInt(KEY_SPEED, 1000), 300, 2500);
    }

    public static void save(Context context, boolean autoResolution, int width, int height,
                            String mode, int speedMs) {
        prefs(context).edit()
                .putBoolean(KEY_AUTO_RESOLUTION, autoResolution)
                .putInt(KEY_WIDTH, clamp(width, 240, 4320))
                .putInt(KEY_HEIGHT, clamp(height, 400, 7680))
                .putString(KEY_MODE, MODE_RECOMMEND.equals(mode) ? MODE_RECOMMEND : MODE_AUTO)
                .putInt(KEY_SPEED, clamp(speedMs, 300, 2500))
                .apply();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
