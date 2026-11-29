package com.vexora.chat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class CallService extends Service {
    public static final String CALL_CHANNEL_ID = "vexora_calls_channel";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CALL_CHANNEL_ID,
                "Panggilan Aktif VEXORA",
                NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }

        Notification notif = new NotificationCompat.Builder(this, CALL_CHANNEL_ID)
            .setContentTitle("VEXORA CHAT")
            .setContentText("Sesi panggilan real-time sedang berlangsung")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .build();

        startForeground(2001, notif);
        return START_NOT_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
