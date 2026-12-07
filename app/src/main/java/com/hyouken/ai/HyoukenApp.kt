package com.hyouken.ai

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.hyouken.ai.data.Builds
import com.hyouken.ai.data.Session
import com.hyouken.ai.data.Store

class HyoukenApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Session.init()
        Builds.load()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("float", "Gelembung melayang", NotificationManager.IMPORTANCE_MIN)
        )
    }
}
