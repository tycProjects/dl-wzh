package com.hb.gamespace;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Keymap = Trigger Areas. A trigger area starts a group of touch actions, either when you touch the area,
 * or when you press a volume button (or both). Actions: Press, Tap, Crazy Tap, Twice Tap, Release Tap.
 */
public final class KeymapStore {

    public static final int T_PRESS = 0;
    public static final int T_TAP = 1;
    public static final int T_CRAZY = 2;
    public static final int T_TWICE = 3;
    public static final int T_RELEASE = 4;

    public static final int M_TOUCH = 0;
    public static final int M_VOLUME = 1;
    public static final int M_BOTH = 2;

    public static final String[] TYPE_NAMES = {"Press", "Tap", "Crazy Tap", "Twice Tap", "Release Tap"};
    public static final String[] MODE_NAMES = {"Touch", "Volume button", "Touch+volume"};
    public static final int[] COLORS = {0xFFFFFFFF, 0xFF000000, 0xFFFF3B30, 0xFF34C759,
            0xFFBF7BFF, 0xFFFFDD85, 0xFFFF6A00, 0xFF00FFFF};

    public static class Action {
        public String id;
        public int type = T_TAP;
        public float x, y;     // where the touch is injected
    }

    public static class Area {
        public String id;
        public String name = "Trigger Area";
        public float cx, cy, r;
        public int mode = M_TOUCH;
        public int volKey = 0;   // 0 = Volume up, 1 = Volume down
        public List<Action> actions = new ArrayList<Action>();
    }

    private KeymapStore() {
    }

    public static String typeName(int t) {
        return TYPE_NAMES[Math.max(0, Math.min(TYPE_NAMES.length - 1, t))];
    }

    public static boolean enabled(Context c) {
        return Prefs.get(c).getBoolean("km_enabled", true);
    }

    public static boolean quickPanel(Context c) {
        return Prefs.get(c).getBoolean("km_quick", true);
    }

    public static boolean indicator(Context c) {
        return Prefs.get(c).getBoolean("km_indicator", true);
    }

    public static int indicatorColor(Context c) {
        return Prefs.get(c).getInt("km_ind_color", 0xFFFFFFFF);
    }

    public static int indicatorAlpha(Context c) {
        return Prefs.get(c).getInt("km_ind_alpha", 90);
    }

    public static Area newArea(float cx, float cy, float r) {
        Area a = new Area();
        a.id = UUID.randomUUID().toString();
        a.cx = cx;
        a.cy = cy;
        a.r = r;
        return a;
    }

    public static Action newAction(int type, float x, float y) {
        Action k = new Action();
        k.id = UUID.randomUUID().toString();
        k.type = type;
        k.x = x;
        k.y = y;
        return k;
    }

    public static List<Area> load(Context c, String pkg) {
        String raw = Prefs.get(c).getString("km2_" + pkg, "[]");
        try {
            return parse(new JSONArray(raw), false);
        } catch (JSONException e) {
            return new ArrayList<Area>();
        }
    }

    public static void save(Context c, String pkg, List<Area> list) {
        Prefs.get(c).edit().putString("km2_" + pkg, toArray(list).toString()).apply();
        KeymapEngine.invalidate();
    }

    private static JSONArray toArray(List<Area> list) {
        JSONArray out = new JSONArray();
        try {
            for (int i = 0; i < list.size(); i++) {
                Area a = list.get(i);
                JSONObject o = new JSONObject();
                o.put("id", a.id);
                o.put("n", a.name);
                o.put("cx", (double) a.cx);
                o.put("cy", (double) a.cy);
                o.put("r", (double) a.r);
                o.put("m", a.mode);
                o.put("vk", a.volKey);
                JSONArray acts = new JSONArray();
                for (int j = 0; j < a.actions.size(); j++) {
                    Action k = a.actions.get(j);
                    JSONObject ko = new JSONObject();
                    ko.put("id", k.id);
                    ko.put("t", k.type);
                    ko.put("x", (double) k.x);
                    ko.put("y", (double) k.y);
                    acts.put(ko);
                }
                o.put("a", acts);
                out.put(o);
            }
        } catch (JSONException ignored) {
            // primitives only
        }
        return out;
    }

    private static List<Area> parse(JSONArray arr, boolean freshIds) throws JSONException {
        List<Area> out = new ArrayList<Area>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Area a = new Area();
            a.id = freshIds ? UUID.randomUUID().toString() : o.optString("id", UUID.randomUUID().toString());
            a.name = o.optString("n", "Trigger Area");
            a.cx = (float) o.optDouble("cx", 300);
            a.cy = (float) o.optDouble("cy", 300);
            a.r = (float) o.optDouble("r", 120);
            a.mode = Math.max(0, Math.min(2, o.optInt("m", 0)));
            a.volKey = o.optInt("vk", 0) == 1 ? 1 : 0;
            JSONArray acts = o.optJSONArray("a");
            if (acts != null) {
                for (int j = 0; j < acts.length(); j++) {
                    JSONObject ko = acts.getJSONObject(j);
                    Action k = new Action();
                    k.id = freshIds ? UUID.randomUUID().toString() : ko.optString("id", UUID.randomUUID().toString());
                    k.type = Math.max(0, Math.min(4, ko.optInt("t", T_TAP)));
                    k.x = (float) ko.optDouble("x", 0);
                    k.y = (float) ko.optDouble("y", 0);
                    a.actions.add(k);
                }
            }
            out.add(a);
        }
        return out;
    }

    public static String export(List<Area> list) {
        try {
            JSONObject o = new JSONObject();
            o.put("hbkeymap", 2);
            o.put("areas", toArray(list));
            return o.toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    public static List<Area> importJson(String text) throws JSONException {
        String s = text.trim();
        JSONArray a = s.startsWith("[") ? new JSONArray(s) : new JSONObject(s).getJSONArray("areas");
        return parse(a, true);
    }
}
