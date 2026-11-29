package com.tradepilot.ai

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class TradePilotApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Paper.init(this)
        AppCompatDelegate.setDefaultNightMode(
            if (Paper.prefs.darkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        Notifier.createChannel(this)
        Market.start()
        TradingBot.init()
    }
}
