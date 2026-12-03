package com.nocta.floating

import android.app.ActivityManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.Switch
import android.widget.TextView

/**
 * Gaya Nocta: hitam + satu aksen merah. Datar, tanpa blur/glow/gradasi.
 * Merah hanya untuk: item aktif, aksi utama, dan jawaban. Sisanya netral.
 * Radius: 6 (kontrol), 12 (panel). Mode hemat = tanpa animasi.
 */
object Fx {
    lateinit var app: Context
    fun init(c: Context) { app = c.applicationContext }

    private val prefs get() = app.getSharedPreferences("nocta", Context.MODE_PRIVATE)

    var low: Boolean
        get() = prefs.getBoolean("low", app.getSystemService(ActivityManager::class.java).isLowRamDevice)
        set(v) { prefs.edit().putBoolean("low", v).apply() }

    var bubbleOn: Boolean
        get() = prefs.getBoolean("bubble", true)
        set(v) { prefs.edit().putBoolean("bubble", v).apply() }

    fun getI(k: String, d: Int): Int = prefs.getInt(k, d)
    fun putI(k: String, v: Int) { prefs.edit().putInt(k, v).apply() }
    fun getB(k: String, d: Boolean): Boolean = prefs.getBoolean(k, d)
    fun putB(k: String, v: Boolean) { prefs.edit().putBoolean(k, v).apply() }
    fun getS(k: String, d: String = ""): String = prefs.getString(k, d) ?: d
    fun putS(k: String, v: String) { prefs.edit().putString(k, v).apply() }

    fun dp(v: Int): Int = (v * app.resources.displayMetrics.density).toInt()

    // Palet (kontras sudah dihitung): TEXT/MUTED di SURFACE >= 7:1, putih di RED 5.0:1, RED_TEXT di SURFACE 6.0:1
    val BG = Color.parseColor("#0B0B0C")
    val SURFACE = Color.parseColor("#151517")
    val SURFACE2 = Color.parseColor("#1E1E21")
    val LINE = Color.parseColor("#2E2E33")
    val EDGE = Color.parseColor("#75757E")      // batas kontrol input (>= 3:1)
    val TEXT = Color.parseColor("#F2F2F3")
    val MUTED = Color.parseColor("#A6A6AD")
    val RED = Color.parseColor("#D91F2B")
    val RED_TEXT = Color.parseColor("#FF5A63")
    val RED_DIM = Color.parseColor("#2A0D10")

    fun panelBg(radius: Int = 12): Drawable = GradientDrawable().apply {
        setColor(SURFACE); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), LINE)
    }

    fun fill(color: Int, radius: Int = 6, stroke: Int = 0): Drawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    fun tv(ctx: Context, s: String, size: Float = 14f, color: Int = TEXT, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        }

    /** Tombol utama: merah, teks putih. */
    fun primary(ctx: Context, label: String, onClick: () -> Unit): TextView = TextView(ctx).apply {
        text = label; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        minHeight = dp(44); setPadding(dp(16), dp(10), dp(16), dp(10))
        background = fill(RED)
        isClickable = true
        setOnClickListener { onClick() }
    }

    /** Tombol sekunder: permukaan gelap + garis. */
    fun secondary(ctx: Context, label: String, onClick: () -> Unit): TextView = TextView(ctx).apply {
        text = label; textSize = 14f; setTextColor(TEXT); gravity = Gravity.CENTER
        minHeight = dp(44); setPadding(dp(16), dp(10), dp(16), dp(10))
        background = fill(SURFACE2, 6, EDGE)
        isClickable = true
        setOnClickListener { onClick() }
    }

    fun icon(ctx: Context, res: Int, tint: Int = TEXT, sizeDp: Int = 22): ImageView = ImageView(ctx).apply {
        setImageResource(res); setColorFilter(tint)
        layoutParams = android.widget.LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }

    /** Tombol ikon 44dp (target sentuh). */
    fun iconButton(ctx: Context, res: Int, desc: String, tint: Int = TEXT, onClick: () -> Unit): ImageView =
        ImageView(ctx).apply {
            setImageResource(res); setColorFilter(tint); contentDescription = desc
            scaleType = ImageView.ScaleType.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = android.widget.LinearLayout.LayoutParams(dp(44), dp(44))
            isClickable = true
            setOnClickListener { onClick() }
        }

    /** Saklar bertema merah (Switch bawaan, aman dipakai di context service). */
    fun toggle(ctx: Context, checked: Boolean, onChange: (Boolean) -> Unit): Switch = Switch(ctx).apply {
        isChecked = checked
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, MUTED))
        trackTintList = ColorStateList(states, intArrayOf(RED, SURFACE2))
        setOnCheckedChangeListener { _, v -> onChange(v) }
    }

    fun round(v: View, radiusDp: Int) {
        v.clipToOutline = true
        v.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(radiusDp).toFloat())
            }
        }
    }

    fun appear(v: View) {
        if (low) return
        v.alpha = 0f
        v.animate().alpha(1f).setDuration(120).start()
    }
}
