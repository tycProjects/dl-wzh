package com.anzas.vibramusic

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.RemoteViews

class VibraWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id, MediaPlaybackService.lastSnapshot)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) updateAll(context, MediaPlaybackService.lastSnapshot)
    }

    companion object {
        private const val ACTION_REFRESH = "com.anzas.vibramusic.widget.REFRESH"

        fun updateAll(context: Context, snapshot: Map<String, Any>) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, VibraWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) updateWidget(context, manager, id, snapshot)
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int, snapshot: Map<String, Any>) {
            val views = RemoteViews(context.packageName, R.layout.vibra_widget)
            val track = snapshot["track"] as? Map<*, *>
            val title = track?.get("title")?.toString()?.ifBlank { "Vibra Music" } ?: "Vibra Music"
            val artist = track?.get("artist")?.toString()?.ifBlank { "Local Music" } ?: "Local Music"
            val playing = snapshot["playing"] == true
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setTextViewText(R.id.widget_state, if (playing) "PLAYING" else "PAUSED")
            val positionMs = (snapshot["positionMs"] as? Number)?.toLong() ?: 0L
            val durationMs = (snapshot["durationMs"] as? Number)?.toLong() ?: 0L
            val widgetProgress = if (durationMs > 0L) ((positionMs.coerceIn(0L, durationMs) * 1000L) / durationMs).toInt() else 0
            views.setProgressBar(R.id.widget_progress, 1000, widgetProgress, durationMs <= 0L)
            val artwork = MediaPlaybackService.artworkSnapshot
            if (artwork != null) views.setImageViewBitmap(R.id.widget_artwork, artwork)
            else views.setImageViewResource(R.id.widget_artwork, R.mipmap.ic_launcher)
            views.setImageViewResource(R.id.widget_play_pause, if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)

            fun servicePending(action: String, code: Int): PendingIntent = PendingIntent.getService(
                context,
                code,
                Intent(context, MediaPlaybackService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_previous, servicePending(MediaPlaybackService.ACTION_PREVIOUS, 501))
            views.setOnClickPendingIntent(R.id.widget_play_pause, servicePending(MediaPlaybackService.ACTION_TOGGLE, 502))
            views.setOnClickPendingIntent(R.id.widget_next, servicePending(MediaPlaybackService.ACTION_NEXT, 503))
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    504,
                    Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            manager.updateAppWidget(id, views)
        }
    }
}
