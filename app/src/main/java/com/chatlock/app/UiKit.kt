package com.chatlock.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.TextView

object UiKit {
    const val GREEN = 0xFF00E676.toInt()
    const val BG = 0xFF04120A.toInt()
    const val CARD = 0xFF0B2316.toInt()

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun bg(c: Context, color: Int, stroke: Int = GREEN) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(c, 16).toFloat(); setStroke(dp(c, 1), stroke)
    }

    fun text(c: Context, s: String, size: Float = 14f, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(c).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    fun button(c: Context, s: String, filled: Boolean = true) = Button(c).apply {
        text = s; isAllCaps = false; textSize = 16f; gravity = Gravity.CENTER
        setTextColor(if (filled) Color.BLACK else Color.WHITE)
        background = bg(c, if (filled) GREEN else CARD)
    }

    fun input(c: Context, hint: String) = EditText(c).apply {
        this.hint = hint; setHintTextColor(0xFF7FA58D.toInt()); setTextColor(Color.WHITE)
        background = bg(c, CARD); setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
    }
}
