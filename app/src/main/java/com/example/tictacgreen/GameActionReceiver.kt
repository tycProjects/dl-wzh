package com.example.tictacgreen

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class GameActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        if (id < 0) return
        val p = context.getSharedPreferences("game_$id", Context.MODE_PRIVATE)
        var board = p.getString("board", ".........") ?: "........."
        var mode = p.getString("mode", "BOT") ?: "BOT"
        var turn = p.getString("turn", "X") ?: "X"
        when (intent.action) {
            MODE -> {
                mode = if (mode == "BOT") "TWO" else "BOT"
                p.edit().putString("mode", mode).apply()
                newRound(p)
            }
            RESET -> newRound(p)
            CELL -> {
                val cell = intent.getIntExtra("cell", -1)
                if (cell !in 0..8 || board[cell] != '.' || TicTacToeWidgetResult(board).isNotEmpty()) return
                val chars = board.toCharArray()
                chars[cell] = turn[0]
                board = String(chars)
                var outcome = TicTacToeWidgetResult(board)
                if (outcome.isEmpty()) {
                    if (mode == "BOT") {
                        val move = bestMove(board)
                        if (move >= 0) {
                            val next = board.toCharArray()
                            next[move] = 'O'
                            board = String(next)
                        }
                        turn = "X"
                        outcome = TicTacToeWidgetResult(board)
                    } else {
                        turn = if (turn == "X") "O" else "X"
                    }
                }
                if (outcome.isNotEmpty()) {
                    when (outcome) {
                        "X" -> p.edit().putInt("sx", p.getInt("sx",0)+1).apply()
                        "O" -> p.edit().putInt("so", p.getInt("so",0)+1).apply()
                        "D" -> p.edit().putInt("draws", p.getInt("draws",0)+1).apply()
                    }
                }
                p.edit().putString("board", board).putString("turn", turn).apply()
            }
        }
        GameUi.update(context, AppWidgetManager.getInstance(context), id)
    }

    private fun newRound(p: android.content.SharedPreferences) {
        p.edit().putString("board", ".........").putString("turn", "X").apply()
    }

    private fun TicTacToeWidgetResult(board: String) = GameUi.result(board)

    private fun bestMove(board: String): Int {
        var bestScore = -100
        var best = -1
        for (i in 0..8) if (board[i] == '.') {
            val b = board.toCharArray(); b[i] = 'O'
            val score = minimax(String(b), false, 0)
            if (score > bestScore) { bestScore = score; best = i }
        }
        return best
    }

    private fun minimax(board: String, isBot: Boolean, depth: Int): Int {
        return when (GameUi.result(board)) {
            "O" -> 10 - depth
            "X" -> depth - 10
            "D" -> 0
            else -> {
                if (isBot) {
                    var best = -100
                    for (i in 0..8) if (board[i] == '.') {
                        val b=board.toCharArray(); b[i]='O'
                        best = maxOf(best, minimax(String(b), false, depth+1))
                    }
                    best
                } else {
                    var best = 100
                    for (i in 0..8) if (board[i] == '.') {
                        val b=board.toCharArray(); b[i]='X'
                        best = minOf(best, minimax(String(b), true, depth+1))
                    }
                    best
                }
            }
        }
    }

    companion object {
        const val CELL = "com.example.tictacgreen.CELL"
        const val MODE = "com.example.tictacgreen.MODE"
        const val RESET = "com.example.tictacgreen.RESET"
    }
}
