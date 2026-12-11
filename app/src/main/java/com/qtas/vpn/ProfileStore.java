package com.qtas.vpn;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ProfileStore {
    private static final String PREF = "qtas_profiles";
    private static final String KEY = "items";
    private final SharedPreferences prefs;

    public ProfileStore(Context c) {
        prefs = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public List<Profile> all() {
        List<Profile> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(Profile.fromJson(a.getJSONObject(i)));
        } catch (Exception ignored) {}
        return out;
    }

    public void add(Profile p) {
        List<Profile> list = all();
        list.add(p);
        JSONArray a = new JSONArray();
        for (Profile item : list) a.put(item.toJson());
        prefs.edit().putString(KEY, a.toString()).apply();
    }

    public void remove(int index) {
        List<Profile> list = all();
        if (index < 0 || index >= list.size()) return;
        list.remove(index);
        JSONArray a = new JSONArray();
        for (Profile item : list) a.put(item.toJson());
        prefs.edit().putString(KEY, a.toString()).apply();
    }
}
