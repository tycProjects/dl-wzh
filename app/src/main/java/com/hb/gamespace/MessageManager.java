package com.hb.gamespace;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** Messages the admin sends from the admin app. Fetched when the app is opened (no push service). */
public final class MessageManager {

    public static class Msg {
        public String id = "";
        public String title = "";
        public String body = "";
        public String target = "all";
        public String link = "";
        public long time;
    }

    /** Number of unread messages for this user (shown as a dot on the Account tab). */
    public static volatile int unread = 0;

    private static final String K_CACHE = "msg_cache";
    private static final String K_READ = "msg_read";
    private static long lastFetch = 0L;

    private MessageManager() {
    }

    public static boolean configured() {
        return CloudConfig.configured();
    }

    /** Fetches in the background, then runs onUi on the main thread (can be null). */
    public static void refresh(final Activity a, final Runnable onUi) {
        recompute(a);
        if (!configured()) {
            if (onUi != null) onUi.run();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastFetch < 45000L) {
            if (onUi != null) onUi.run();
            return;
        }
        lastFetch = now;
        final Context app = a.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String body = CloudConfig.fetch(CloudConfig.MSG_NODE);
                if (body != null) Prefs.get(app).edit().putString(K_CACHE, body).apply();
                recompute(app);
                if (onUi != null && !a.isFinishing()) a.runOnUiThread(onUi);
            }
        }).start();
    }

    private static List<Msg> parse(String json) {
        List<Msg> out = new ArrayList<Msg>();
        if (json == null || json.length() == 0 || "null".equals(json.trim())) return out;
        try {
            JSONObject o = new JSONObject(json);
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String key = it.next();
                JSONObject m = o.optJSONObject(key);
                if (m == null) continue;
                Msg x = new Msg();
                x.id = key;
                x.title = m.optString("title", "");
                x.body = m.optString("body", "");
                x.target = m.optString("target", "all");
                x.link = m.optString("link", "");
                x.time = m.optLong("time", 0L);
                out.add(x);
            }
        } catch (JSONException ignored) {
            // bad data: show nothing
        }
        return out;
    }

    /** Messages for this user (everyone + this user's ID), newest first. */
    public static List<Msg> list(Context c) {
        String me = UserId.get(c);
        List<Msg> all = parse(Prefs.get(c).getString(K_CACHE, null));
        List<Msg> mine = new ArrayList<Msg>();
        for (int i = 0; i < all.size(); i++) {
            String t = all.get(i).target;
            if ("all".equalsIgnoreCase(t) || me.equalsIgnoreCase(t)) mine.add(all.get(i));
        }
        Collections.sort(mine, new Comparator<Msg>() {
            @Override
            public int compare(Msg a, Msg b) {
                return a.time < b.time ? 1 : (a.time > b.time ? -1 : 0);
            }
        });
        return mine;
    }

    private static Set<String> readSet(Context c) {
        return new HashSet<String>(Prefs.get(c).getStringSet(K_READ, new HashSet<String>()));
    }

    public static boolean isRead(Context c, String id) {
        return readSet(c).contains(id);
    }

    public static void markRead(Context c, String id) {
        Set<String> s = readSet(c);
        s.add(id);
        Prefs.get(c).edit().putStringSet(K_READ, s).apply();
        recompute(c);
    }

    public static void markAllRead(Context c) {
        Set<String> s = readSet(c);
        List<Msg> l = list(c);
        for (int i = 0; i < l.size(); i++) s.add(l.get(i).id);
        Prefs.get(c).edit().putStringSet(K_READ, s).apply();
        recompute(c);
    }

    public static void recompute(Context c) {
        Set<String> read = readSet(c);
        List<Msg> l = list(c);
        int n = 0;
        for (int i = 0; i < l.size(); i++) {
            if (!read.contains(l.get(i).id)) n++;
        }
        unread = n;
    }
}
