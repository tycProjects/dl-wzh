package com.hb.gamespace;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * Ads that the admin adds from the admin app. They are only shown inside HB GAME SPACE screens
 * (when the app opens, or just before a game is launched from the app), never on top of a game.
 */
public final class AdManager {

    public static class Ad {
        public String id = "";
        public String title = "";
        public String type = "image";       // image, video, web, text
        public String mediaUrl = "";
        public String clickUrl = "";
        public String text = "";
        public String placement = "both";   // app_open, before_game, both
        public int skipAfter = 5;           // seconds before the Skip button appears
        public int cooldownMin = 0;         // minimum minutes between two ads
        public int order = 0;
        public boolean enabled = true;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("title", title);
            o.put("type", type);
            o.put("mediaUrl", mediaUrl);
            o.put("clickUrl", clickUrl);
            o.put("text", text);
            o.put("placement", placement);
            o.put("skipAfter", skipAfter);
            o.put("cooldownMin", cooldownMin);
            o.put("order", order);
            o.put("enabled", enabled);
            return o;
        }

        public static Ad fromJson(String id, JSONObject o) {
            Ad a = new Ad();
            a.id = o.optString("id", id);
            a.title = o.optString("title", "");
            a.type = o.optString("type", "image");
            a.mediaUrl = o.optString("mediaUrl", "");
            a.clickUrl = o.optString("clickUrl", "");
            a.text = o.optString("text", "");
            a.placement = o.optString("placement", "both");
            a.skipAfter = Math.max(0, Math.min(60, o.optInt("skipAfter", 5)));
            a.cooldownMin = Math.max(0, o.optInt("cooldownMin", 0));
            a.order = o.optInt("order", 0);
            a.enabled = o.optBoolean("enabled", true);
            return a;
        }
    }

    private static final String K_CACHE = "ads_cache";
    private static final String K_LAST = "ads_last_shown";
    private static final String K_ROT = "ads_rotation";
    private static long lastFetch = 0L;

    private AdManager() {
    }

    public static boolean configured() {
        return CloudConfig.configured();
    }

    /** Downloads the ad list in the background and keeps it for later. */
    public static void refresh(final Context c, boolean force) {
        if (!configured()) return;
        long now = System.currentTimeMillis();
        if (!force && now - lastFetch < 5 * 60000L) return;
        lastFetch = now;
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String body = CloudConfig.fetch(CloudConfig.ADS_NODE);
                if (body != null) Prefs.get(app).edit().putString(K_CACHE, body).apply();
            }
        }).start();
    }

    public static List<Ad> cached(Context c) {
        List<Ad> out = new ArrayList<Ad>();
        String json = Prefs.get(c).getString(K_CACHE, null);
        if (json == null || "null".equals(json.trim())) return out;
        try {
            JSONObject o = new JSONObject(json);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String key = it.next();
                JSONObject a = o.optJSONObject(key);
                if (a != null) out.add(Ad.fromJson(key, a));
            }
        } catch (JSONException ignored) {
            // bad data: no ads
        }
        return out;
    }

    /**
     * Returns an intent that shows the next suitable ad, or null when no ad should be shown now.
     * After the ad, AdActivity opens nextClass (an Activity class name) or launches launchPkg.
     */
    public static Intent buildIntent(Context c, String placement, String nextClass, String launchPkg) {
        if (!configured()) return null;
        SharedPreferences p = Prefs.get(c);
        if (!p.getBoolean(Prefs.K_SETUP_DONE, false)) return null;   // never on the first run
        long now = System.currentTimeMillis();
        long last = p.getLong(K_LAST, 0L);
        List<Ad> ok = new ArrayList<Ad>();
        List<Ad> all = cached(c);
        for (int i = 0; i < all.size(); i++) {
            Ad a = all.get(i);
            if (!a.enabled) continue;
            if (!("both".equals(a.placement) || placement.equals(a.placement))) continue;
            if (now - last < a.cooldownMin * 60000L) continue;
            if ("text".equals(a.type) ? a.text.length() == 0 : a.mediaUrl.length() == 0) continue;
            ok.add(a);
        }
        if (ok.isEmpty()) return null;
        Collections.sort(ok, new Comparator<Ad>() {
            @Override
            public int compare(Ad x, Ad y) {
                return x.order < y.order ? -1 : (x.order > y.order ? 1 : 0);
            }
        });
        int rot = p.getInt(K_ROT, 0);
        Ad ad = ok.get(rot % ok.size());
        p.edit().putInt(K_ROT, rot + 1).putLong(K_LAST, now).apply();
        try {
            Intent i = new Intent(c, AdActivity.class);
            i.putExtra("ad", ad.toJson().toString());
            if (nextClass != null) i.putExtra("next", nextClass);
            if (launchPkg != null) i.putExtra("launch", launchPkg);
            return i;
        } catch (JSONException e) {
            return null;
        }
    }
}
