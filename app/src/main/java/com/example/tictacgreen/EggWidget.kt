package com.example.tictacgreen

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews

class EggWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { EggUi.update(context, manager, it) }
    }
}

object EggUi {
    fun update(context: Context, manager: AppWidgetManager, id: Int) {
        val prefs = context.getSharedPreferences("egg_$id", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!prefs.contains("last_touch")) {
            prefs.edit().putLong("last_touch", now).apply()
        }
        val last = prefs.getLong("last_touch", now)
        val elapsed = (now - last).coerceAtLeast(0L)
        val minutes = elapsed / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L

        val headline: String
        val subtitle: String
        val mouth: String
        when {
            minutes < 2 -> {
                headline = "НЕ ПРОШЛО И МИНУТЫ..."
                subtitle = "МЫ ОБЩАЕМСЯ, КЛАСС."
                mouth = "⌣"
            }
            minutes < 60 -> {
                headline = "ТЫ ДАВНО НЕ ЗАХОДИЛ"
                subtitle = "ПОГЛАДЬ МЕНЯ, Я СКУЧАЮ."
                mouth = "﹏"
            }
            hours < 24 -> {
                headline = "ТЫ МЕНЯ НЕ ТРОГАЛ"
                subtitle = "НУ И ЛАДНО..."
                mouth = "︵"
            }
            else -> {
                headline = "КТО ТЫ? Я ТЕБЯ НЕ ЗНАЮ."
                subtitle = "Я ОБИДЕЛСЯ."
                mouth = "﹀"
            }
        }

        val views = RemoteViews(context.packageName, R.layout.widget_egg)
        views.setTextViewText(R.id.egg_headline, headline)
        views.setTextViewText(R.id.egg_subtitle, subtitle)
        views.setTextViewText(R.id.egg_mouth, mouth)
        val base = SystemClock.elapsedRealtime() - elapsed
        views.setChronometer(R.id.egg_timer, base, "%s", true)

        val tap = Intent(context, EggTouchReceiver::class.java)
            .setAction(EggTouchReceiver.TOUCH)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        val pi = PendingIntent.getBroadcast(
            context, id + 5000, tap,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.egg_root, pi)
        manager.updateAppWidget(id, views)
    }
}

class EggTouchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TOUCH) return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        if (id < 0) return
        context.getSharedPreferences("egg_$id", Context.MODE_PRIVATE)
            .edit().putLong("last_touch", System.currentTimeMillis()).apply()
        EggUi.update(context, AppWidgetManager.getInstance(context), id)
    }
    companion object { const val TOUCH = "com.example.tictacgreen.EGG_TOUCH" }
}
