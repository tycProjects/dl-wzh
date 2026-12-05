package com.unplug.x.kervii.blocking;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

import com.unplug.x.kervii.notifications.Notif;
import com.unplug.x.kervii.ui.BlockActivity;
import com.unplug.x.kervii.ui.DelayActivity;

/** Starts the full-screen interception screens from the background service. */
public final class Launcher {

    private static void start(Context c, Intent i, String title, String text) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        boolean canBackgroundStart = Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(c);
        try { c.startActivity(i); } catch (Exception ignored) { }
        // Without the overlay permission Android may silently refuse a background start: add a full-screen notification.
        if (!canBackgroundStart) Notif.fullScreen(c, i, title, text);
    }

    public static void showBlock(Context c, String pkg) {
        Intent i = new Intent(c, BlockActivity.class).putExtra("pkg", pkg);
        start(c, i, "App blocked", "UNPLUG X is blocking this app.");
    }

    public static void showDelay(Context c, String pkg) {
        Intent i = new Intent(c, DelayActivity.class).putExtra("pkg", pkg);
        start(c, i, "Take a breath", "Pause before opening this app.");
    }

    public static void goHome(Context c) {
        Intent h = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(h); } catch (Exception ignored) { }
    }
}
