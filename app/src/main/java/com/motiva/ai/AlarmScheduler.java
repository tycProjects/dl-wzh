package com.motiva.ai;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.util.Map;

public class AlarmScheduler {
    private static final String PREFS = "motiva_native_alarms";
    static void schedule(Context context, String id, String title, long when) {
        if (when <= System.currentTimeMillis()) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("alarm_" + id, title + "\n" + when).apply();
        setAlarm(context, id, title, when);
    }
    static void cancel(Context context, String id) {
        AlarmManager am = (AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction("com.motiva.ai.ALARM_" + id);
        PendingIntent pi = PendingIntent.getBroadcast(context, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("alarm_" + id).apply();
    }
    static void setAlarm(Context context, String id, String title, long when) {
        AlarmManager am = (AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction("com.motiva.ai.ALARM_" + id);
        intent.putExtra("id", id);
        intent.putExtra("title", title);
        PendingIntent pi = PendingIntent.getBroadcast(context, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, when, pi);
            }
        } catch (SecurityException ex) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }
    static void restore(Context context) {
        Map<String, ?> all = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            if (!entry.getKey().startsWith("alarm_") || !(entry.getValue() instanceof String)) continue;
            String[] parts = ((String)entry.getValue()).split("\n", 2);
            if (parts.length != 2) continue;
            try {
                String id = entry.getKey().substring(6);
                long when = Long.parseLong(parts[1]);
                if (when > System.currentTimeMillis()) setAlarm(context, id, parts[0], when);
                else context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(entry.getKey()).apply();
            } catch (Exception ignored) {}
        }
    }
}
