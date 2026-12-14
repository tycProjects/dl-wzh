package com.deviceguard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class AutoCacheService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val job = object : Runnable {
        override fun run() {
            if (CacheCleaner.hasPermission(this@AutoCacheService)) {
                CacheCleaner.scanAndClear(this@AutoCacheService)
                handler.postDelayed(this, 30 * 60 * 1000L)
            } else {
                stopSelf()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(
                "dg_cache", "DEVICE GUARD cache", NotificationManager.IMPORTANCE_LOW
            ))
        }
        val n = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "dg_cache")
                .setContentTitle("DEVICE GUARD")
                .setContentText("Auto cache đang hoạt động")
                .setSmallIcon(android.R.drawable.stat_notify_sync).build()
        else
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("DEVICE GUARD")
                .setContentText("Auto cache đang hoạt động")
                .setSmallIcon(android.R.drawable.stat_notify_sync).build()
        startForeground(41, n)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handler.removeCallbacks(job)
        handler.post(job)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(job)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}