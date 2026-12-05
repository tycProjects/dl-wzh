package com.unplug.x.kervii.permissions;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.provider.Settings;

public final class Perms {
    public static boolean usageAccess(Context c) {
        AppOpsManager a = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        int m;
        if (Build.VERSION.SDK_INT >= 29)
            m = a.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        else
            m = a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
        return m == AppOpsManager.MODE_ALLOWED;
    }

    public static boolean overlay(Context c) { return Settings.canDrawOverlays(c); }

    public static boolean notifications(Context c) {
        if (Build.VERSION.SDK_INT < 33) return true;
        return c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean exactAlarm(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms();
    }

    public static boolean batteryUnrestricted(Context c) {
        return ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(c.getPackageName());
    }

    private static void go(Context c, Intent i) {
        try {
            if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception e) {
            try {
                Intent f = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.getPackageName()));
                f.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(f);
            } catch (Exception ignored) { }
        }
    }

    public static void openUsageAccess(Context c) {
        go(c, new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + c.getPackageName())));
    }

    public static void openOverlay(Context c) {
        go(c, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.getPackageName())));
    }

    public static void openExactAlarm(Context c) {
        if (Build.VERSION.SDK_INT >= 31)
            go(c, new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.getPackageName())));
    }

    public static void openBattery(Context c) {
        go(c, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
    }

    public static void requestNotifications(Activity a) {
        if (Build.VERSION.SDK_INT >= 33 && !notifications(a))
            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 11);
    }
}
