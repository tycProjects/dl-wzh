package com.example.greenwidgets

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val message = TextView(this).apply {
            text = "GREEN WIDGET THEME\n\nДобавь виджет на главный экран.\nКнопка внутри виджета работает без открытия приложения."
            textSize = 18f
            setPadding(32, 48, 32, 32)
            setTextColor(android.graphics.Color.rgb(24, 48, 30))
            setBackgroundColor(android.graphics.Color.rgb(224, 242, 220))
        }
        setContentView(message)
    }
}
