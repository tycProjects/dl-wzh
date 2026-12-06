package com.example.greenwidgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class GreenWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> updateWidget(context, manager, id) }
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            val prefs = context.getSharedPreferences("widget_state", Context.MODE_PRIVATE)
            val active = prefs.getBoolean("active_$id", false)
            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            views.setTextViewText(R.id.widget_status,
                if (active) "СОСТОЯНИЕ: ВКЛЮЧЕНО" else "СЕЙЧАС СВОБОДНО")
            views.setTextViewText(R.id.widget_action,
                if (active) "ВЫКЛЮЧИТЬ" else "ПЕРЕКЛЮЧИТЬ")
            val intent = android.content.Intent(context, WidgetActionReceiver::class.java)
                .setAction(WidgetActionReceiver.ACTION_TOGGLE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            val pending = android.app.PendingIntent.getBroadcast(
                context, id, intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_action, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
