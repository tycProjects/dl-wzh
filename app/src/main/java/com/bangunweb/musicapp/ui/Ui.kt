package com.bangunweb.musicapp.ui

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.bangunweb.musicapp.R

/** Helper tampilan bersama. Gaya light glass sesuai referensi. */
object Ui {

    fun dp(c: Context, v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), c.resources.displayMetrics).toInt()

    fun column(c: Context): LinearLayout = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }

    fun row(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
    }

    fun text(c: Context, s: String, sp: Float, bold: Boolean = false, color: Int = ContextCompat.getColor(c, R.color.ink)): TextView =
        TextView(c).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    fun matchWrap(c: Context, bottomDp: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(c, bottomDp)
        }

    fun card(c: Context, padDp: Int = 16): LinearLayout = column(c).apply {
        setBackgroundResource(R.drawable.bg_card_white)
        val p = dp(c, padDp)
        setPadding(p, p, p, p)
    }

    /** Animasi memantul saat tombol suka ditekan. */
    fun bounce(v: View) {
        v.animate().scaleX(1.3f).scaleY(1.3f).setDuration(120)
            .setInterpolator(OvershootInterpolator(1.3f))
            .withEndAction { v.animate().scaleX(1f).scaleY(1f).setDuration(180).start() }
            .start()
    }

    fun haptic(v: View) {
        v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun formatMs(ms: Long): String {
        if (ms <= 0) return "0:00"
        val total = ms / 1000
        val m = total / 60
        val s = total % 60
        return "%d:%02d".format(m, s)
    }

    fun formatHours(ms: Long): String = "%.1f jam".format(ms / 3_600_000.0)

    fun greeting(hour: Int): String = when (hour) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }
}
