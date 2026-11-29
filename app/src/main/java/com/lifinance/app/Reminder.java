package com.lifinance.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Reminder extends BroadcastReceiver {
    private static final String CHANNEL = "contas";

    @Override
    public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) {
            schedule(c, prefs(c).getString("list", "[]"));
            return;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Contas a vencer",
                    NotificationManager.IMPORTANCE_DEFAULT));
            b = new Notification.Builder(c, CHANNEL);
        } else {
            b = new Notification.Builder(c);
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        b.setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(i.getStringExtra("title"))
                .setContentText(i.getStringExtra("text"))
                .setContentIntent(open)
                .setAutoCancel(true);
        nm.notify(i.getIntExtra("id", 0), b.build());
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("reminders", Context.MODE_PRIVATE);
    }

    private static PendingIntent pending(Context c, int id, Intent i) {
        return PendingIntent.getBroadcast(c, id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static synchronized void schedule(Context c, String json) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        try {
            JSONArray old = new JSONArray(prefs(c).getString("list", "[]"));
            for (int n = 0; n < old.length(); n++) {
                am.cancel(pending(c, n, new Intent(c, Reminder.class)));
            }
            JSONArray list = new JSONArray(json);
            prefs(c).edit().putString("list", json).apply();
            for (int n = 0; n < list.length(); n++) {
                JSONObject o = list.getJSONObject(n);
                long at = o.getLong("at");
                if (at <= System.currentTimeMillis()) continue;
                Intent i = new Intent(c, Reminder.class)
                        .putExtra("id", n)
                        .putExtra("title", o.getString("title"))
                        .putExtra("text", o.getString("text"));
                am.set(AlarmManager.RTC_WAKEUP, at, pending(c, n, i));
            }
        } catch (JSONException e) {
            prefs(c).edit().remove("list").apply();
        }
    }
}
