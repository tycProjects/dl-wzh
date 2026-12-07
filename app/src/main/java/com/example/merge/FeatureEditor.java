package com.example.merge;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Map;

/** Supplies the display-only feature catalogue used by the HTML interface. */
public class FeatureEditor {
    public static Map<String, String[]> getGroups() {
        Map<String, String[]> groups = new LinkedHashMap<String, String[]>();
        groups.put("GAMEPLAY", new String[] {"Alley-Oop", "Self Alley-Oop", "Dunk Animations"});
        groups.put("COURT & REPLAY", new String[] {"Court Director", "Replay Camera", "Instant Replay"});
        groups.put("PLAYER & CONTENT", new String[] {"Jersey Options", "Bench Presentation"});
        groups.put("PERFORMANCE", new String[] {"60 FPS", "90 FPS", "120 FPS"});
        return groups;
    }
}
