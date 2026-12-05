package com.unplug.x.kervii.usage;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import com.unplug.x.kervii.core.Util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Launchable installed apps (visible through the manifest <queries> declaration). */
public final class Apps {
    private static List<String> cache;
    private static final Map<String, Drawable> icons = new HashMap<>();

    public static synchronized List<String> launchable(final Context c) {
        if (cache == null) refresh(c);
        return cache;
    }

    public static synchronized void refresh(final Context c) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Set<String> s = new HashSet<>();
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(i, 0)) {
            String p = r.activityInfo.packageName;
            if (!Util.isExcluded(c, p)) s.add(p);
        }
        List<String> l = new ArrayList<>(s);
        Collections.sort(l, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                return Util.label(c, a).compareToIgnoreCase(Util.label(c, b));
            }
        });
        cache = l;
    }

    public static synchronized Drawable icon(Context c, String pkg) {
        Drawable d = icons.get(pkg);
        if (d == null) {
            try { d = c.getPackageManager().getApplicationIcon(pkg); } catch (Exception e) { d = null; }
            if (d != null) icons.put(pkg, d);
        }
        return d;
    }
}
