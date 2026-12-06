package com.example.greenwidgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TOGGLE) return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        if (id == -1) return
        val prefs = context.getSharedPreferences("widget_state", Context.MODE_PRIVATE)
        val key = "active_$id"
        prefs.edit().putBoolean(key, !prefs.getBoolean(key, false)).apply()
        GreenWidgetProvider.updateWidget(context, AppWidgetManager.getInstance(context), id)
    }
    companion object { const val ACTION_TOGGLE = "com.example.greenwidgets.TOGGLE_WIDGET" }
}
