package com.tournament.user

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.tournament.user.data.Session

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Tournament alerts", NotificationManager.IMPORTANCE_HIGH)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }
    companion object { const val CHANNEL = "tournament_alerts" }
}
