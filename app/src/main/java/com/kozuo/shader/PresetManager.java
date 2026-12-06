package com.kozuo.shader;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages built-in and user-created shader presets.
 * Presets are stored as JSON in SharedPreferences.
 */
public class PresetManager {

    private final SharedPreferences prefs;

    public PresetManager(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    // ── Apply a named preset ──────────────────────────────────────────────────
    public void applyPreset(String name) {
        Map<String, Object> values = getPresetValues(name);
        if (values == null) return;

        SharedPreferences.Editor ed = prefs.edit();
        for (Map.Entry<String, Object> e : values.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Integer) ed.putInt(e.getKey(), (Integer) v);
            else if (v instanceof Float)   ed.putFloat(e.getKey(), (Float) v);
            else if (v instanceof Boolean) ed.putBoolean(e.getKey(), (Boolean) v);
        }
        ed.putString(Constants.KEY_ACTIVE_PRESET, name);
        ed.apply();
    }

    // ── Built-in presets ─────────────────────────────────────────────────────
    private Map<String, Object> getPresetValues(String name) {
        switch (name) {
            case Constants.PRESET_CINEMATIC:   return cinematic();
            case Constants.PRESET_MIDNIGHT:    return midnight();
            case Constants.PRESET_GOLDEN_HOUR: return goldenHour();
            case Constants.PRESET_COLD_FILM:   return coldFilm();
            case Constants.PRESET_CLEAN:       return clean();
            default:                           return loadCustomPreset(name);
        }
    }

    private Map<String, Object> cinematic() {
        Map<String, Object> m = base();
        m.put(Constants.KEY_VIGNETTE,       true);
        m.put(Constants.KEY_VIGNETTE_SIZE,  65);
        m.put(Constants.KEY_TINT_HUE,       28);   // warm amber
        m.put(Constants.KEY_TINT_STRENGTH,  22);
        m.put(Constants.KEY_GRAIN,          true);
        m.put(Constants.KEY_GRAIN_INTENSITY,30);
        m.put(Constants.KEY_GRAIN_ANIMATED, true);
        m.put(Constants.KEY_CINEMA_BARS,    true);
        m.put(Constants.KEY_BAR_SIZE,       10);
        m.put(Constants.KEY_CONTRAST,       1.15f);
        m.put(Constants.KEY_SATURATION,     0.85f);
        m.put(Constants.KEY_TEMPERATURE,    0.2f);
        return m;
    }

    private Map<String, Object> midnight() {
        Map<String, Object> m = base();
        m.put(Constants.KEY_TINT_HUE,       220);  // deep blue
        m.put(Constants.KEY_TINT_STRENGTH,  40);
        m.put(Constants.KEY_DIM,            60);
        m.put(Constants.KEY_GRAIN,          true);
        m.put(Constants.KEY_GRAIN_INTENSITY,20);
        m.put(Constants.KEY_GRAIN_ANIMATED, false);
        m.put(Constants.KEY_VIGNETTE,       true);
        m.put(Constants.KEY_VIGNETTE_SIZE,  70);
        m.put(Constants.KEY_VIGNETTE_BREATHE, false);
        m.put(Constants.KEY_SATURATION,     0.7f);
        m.put(Constants.KEY_TEMPERATURE,    -0.3f);
        return m;
    }

    private Map<String, Object> goldenHour() {
        Map<String, Object> m = base();
        m.put(Constants.KEY_TINT_HUE,       35);   // orange gold
        m.put(Constants.KEY_TINT_STRENGTH,  35);
        m.put(Constants.KEY_VIGNETTE,       true);
        m.put(Constants.KEY_VIGNETTE_SIZE,  40);
        m.put(Constants.KEY_HAZE,           true);
        m.put(Constants.KEY_HAZE_AMOUNT,    25);
        m.put(Constants.KEY_CONTRAST,       0.95f);
        m.put(Constants.KEY_SATURATION,     1.2f);
        m.put(Constants.KEY_TEMPERATURE,    0.4f);
        return m;
    }

