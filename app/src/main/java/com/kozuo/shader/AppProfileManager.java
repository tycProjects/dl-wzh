package com.kozuo.shader;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Manages per-app shader profiles.
 * Uses UsageStatsManager to detect foreground app.
 */
public class AppProfileManager {

    private final SharedPreferences prefs;

    public AppProfileManager(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    public void saveProfile(String packageName, String presetName) {
        try {
            JSONObject all = getAll();
            all.put(packageName, presetName);
            prefs.edit().putString(Constants.KEY_APP_PROFILES, all.toString()).apply();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    public void removeProfile(String packageName) {
        try {
            JSONObject all = getAll();
            all.remove(packageName);
            prefs.edit().putString(Constants.KEY_APP_PROFILES, all.toString()).apply();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    public String getPresetForApp(String packageName) {
        try {
            JSONObject all = getAll();
            if (all.has(packageName)) return all.getString(packageName);
        } catch (JSONException e) { e.printStackTrace(); }
        return null;
    }

    public List<String> getProfiledApps() {
        List<String> list = new ArrayList<>();
        try {
            JSONObject all = getAll();
            Iterator<String> it = all.keys();
            while (it.hasNext()) list.add(it.next());
        } catch (Exception ignored) {}
        return list;
    }

    private JSONObject getAll() {
        String raw = prefs.getString(Constants.KEY_APP_PROFILES, "{}");
        try { return new JSONObject(raw); }
        catch (JSONException e) { return new JSONObject(); }
    }

    // ── Static: get current foreground app ───────────────────────────────────
    public static String getForegroundApp(Context context) {
        try {
            UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            UsageEvents events = usm.queryEvents(now - 5000, now);
            UsageEvents.Event event = new UsageEvents.Event();
            String lastApp = null;
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    lastApp = event.getPackageName();
                }
            }
            return lastApp;
        } catch (Exception e) {
            return null;
        }
    }

    // ── Static: apply profile for the given app ───────────────────────────────
    public static void applyProfileForApp(Context context, String pkg, SharedPreferences prefs) {
        AppProfileManager apm = new AppProfileManager(prefs);
        String presetName = apm.getPresetForApp(pkg);
        if (presetName != null) {
            new PresetManager(prefs).applyPreset(presetName);
        }
    }
}
