package com.example.tictacgreen

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Random

class FlipWaterWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { FlipWaterUi.update(context, manager, it) }
    }
}

object FlipWaterUi {
    private val idleLines = listOf(
        "БУТЫЛКА, НЕ ПОДВЕДИ",
        "СЕЙЧАС БУДЕТ ИСТОРИЯ",
        "ПОЛ — НЕ ВАРИАНТ",
        "ВЕРЮ В ТЕБЯ. ПОЧТИ.",
        "НЕ ПОЗОРЬ НАС"
    )

    fun update(context: Context, manager: AppWidgetManager, id: Int,
               result: String? = null, bottleRotation: Int = 0) {
        val prefs = context.getSharedPreferences("flip_water_$id", Context.MODE_PRIVATE)
        val score = prefs.getInt("score", 0)
        val attempts = prefs.getInt("attempts", 0)
        val phrase = result ?: idleLines[Random().nextInt(idleLines.size)]
        val views = RemoteViews(context.packageName, R.layout.widget_flip_water)
        views.setTextViewText(R.id.flip_phrase, phrase)
        views.setImageViewResource(R.id.flip_bottle, R.drawable.flip_bottle)
        views.setFloat(R.id.flip_bottle, "setRotation", bottleRotation.toFloat())
        val record = prefs.getInt("record", 0)
        views.setTextViewText(R.id.flip_score, "СЕРИЯ $score • РЕКОРД $record")
        views.setTextViewText(R.id.flip_attempts, "ПОПЫТКИ: $attempts")

        val flipIntent = Intent(context, FlipWaterReceiver::class.java)
            .setAction(FlipWaterReceiver.ACTION_FLIP)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        val flipPending = PendingIntent.getBroadcast(
            context, id + 9000, flipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.flip_button, flipPending)
        manager.updateAppWidget(id, views)
    }
}

class FlipWaterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FLIP) return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        if (id < 0) return

        val prefs = context.getSharedPreferences("flip_water_$id", Context.MODE_PRIVATE)
        val attempts = prefs.getInt("attempts", 0) + 1
        val success = Random().nextInt(100) < 35 // 35% chance to land upright
        val score = if (success) prefs.getInt("score", 0) + 1 else 0
        val record = maxOf(prefs.getInt("record", 0), score)
        val phrase: String
        val rotation: Int
        if (success) {
            phrase = listOf(
                "ЭТО БЫЛО ЛЕГЕН...ДАРНО!",
                "БУТЫЛКА: Я ПРОФИ.",
                "ЧИСТО НА ВЕЗЕНИИ!",
                "НАС СНИМАЮТ? ЭТО ВИРУСНО!",
                "СТОИТ! Я НЕ ВЕРЮ!"
            ).random()
            rotation = 0
        } else {
            phrase = listOf(
                "ОНА ВЫБРАЛА СВОБОДУ.",
                "ПОЛУ ПОНРАВИЛОСЬ.",
                "ПОЧТИ. НО НЕТ.",
                "БУТЫЛКА СКАЗАЛА: НЕТ.",
                "МИНУС РЕПУТАЦИЯ.",
                "ГРАВИТАЦИЯ ПОБЕДИЛА."
            ).random()
            rotation = if (Random().nextBoolean()) 90 else 180
        }
        prefs.edit().putInt("attempts", attempts).putInt("score", score).putInt("record", record).apply()
        FlipWaterUi.update(context, AppWidgetManager.getInstance(context), id, phrase, rotation)
    }

    companion object { const val ACTION_FLIP = "com.example.tictacgreen.FLIP_WATER" }
}
