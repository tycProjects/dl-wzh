package com.hb.gamespace;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;

/**
 * Optional Shizuku bridge. Shizuku lets HB GAME SPACE run a few shell commands with ADB privilege
 * (grant its own permissions, change display size). Nothing else in the app depends on it.
 */
public final class ShizukuHelper {

    public static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    public static final String URL_DOWNLOAD = "https://shizuku.rikka.app/download/";
    public static final String URL_GUIDE = "https://shizuku.rikka.app/guide/setup/";

    public static final class Result {
        public int code;
        public String out = "";
        public String err = "";
    }

    public interface ActivationCallback {
        void onDone(String log, boolean overlayOk);
    }

    private ShizukuHelper() {
    }

    public static boolean isInstalled(Context c) {
        try {
            c.getPackageManager().getPackageInfo(SHIZUKU_PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static boolean isRunning() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasPermission() {
        try {
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isReady() {
        return isRunning() && hasPermission();
    }

    public static void requestPermission(int code) {
        try {
            Shizuku.requestPermission(code);
        } catch (Throwable ignored) {
            // binder not alive yet
        }
    }

    public static boolean openShizukuApp(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(SHIZUKU_PKG);
        if (i == null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
        return true;
    }

    public static void openUrl(Context c, String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception ignored) {
            // no browser
        }
    }

    // ------------------------------------------------------------------ shell

    private static String readAll(InputStream in) throws IOException {
        BufferedReader br = new BufferedReader(new InputStreamReader(in));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line).append('\n');
        return sb.toString();
    }

    /**
     * Runs a shell command through Shizuku (blocking: call it from a background thread).
     * Newer Shizuku API versions hide newProcess, so it is called by reflection.
     */
    public static Result exec(String cmd) throws Exception {
        Class<?> k = Class.forName("rikka.shizuku.Shizuku");
        Method m = k.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
        Result r = new Result();
        r.out = readAll(p.getInputStream());
        r.err = readAll(p.getErrorStream());
        r.code = p.waitFor();
        return r;
    }

    private static String step(Context c, String name, String cmd, StringBuilder log) {
        try {
            Result r = exec(cmd);
            if (r.code == 0) {
                log.append("✔ ").append(name).append('\n');
                return null;
            }
            String why = (r.err.length() > 0 ? r.err : r.out).trim();
            if (why.length() > 90) why = why.substring(0, 90);
            log.append("✖ ").append(name).append(": ").append(why).append('\n');
            return why;
        } catch (Exception e) {
            log.append("✖ ").append(name).append(": ").append(e.getMessage()).append('\n');
            return String.valueOf(e.getMessage());
        }
    }

    /** Grants the app its own permissions with ADB privilege, then switches the macro service on. */
    public static void activate(final Context ctx, final ActivationCallback cb) {
        final Context c = ctx.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                String pkg = c.getPackageName();
                StringBuilder log = new StringBuilder();
                boolean overlayOk = step(c, "Overlay permission", "appops set " + pkg + " SYSTEM_ALERT_WINDOW allow", log) == null;
                step(c, "Usage access", "appops set " + pkg + " GET_USAGE_STATS allow", log);
                step(c, "Brightness control", "appops set " + pkg + " WRITE_SETTINGS allow", log);
                step(c, "Run in background", "appops set " + pkg + " RUN_IN_BACKGROUND allow", log);
                step(c, "Battery optimisation off", "dumpsys deviceidle whitelist +" + pkg, log);
                step(c, "Do Not Disturb access", "cmd notification allow_dnd " + pkg, log);
                step(c, "Notifications", "pm grant " + pkg + " android.permission.POST_NOTIFICATIONS", log);
                boolean secure = step(c, "Secure settings", "pm grant " + pkg + " android.permission.WRITE_SECURE_SETTINGS", log) == null;
                if (secure) {
                    boolean acc = enableAccessibility(c);
                    log.append(acc ? "✔ " : "✖ ").append("Macro accessibility service\n");
                }
                if (overlayOk) Prefs.get(c).edit().putBoolean(Prefs.K_ACTIVATED, true).apply();
                final String text = log.toString();
                final boolean ok = overlayOk;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onDone(text, ok);
                    }
                });
            }
        }).start();
    }

    private static boolean enableAccessibility(Context c) {
        try {
            ContentResolver cr = c.getContentResolver();
            String me = new ComponentName(c, MacroAccessibilityService.class).flattenToString();
            String cur = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (cur == null) cur = "";
            if (!cur.contains(me)) {
                String next = cur.length() == 0 ? me : cur + ":" + me;
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, next);
            }
            Settings.Secure.putString(cr, "accessibility_enabled", "1");
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    /** Puts the display size back to normal (safe to call any time). */
    public static void resetResolutionAsync(final Context ctx) {
        final Context c = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    exec("wm size reset");
                    Prefs.get(c).edit().putBoolean(Prefs.K_RES_CHANGED, false).apply();
                } catch (Exception ignored) {
                    // Shizuku not running; user can reset from Shizuku screen later
                }
            }
        }).start();
    }
}
