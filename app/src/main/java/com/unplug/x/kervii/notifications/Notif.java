package com.unplug.x.kervii.notifications;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.unplug.x.kervii.R;
import com.unplug.x.kervii.ui.MainActivity;

public final class Notif {
    public static final String CH_MON = "monitor", CH_ALERT = "alerts", CH_BLOCK = "block";
    public static final int ID_SERVICE = 1001, ID_FULLSCREEN = 1002;

    public static void channels(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CH_MON, "Monitoring", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(CH_ALERT, "Sessions & schedules", NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_BLOCK, "Blocking", NotificationManager.IMPORTANCE_HIGH));
    }

    private static PendingIntent open(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    public static Notification service(Context c, String text) {
        return new Notification.Builder(c, CH_MON)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("UNPLUG X")
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open(c))
                .build();
    }

    public static void updateService(Context c, String text) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(ID_SERVICE, service(c, text));
    }

    public static void alert(Context c, int id, String title, String text) {
        Notification n = new Notification.Builder(c, CH_ALERT)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(open(c))
                .build();
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id, n);
    }

    /** Fallback used only when the overlay permission is missing and Android may refuse a background activity start. */
    public static void fullScreen(Context c, Intent target, String title, String text) {
        PendingIntent pi = PendingIntent.getActivity(c, 7, target, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CH_BLOCK)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .build();
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(ID_FULLSCREEN, n);
    }
}
