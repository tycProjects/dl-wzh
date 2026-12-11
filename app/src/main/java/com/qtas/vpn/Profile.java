package com.qtas.vpn;

import org.json.JSONObject;

public class Profile {
    public final String name;
    public final String type;
    public final String uri;

    public Profile(String name, String type, String uri) {
        this.name = name;
        this.type = type;
        this.uri = uri;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("name", name);
            o.put("type", type);
            o.put("uri", uri);
        } catch (Exception ignored) {}
        return o;
    }

    public static Profile fromJson(JSONObject o) {
        return new Profile(o.optString("name", "Imported profile"),
                o.optString("type", "Unknown"), o.optString("uri", ""));
    }
}
