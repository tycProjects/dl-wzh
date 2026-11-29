package com.hb.gamespace;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    public static final String K_GAMES = "games";
    public static final String K_SCANNED = "scanned_once";
    public static final String K_MODE_ON = "mode_on";
    public static final String K_MODE_START = "mode_start";
    public static final String K_MODE_TOTAL = "mode_total_ms";
    public static final String K_MODE_SESSIONS = "mode_sessions";
    public static final String K_AUTO_DND = "auto_dnd";
    public static final String K_PREV_FILTER = "prev_filter";
    public static final String K_MACRO_ACK = "macro_ack";
    public static final String K_MACROS = "macros";
    public static final String K_SHIZUKU = "shizuku_optional";
    public static final String K_BUBBLE = "bubble_enabled";
    public static final String K_WATCH = "bubble_watch";
    public static final String K_BUBBLE_RIGHT = "bubble_right";
    public static final String K_BUBBLE_Y = "bubble_y";
    public static final String K_RES_CHANGED = "resolution_changed";
    public static final String K_ACTIVATED = "shizuku_activated";
    public static final String K_SETUP_DONE = "setup_done";

    private Prefs() {
    }

    public static SharedPreferences get(Context c) {
        return c.getApplicationContext().getSharedPreferences("hb_gamespace", Context.MODE_PRIVATE);
    }
}
