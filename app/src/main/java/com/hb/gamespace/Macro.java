package com.hb.gamespace;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A macro profile: a list of taps/swipes tied to one target game. */
public class Macro {

    public static class Step {
        public float x1, y1, x2, y2;
        public long delayMs;     // wait before this step
        public long durationMs;  // how long the finger stays down / the swipe takes

        public boolean isSwipe() {
            return Math.hypot(x2 - x1, y2 - y1) > 24.0;
        }
    }

    public String id;
    public String name = "Macro";
    public String pkg;            // target game package; macro only runs while it is in the foreground
    public boolean enabled = true;
    public int loops = 1;
    public int gapMs = 500;
    public int startDelaySec = 5;
    public boolean triggerEnabled = false;   // floating on-screen button that runs this macro
    public float triggerX = -1f;
    public float triggerY = -1f;
    public List<Step> steps = new ArrayList<Step>();

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("pkg", pkg == null ? "" : pkg);
        o.put("enabled", enabled);
        o.put("loops", loops);
        o.put("gap", gapMs);
        o.put("start", startDelaySec);
        o.put("te", triggerEnabled);
        o.put("tx", (double) triggerX);
        o.put("ty", (double) triggerY);
        JSONArray a = new JSONArray();
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            JSONObject j = new JSONObject();
            j.put("x1", (double) s.x1);
            j.put("y1", (double) s.y1);
            j.put("x2", (double) s.x2);
            j.put("y2", (double) s.y2);
            j.put("d", s.delayMs);
            j.put("t", s.durationMs);
            a.put(j);
        }
        o.put("steps", a);
        return o;
    }

    public static Macro fromJson(JSONObject o) throws JSONException {
        Macro m = new Macro();
        m.id = o.getString("id");
        m.name = o.optString("name", "Macro");
        String p = o.optString("pkg", "");
        m.pkg = p.length() == 0 ? null : p;
        m.enabled = o.optBoolean("enabled", true);
        m.loops = o.optInt("loops", 1);
        m.gapMs = o.optInt("gap", 500);
        m.startDelaySec = o.optInt("start", 5);
        m.triggerEnabled = o.optBoolean("te", false);
        m.triggerX = (float) o.optDouble("tx", -1);
        m.triggerY = (float) o.optDouble("ty", -1);
        JSONArray a = o.optJSONArray("steps");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                Step s = new Step();
                s.x1 = (float) j.optDouble("x1", 0);
                s.y1 = (float) j.optDouble("y1", 0);
                s.x2 = (float) j.optDouble("x2", 0);
                s.y2 = (float) j.optDouble("y2", 0);
                s.delayMs = j.optLong("d", 300);
                s.durationMs = j.optLong("t", 60);
                m.steps.add(s);
            }
        }
        return m;
    }
}