    private Map<String, Object> coldFilm() {
        Map<String, Object> m = base();
        m.put(Constants.KEY_TINT_HUE,       185);  // cyan
        m.put(Constants.KEY_TINT_STRENGTH,  30);
        m.put(Constants.KEY_GRAIN,          true);
        m.put(Constants.KEY_GRAIN_INTENSITY,65);
        m.put(Constants.KEY_GRAIN_ANIMATED, true);
        m.put(Constants.KEY_CINEMA_BARS,    true);
        m.put(Constants.KEY_BAR_SIZE,       8);
        m.put(Constants.KEY_SATURATION,     0.8f);
        m.put(Constants.KEY_TEMPERATURE,    -0.5f);
        m.put(Constants.KEY_CONTRAST,       1.1f);
        return m;
    }

    private Map<String, Object> clean() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(Constants.KEY_DIM,            0);
        m.put(Constants.KEY_TINT_HUE,       0);
        m.put(Constants.KEY_TINT_STRENGTH,  0);
        m.put(Constants.KEY_GRAIN,          false);
        m.put(Constants.KEY_GRAIN_INTENSITY,0);
        m.put(Constants.KEY_GRAIN_ANIMATED, false);
        m.put(Constants.KEY_VIGNETTE,       false);
        m.put(Constants.KEY_VIGNETTE_SIZE,  0);
        m.put(Constants.KEY_VIGNETTE_BREATHE, false);
        m.put(Constants.KEY_CINEMA_BARS,    false);
        m.put(Constants.KEY_BAR_SIZE,       0);
        m.put(Constants.KEY_HAZE,           false);
        m.put(Constants.KEY_HAZE_AMOUNT,    0);
        m.put(Constants.KEY_CONTRAST,       1.0f);
        m.put(Constants.KEY_SATURATION,     1.0f);
        m.put(Constants.KEY_TEMPERATURE,    0.0f);
        return m;
    }

    private Map<String, Object> base() {
        // Start from clean, then override
        return clean();
    }

    // ── Custom preset save / load ─────────────────────────────────────────────
    public void saveCurrentAsCustom(String name) {
        try {
            JSONObject all = getCustomPresetsJson();
            JSONObject preset = new JSONObject();
            preset.put(Constants.KEY_DIM,             prefs.getInt(Constants.KEY_DIM, 0));
            preset.put(Constants.KEY_TINT_HUE,        prefs.getInt(Constants.KEY_TINT_HUE, 0));
            preset.put(Constants.KEY_TINT_STRENGTH,   prefs.getInt(Constants.KEY_TINT_STRENGTH, 0));
            preset.put(Constants.KEY_GRAIN,            prefs.getBoolean(Constants.KEY_GRAIN, false));
            preset.put(Constants.KEY_GRAIN_INTENSITY,  prefs.getInt(Constants.KEY_GRAIN_INTENSITY, 40));
            preset.put(Constants.KEY_GRAIN_ANIMATED,   prefs.getBoolean(Constants.KEY_GRAIN_ANIMATED, true));
            preset.put(Constants.KEY_VIGNETTE,         prefs.getBoolean(Constants.KEY_VIGNETTE, false));
            preset.put(Constants.KEY_VIGNETTE_SIZE,    prefs.getInt(Constants.KEY_VIGNETTE_SIZE, 50));
            preset.put(Constants.KEY_VIGNETTE_BREATHE, prefs.getBoolean(Constants.KEY_VIGNETTE_BREATHE, false));
            preset.put(Constants.KEY_CINEMA_BARS,      prefs.getBoolean(Constants.KEY_CINEMA_BARS, false));
            preset.put(Constants.KEY_BAR_SIZE,         prefs.getInt(Constants.KEY_BAR_SIZE, 10));
            preset.put(Constants.KEY_HAZE,             prefs.getBoolean(Constants.KEY_HAZE, false));
            preset.put(Constants.KEY_HAZE_AMOUNT,      prefs.getInt(Constants.KEY_HAZE_AMOUNT, 30));
            preset.put(Constants.KEY_CONTRAST,         prefs.getFloat(Constants.KEY_CONTRAST, 1.0f));
            preset.put(Constants.KEY_SATURATION,       prefs.getFloat(Constants.KEY_SATURATION, 1.0f));
            preset.put(Constants.KEY_TEMPERATURE,      prefs.getFloat(Constants.KEY_TEMPERATURE, 0.0f));
            all.put(name, preset);
            prefs.edit().putString(Constants.KEY_CUSTOM_PRESETS, all.toString()).apply();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    public void deleteCustomPreset(String name) {
        try {
            JSONObject all = getCustomPresetsJson();
            all.remove(name);
            prefs.edit().putString(Constants.KEY_CUSTOM_PRESETS, all.toString()).apply();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private Map<String, Object> loadCustomPreset(String name) {
        try {
            JSONObject all = getCustomPresetsJson();
            if (!all.has(name)) return null;
            JSONObject p = all.getJSONObject(name);
            Map<String, Object> m = new LinkedHashMap<>();
            Iterator<String> keys = p.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                Object v = p.get(k);
                if (v instanceof Integer) m.put(k, v);
                else if (v instanceof Double) m.put(k, ((Double) v).floatValue());
                else if (v instanceof Boolean) m.put(k, v);
            }
            return m;
        } catch (JSONException e) {
            e.printStackTrace();
            return null;
        }
    }

    private JSONObject getCustomPresetsJson() {
        String raw = prefs.getString(Constants.KEY_CUSTOM_PRESETS, "{}");
        try { return new JSONObject(raw); }
        catch (JSONException e) { return new JSONObject(); }
    }

    public List<String> getBuiltInPresetNames() {
        List<String> list = new ArrayList<>();
        list.add(Constants.PRESET_CINEMATIC);
        list.add(Constants.PRESET_MIDNIGHT);
        list.add(Constants.PRESET_GOLDEN_HOUR);
        list.add(Constants.PRESET_COLD_FILM);
        list.add(Constants.PRESET_CLEAN);
        return list;
    }

    public List<String> getCustomPresetNames() {
        List<String> list = new ArrayList<>();
        try {
            JSONObject all = getCustomPresetsJson();
            Iterator<String> it = all.keys();
            while (it.hasNext()) list.add(it.next());
        } catch (Exception ignored) {}
        return list;
    }

    // ── Export / import as JSON string ───────────────────────────────────────
    public String exportCurrentSettingsJson() {
        try {
            JSONObject p = new JSONObject();
            p.put("name",                        "Kozuo Export");
            p.put(Constants.KEY_DIM,             prefs.getInt(Constants.KEY_DIM, 0));
            p.put(Constants.KEY_TINT_HUE,        prefs.getInt(Constants.KEY_TINT_HUE, 0));
            p.put(Constants.KEY_TINT_STRENGTH,   prefs.getInt(Constants.KEY_TINT_STRENGTH, 0));
            p.put(Constants.KEY_GRAIN,            prefs.getBoolean(Constants.KEY_GRAIN, false));
            p.put(Constants.KEY_GRAIN_INTENSITY,  prefs.getInt(Constants.KEY_GRAIN_INTENSITY, 40));
            p.put(Constants.KEY_GRAIN_ANIMATED,   prefs.getBoolean(Constants.KEY_GRAIN_ANIMATED, true));
            p.put(Constants.KEY_VIGNETTE,         prefs.getBoolean(Constants.KEY_VIGNETTE, false));
            p.put(Constants.KEY_VIGNETTE_SIZE,    prefs.getInt(Constants.KEY_VIGNETTE_SIZE, 50));
            p.put(Constants.KEY_VIGNETTE_BREATHE, prefs.getBoolean(Constants.KEY_VIGNETTE_BREATHE, false));
            p.put(Constants.KEY_CINEMA_BARS,      prefs.getBoolean(Constants.KEY_CINEMA_BARS, false));
            p.put(Constants.KEY_BAR_SIZE,         prefs.getInt(Constants.KEY_BAR_SIZE, 10));
            p.put(Constants.KEY_HAZE,             prefs.getBoolean(Constants.KEY_HAZE, false));
            p.put(Constants.KEY_HAZE_AMOUNT,      prefs.getInt(Constants.KEY_HAZE_AMOUNT, 30));
            p.put(Constants.KEY_CONTRAST,         prefs.getFloat(Constants.KEY_CONTRAST, 1.0f));
            p.put(Constants.KEY_SATURATION,       prefs.getFloat(Constants.KEY_SATURATION, 1.0f));
            p.put(Constants.KEY_TEMPERATURE,      prefs.getFloat(Constants.KEY_TEMPERATURE, 0.0f));
            return p.toString(2);
        } catch (JSONException e) {
            return "{}";
        }
    }

    public boolean importFromJson(String json) {
        try {
            JSONObject p = new JSONObject(json);
            SharedPreferences.Editor ed = prefs.edit();
            if (p.has(Constants.KEY_DIM))             ed.putInt(Constants.KEY_DIM, p.getInt(Constants.KEY_DIM));
            if (p.has(Constants.KEY_TINT_HUE))        ed.putInt(Constants.KEY_TINT_HUE, p.getInt(Constants.KEY_TINT_HUE));
            if (p.has(Constants.KEY_TINT_STRENGTH))   ed.putInt(Constants.KEY_TINT_STRENGTH, p.getInt(Constants.KEY_TINT_STRENGTH));
            if (p.has(Constants.KEY_GRAIN))            ed.putBoolean(Constants.KEY_GRAIN, p.getBoolean(Constants.KEY_GRAIN));
            if (p.has(Constants.KEY_GRAIN_INTENSITY))  ed.putInt(Constants.KEY_GRAIN_INTENSITY, p.getInt(Constants.KEY_GRAIN_INTENSITY));
            if (p.has(Constants.KEY_GRAIN_ANIMATED))   ed.putBoolean(Constants.KEY_GRAIN_ANIMATED, p.getBoolean(Constants.KEY_GRAIN_ANIMATED));
            if (p.has(Constants.KEY_VIGNETTE))         ed.putBoolean(Constants.KEY_VIGNETTE, p.getBoolean(Constants.KEY_VIGNETTE));
            if (p.has(Constants.KEY_VIGNETTE_SIZE))    ed.putInt(Constants.KEY_VIGNETTE_SIZE, p.getInt(Constants.KEY_VIGNETTE_SIZE));
            if (p.has(Constants.KEY_VIGNETTE_BREATHE)) ed.putBoolean(Constants.KEY_VIGNETTE_BREATHE, p.getBoolean(Constants.KEY_VIGNETTE_BREATHE));
            if (p.has(Constants.KEY_CINEMA_BARS))      ed.putBoolean(Constants.KEY_CINEMA_BARS, p.getBoolean(Constants.KEY_CINEMA_BARS));
            if (p.has(Constants.KEY_BAR_SIZE))         ed.putInt(Constants.KEY_BAR_SIZE, p.getInt(Constants.KEY_BAR_SIZE));
            if (p.has(Constants.KEY_HAZE))             ed.putBoolean(Constants.KEY_HAZE, p.getBoolean(Constants.KEY_HAZE));
            if (p.has(Constants.KEY_HAZE_AMOUNT))      ed.putInt(Constants.KEY_HAZE_AMOUNT, p.getInt(Constants.KEY_HAZE_AMOUNT));
            if (p.has(Constants.KEY_CONTRAST))         ed.putFloat(Constants.KEY_CONTRAST, (float) p.getDouble(Constants.KEY_CONTRAST));
            if (p.has(Constants.KEY_SATURATION))       ed.putFloat(Constants.KEY_SATURATION, (float) p.getDouble(Constants.KEY_SATURATION));
            if (p.has(Constants.KEY_TEMPERATURE))      ed.putFloat(Constants.KEY_TEMPERATURE, (float) p.getDouble(Constants.KEY_TEMPERATURE));
            ed.apply();
            return true;
        } catch (JSONException e) {
            return false;
        }
    }
}
