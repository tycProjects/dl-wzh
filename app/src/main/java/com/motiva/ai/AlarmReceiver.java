package com.motiva.ai;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "motiva_reminders";
    @Override public void onReceive(Context context, Intent intent) {
        String id = intent.getStringExtra("id");
        String title = intent.getStringExtra("title");
        if (id == null) id = "reminder";
        if (title == null) title = "তোমার কাজের সময় হয়েছে";
        show(context, id.hashCode(), "MOTIVA AI — কাজের সময় হয়েছে", title);
        context.getSharedPreferences("motiva_native_alarms", Context.MODE_PRIVATE)
            .edit().remove("alarm_" + id).apply();
    }
    public static void show(Context context, int notificationId, String title, String body) {
        NotificationManager nm = (NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        Intent open = new Intent(context, MainActivity.class);
        PendingIntent content = PendingIntent.getActivity(context, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, CHANNEL_ID)
            : new Notification.Builder(context);
        Notification n = builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true).setContentIntent(content).setPriority(Notification.PRIORITY_HIGH).build();
        try { nm.notify(notificationId, n); } catch (SecurityException ignored) {}
    }
}
