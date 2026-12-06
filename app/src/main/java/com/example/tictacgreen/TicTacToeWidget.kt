package com.example.tictacgreen

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class TicTacToeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { GameUi.update(context, manager, it) }
    }
}

object GameUi {
    fun update(context: Context, manager: AppWidgetManager, id: Int) {
        val p = context.getSharedPreferences("game_$id", Context.MODE_PRIVATE)
        val board = p.getString("board", ".........") ?: "........."
        val mode = p.getString("mode", "BOT") ?: "BOT"
        val turn = p.getString("turn", "X") ?: "X"
        val scoreX = p.getInt("sx", 0)
        val scoreO = p.getInt("so", 0)
        val draws = p.getInt("draws", 0)
        val winner = result(board)
        val status = when {
            winner == "X" -> if (mode == "BOT") "ТЫ ВЫИГРАЛ!" else "ПОБЕДА X!"
            winner == "O" -> if (mode == "BOT") "БОТ ВЫИГРАЛ" else "ПОБЕДА O!"
            winner == "D" -> "НИЧЬЯ"
            mode == "BOT" -> if (turn == "X") "ТЫ ХОДИШЬ · X" else "БОТ ДУМАЕТ · O"
            else -> "ХОДИТ $turn"
        }
        val views = RemoteViews(context.packageName, R.layout.widget_tictactoe)
        views.setTextViewText(R.id.mode_title, if (mode == "BOT") "ТЫ  ×  БОТ" else "ИГРА ВДВОЁМ")
        views.setTextViewText(R.id.score, "X $scoreX  ·  Н $draws  ·  O $scoreO")
        views.setTextViewText(R.id.status, status)
        views.setTextViewText(R.id.mode_button, if (mode == "BOT") "РЕЖИМ: БОТ" else "РЕЖИМ: 2 ИГРОКА")
        for (i in 0..8) {
            val viewId = cellId(i)
            val symbol = board[i].toString().replace(".", "·")
            views.setTextViewText(viewId, symbol)
            val color = when (board[i]) {
                'X' -> android.graphics.Color.rgb(184, 225, 148)
                'O' -> android.graphics.Color.rgb(235, 220, 166)
                else -> android.graphics.Color.rgb(94, 122, 94)
            }
            views.setTextColor(viewId, color)
            val intent = android.content.Intent(context, GameActionReceiver::class.java)
                .setAction(GameActionReceiver.CELL)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra("cell", i)
            val pi = android.app.PendingIntent.getBroadcast(context, id * 20 + i, intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(viewId, pi)
        }
        val modeIntent = android.content.Intent(context, GameActionReceiver::class.java)
            .setAction(GameActionReceiver.MODE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        views.setOnClickPendingIntent(R.id.mode_button, android.app.PendingIntent.getBroadcast(
            context, id * 20 + 10, modeIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE))
        val resetIntent = android.content.Intent(context, GameActionReceiver::class.java)
            .setAction(GameActionReceiver.RESET).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        views.setOnClickPendingIntent(R.id.reset_button, android.app.PendingIntent.getBroadcast(
            context, id * 20 + 11, resetIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE))
        manager.updateAppWidget(id, views)
    }

    fun cellId(i: Int) = when(i) {
        0 -> R.id.c0; 1 -> R.id.c1; 2 -> R.id.c2
        3 -> R.id.c3; 4 -> R.id.c4; 5 -> R.id.c5
        6 -> R.id.c6; 7 -> R.id.c7; else -> R.id.c8
    }

    fun result(b: String): String {
        val lines = listOf("012","345","678","036","147","258","048","246")
        for (line in lines) {
            val a=b[line[0].digitToInt()]
            if (a != '.' && a == b[line[1].digitToInt()] && a == b[line[2].digitToInt()]) return a.toString()
        }
        return if (!b.contains('.')) "D" else ""
    }
}
