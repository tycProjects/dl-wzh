package com.unplug.x.kervii.core;

import android.content.Context;
import android.content.SharedPreferences;

import com.unplug.x.kervii.detox.DetoxManager;

/** All small persistent settings and the shared 10-minute allowance state. */
public final class Prefs {
    private static SharedPreferences sp;

    public static synchronized void init(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences("unplugx", Context.MODE_PRIVATE);
    }

    public static SharedPreferences sp() { return sp; }

    // ---- configuration ----
    public static int ruleLimitMin() { return sp.getInt("rule_limit_min", 10); }
    public static void setRuleLimitMin(int m) { sp.edit().putInt("rule_limit_min", Math.max(1, Math.min(120, m))).apply(); }
    public static int dailyBudgetMin() { return sp.getInt("daily_budget_min", 60); }
    public static void setDailyBudgetMin(int m) { sp.edit().putInt("daily_budget_min", Math.max(5, Math.min(600, m))).apply(); }
    public static int delaySec() { return sp.getInt("delay_sec", 10); }
    public static boolean monitoring() { return sp.getBoolean("monitoring", true); }
    public static void setMonitoring(boolean b) { sp.edit().putBoolean("monitoring", b).apply(); }
    public static boolean detoxAll() { return sp.getBoolean("detox_all", false); }
    public static void setDetoxAll(boolean b) { sp.edit().putBoolean("detox_all", b).apply(); }
    public static boolean focusBlock() { return sp.getBoolean("focus_block", true); }
    public static void setFocusBlock(boolean b) { sp.edit().putBoolean("focus_block", b).apply(); }
    public static int threshold() { return sp.getInt("distract_threshold", 50); }
    public static void setThreshold(int t) { sp.edit().putInt("distract_threshold", Math.max(20, Math.min(90, t))).apply(); }
    public static int defFocusMin() { return sp.getInt("def_focus_min", 25); }
    public static int defDetoxMin() { return sp.getInt("def_detox_min", 10); }
    public static long activeProfile() { return sp.getLong("active_profile", 0); }

    // ---- shared allowance (the "10-minute rule") ----
    public static long poolMs() { return sp.getLong("pool_ms", 0); }
    public static void addPool(long ms) { sp.edit().putLong("pool_ms", poolMs() + ms).apply(); }
    public static void resetPool() { sp.edit().putLong("pool_ms", 0).apply(); }
    public static boolean pending() { return sp.getBoolean("pool_pending", false); }
    public static void setPending(boolean b) { sp.edit().putBoolean("pool_pending", b).apply(); }

    /** Daily reset of the allowance, but never while the user is locked or must still choose a detox. */
    public static void rollover() {
        String today = Util.day(System.currentTimeMillis());
        if (!today.equals(sp.getString("pool_day", ""))) {
            if (!pending() && !com.unplug.x.kervii.blocking.Restrictions.lockActive()) resetPool();
            sp.edit().putString("pool_day", today).apply();
        }
    }

    /** True while ordinary settings must not weaken restrictions. */
    public static boolean strictActive() {
        return com.unplug.x.kervii.blocking.Restrictions.lockActive() || pending() || DetoxManager.active();
    }
}
