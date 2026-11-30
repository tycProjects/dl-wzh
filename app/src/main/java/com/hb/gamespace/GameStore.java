package com.hb.gamespace;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Stores the user's game list and simple launch statistics. */
public final class GameStore {

    public static class App {
        public String pkg;
        public String label;
    }

    private GameStore() {
    }

    public static boolean isInstalled(Context c, String pkg) {
        return pkg != null && c.getPackageManager().getLaunchIntentForPackage(pkg) != null;
    }

    public static List<String> getGames(Context c) {
        String raw = Prefs.get(c).getString(Prefs.K_GAMES, "");
        List<String> out = new ArrayList<String>();
        if (raw.length() == 0) return out;
        String[] parts = raw.split(",");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if (p.length() > 0 && !out.contains(p) && isInstalled(c, p)) out.add(p);
        }
        return out;
    }

    public static void saveGames(Context c, List<String> games) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < games.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(games.get(i));
        }
        Prefs.get(c).edit().putString(Prefs.K_GAMES, sb.toString()).apply();
    }

    public static void addGame(Context c, String pkg) {
        List<String> g = getGames(c);
        if (!g.contains(pkg)) {
            g.add(pkg);
            saveGames(c, g);
        }
    }

    public static void removeGame(Context c, String pkg) {
        List<String> g = getGames(c);
        g.remove(pkg);
        saveGames(c, g);
    }

    public static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    /** Apps Android itself marks as games (where the system permits us to see them). */
    @SuppressWarnings("deprecation")
    public static List<String> detectGames(Context c) {
        List<String> out = new ArrayList<String>();
        PackageManager pm = c.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        for (int i = 0; i < list.size(); i++) {
            ApplicationInfo ai = list.get(i).activityInfo.applicationInfo;
            if (ai.packageName.equals(c.getPackageName())) continue;
            boolean game = (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
            if (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME) game = true;
            if (game && !out.contains(ai.packageName)) out.add(ai.packageName);
        }
        return out;
    }

    /** Adds detected games to the list. Returns how many were new. */
    public static int scanAndAdd(Context c) {
        List<String> have = getGames(c);
        int added = 0;
        List<String> found = detectGames(c);
        for (int i = 0; i < found.size(); i++) {
            if (!have.contains(found.get(i))) {
                have.add(found.get(i));
                added++;
            }
        }
        saveGames(c, have);
        Prefs.get(c).edit().putBoolean(Prefs.K_SCANNED, true).apply();
        return added;
    }

    /** Every launchable app, sorted by name, for the manual "Add game" picker. */
    public static List<App> launchableApps(final Context c) {
        List<App> out = new ArrayList<App>();
        PackageManager pm = c.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        List<String> seen = new ArrayList<String>();
        for (int i = 0; i < list.size(); i++) {
            String pkg = list.get(i).activityInfo.packageName;
            if (pkg.equals(c.getPackageName()) || seen.contains(pkg)) continue;
            seen.add(pkg);
            App a = new App();
            a.pkg = pkg;
            a.label = list.get(i).loadLabel(pm).toString();
            out.add(a);
        }
        Collections.sort(out, new Comparator<App>() {
            @Override
            public int compare(App x, App y) {
                return x.label.compareToIgnoreCase(y.label);
            }
        });
        return out;
    }

    // ---------- launching + statistics ----------

    /** Used by the app's own screens: shows an admin ad first when there is one, then launches the game. */
    public static boolean launchWithAd(Activity a, String pkg) {
        Intent ad = AdManager.buildIntent(a, "before_game", null, pkg);
        if (ad != null) {
            a.startActivity(ad);
            return true;
        }
        return launch(a, pkg);
    }

    public static boolean launch(Context c, String pkg) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        SharedPreferences p = Prefs.get(c);
        p.edit()
                .putInt("cnt_" + pkg, p.getInt("cnt_" + pkg, 0) + 1)
                .putLong("last_" + pkg, System.currentTimeMillis())
                .apply();
        OverlayService.onGameLaunched(c, pkg);
        c.startActivity(i);
        return true;
    }

    public static int getLaunchCount(Context c, String pkg) {
        return Prefs.get(c).getInt("cnt_" + pkg, 0);
    }

    public static long getLastPlayed(Context c, String pkg) {
        return Prefs.get(c).getLong("last_" + pkg, 0L);
    }

    public static int totalLaunches(Context c) {
        List<String> g = getGames(c);
        int sum = 0;
        for (int i = 0; i < g.size(); i++) sum += getLaunchCount(c, g.get(i));
        return sum;
    }

    public static List<String> recent(final Context c, int limit) {
        List<String> played = new ArrayList<String>();
        List<String> g = getGames(c);
        for (int i = 0; i < g.size(); i++) {
            if (getLastPlayed(c, g.get(i)) > 0) played.add(g.get(i));
        }
        Collections.sort(played, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                long la = getLastPlayed(c, a);
                long lb = getLastPlayed(c, b);
                return la < lb ? 1 : (la > lb ? -1 : 0);
            }
        });
        if (played.size() > limit) return new ArrayList<String>(played.subList(0, limit));
        return played;
    }

    public static void resetStats(Context c) {
        SharedPreferences p = Prefs.get(c);
        SharedPreferences.Editor e = p.edit();
        Set<String> keys = p.getAll().keySet();
        for (String k : keys) {
            if (k.startsWith("cnt_") || k.startsWith("last_")) e.remove(k);
        }
        e.remove(Prefs.K_MODE_TOTAL).remove(Prefs.K_MODE_SESSIONS);
        e.apply();
    }
}
