package com.nexora.vpn;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;

public class NexoraApp extends Application {
    public static final String CHANNEL_ID_VPN = "nexora_vpn_tunnel";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID_VPN,
                    "NEXORA VPN Tunnel Status",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Displays active VPN tunnel connection state and telemetry.");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}
