package com.hb.gamespace;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MacroStore {

    private MacroStore() {
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public static List<Macro> load(Context c) {
        List<Macro> out = new ArrayList<Macro>();
        String raw = Prefs.get(c).getString(Prefs.K_MACROS, "[]");
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(Macro.fromJson(o));
            }
        } catch (JSONException e) {
            // corrupted data: start fresh rather than crash
        }
        return out;
    }

    public static void save(Context c, List<Macro> macros) {
        JSONArray a = new JSONArray();
        try {
            for (int i = 0; i < macros.size(); i++) a.put(macros.get(i).toJson());
        } catch (JSONException e) {
            return;
        }
        Prefs.get(c).edit().putString(Prefs.K_MACROS, a.toString()).apply();
    }

    public static Macro find(Context c, String id) {
        List<Macro> all = load(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) return all.get(i);
        }
        return null;
    }

    public static void update(Context c, Macro m) {
        List<Macro> all = load(c);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(m.id)) {
                all.set(i, m);
                found = true;
                break;
            }
        }
        if (!found) all.add(m);
        save(c, all);
    }
}
