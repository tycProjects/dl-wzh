package com.example.tictacgreen

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val info = TextView(this).apply {
            text = "TIC-TAC-TOE\n\nДобавь виджет на главный экран: зажми пустое место → Виджеты → Tic-Tac-Toe Green.\n\nИграй вдвоём на одном телефоне или против бота. Добавь второй виджет «Яйцо» — гладь его, иначе оно начнёт скучать и обижаться. Оба виджета работают прямо на рабочем столе."
            textSize = 17f
            setPadding(32, 48, 32, 32)
            setTextColor(android.graphics.Color.rgb(226, 242, 207))
            setBackgroundColor(android.graphics.Color.rgb(24, 49, 32))
        }
        setContentView(info)
    }
}
