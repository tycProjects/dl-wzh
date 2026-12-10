package com.nexora.vpn;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;

import com.nexora.vpn.util.NexoraLogger;

public class NexoraApplication extends Application {
    public static final String CHANNEL_TUNNEL_ID = "nexora_tunnel_status";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        NexoraLogger.log("NEXORA VPN V1.0 initialized (SDK " + Build.VERSION.SDK_INT + ")");
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_TUNNEL_ID,
                "NEXORA VPN Tunnel Status",
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription("Displays real-time VPN tunnel state and throughput");
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }
}
