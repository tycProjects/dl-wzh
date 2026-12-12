package com.typhai.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.view.ContextThemeWrapper
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

/** Плавающий персонаж, облачко с репликами и панель управления. Все окна — TYPE_ACCESSIBILITY_OVERLAY. */
class Overlay(private val svc: TyphService) {
    private val ctx = ContextThemeWrapper(svc, android.R.style.Theme_DeviceDefault)
    private val wm = svc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = svc.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()
    private val screenW get() = svc.resources.displayMetrics.widthPixels

    private val TYPE = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    private val NOT_TOUCHABLE = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

    private lateinit var sprite: ImageView
    private lateinit var spriteLp: WindowManager.LayoutParams
    private lateinit var bubble: LinearLayout
    private lateinit var bubbleLp: WindowManager.LayoutParams
    private lateinit var bubbleText: TextView
    private lateinit var panel: LinearLayout
    private lateinit var panelLp: WindowManager.LayoutParams
    private lateinit var input: EditText
    private lateinit var speakBtn: Button

    private var spriteAdded = false
    private var bubbleShown = false
    private var panelShown = false
    private var busy = false
    private var bob: ObjectAnimator? = null

    private fun round(fill: Int, stroke: Int, r: Int = 12) = GradientDrawable().apply {
        setColor(fill); setStroke(dp(1), stroke); cornerRadius = dp(r).toFloat()
    }

    private fun btn(label: String, onClick: () -> Unit) = Button(ctx).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        minHeight = 0
        minimumHeight = dp(40)
        setTextColor(0xFFE8FFFD.toInt())
        background = round(0xFF0F4147.toInt(), 0xFF50F5EC.toInt(), 10)
        setOnClickListener { onClick() }
    }

    private fun row(vararg b: Button) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        b.forEachIndexed { i, v ->
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.topMargin = dp(6)
            if (i > 0) lp.leftMargin = dp(6)
            addView(v, lp)
        }
    }

    // ---------- построение ----------

    fun show() = svc.main.post {
        if (spriteAdded) return@post
        buildSprite(); buildBubble(); buildPanel()
        wm.addView(sprite, spriteLp)
        spriteAdded = true
    }

    private fun buildSprite() {
        sprite = ImageView(ctx).apply {
            setImageResource(R.drawable.typh)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val size = dp(92)
        spriteLp = WindowManager.LayoutParams(
            size, size, TYPE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - size - dp(8)
            y = dp(220)
        }
        bob = ObjectAnimator.ofFloat(sprite, "translationY", 0f, -dp(4).toFloat()).apply {
            duration = 700
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
        sprite.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = spriteLp.x; oy = spriteLp.y; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - sx; val dy = e.rawY - sy
                        if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                        if (moved) {
                            spriteLp.x = ox + dx.toInt(); spriteLp.y = oy + dy.toInt()
                            wm.updateViewLayout(sprite, spriteLp)
                        }
                    }
                    MotionEvent.ACTION_UP -> if (!moved) togglePanel()
                }
                return true
            }
        })
    }

    private fun buildBubble() {
        bubbleText = TextView(ctx).apply {
            setTextColor(0xFFFFFFFF.toInt()); textSize = 14f; maxLines = 10
        }
        val stop = btn("⏹ Стоп") { svc.stopAll() }
        val close = btn("✕ Закрыть") { hideBubble() }
        bubble = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = round(0xEE0C2B30.toInt(), 0xFF50F5EC.toInt(), 14)
            addView(bubbleText)
            addView(row(stop, close))
        }
        bubbleLp = WindowManager.LayoutParams(
            screenW - dp(24), WindowManager.LayoutParams.WRAP_CONTENT, TYPE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(36) }
    }

    private fun buildPanel() {
        val title = TextView(ctx).apply {
            text = "TYPH AI · AGENT"; textSize = 12f; setTextColor(0xFF9FE8E3.toInt())
        }
        input = EditText(ctx).apply {
            hint = "Что сделать? Например: нарисуй кота"
            setHintTextColor(0xFF7FA9A8.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 3
            background = round(0xFF07181C.toInt(), 0xFF2D8F90.toInt(), 8)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        speakBtn = btn("") { svc.toggleSpeak(); refreshSpeakLabel() }
        refreshSpeakLabel()
        panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = round(0xF20C2B30.toInt(), 0xFF50F5EC.toInt(), 16)
            addView(title)
            addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
            addView(row(
                btn("▶ Выполнить") {
                    val t = input.text.toString().trim()
                    if (t.isEmpty()) say("Напиши, что сделать ✦")
                    else { input.setText(""); hidePanel(); svc.runGoal(t) }
                },
                btn("🎤 Голос") { hidePanel(); svc.listen() }
            ))
            addView(row(btn("👁 Что на экране") { hidePanel(); svc.describe() }, speakBtn))
            addView(row(btn("⏹ Стоп") { svc.stopAll() }, btn("✕ Убрать") { svc.removeSelf() }))
        }
        panelLp = WindowManager.LayoutParams(
            screenW - dp(24), WindowManager.LayoutParams.WRAP_CONTENT, TYPE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(36)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        }
    }

    private fun refreshSpeakLabel() {
        speakBtn.text = if (svc.speak) "🔊 Озвучка: вкл" else "🔇 Озвучка: выкл"
    }

    // ---------- публичные операции (любой поток) ----------

    fun say(text: String) = svc.main.post {
        if (!spriteAdded) return@post
        bubbleText.text = text
        if (panelShown) hidePanelNow()
        if (!bubbleShown) { wm.addView(bubble, bubbleLp); bubbleShown = true }
    }

    fun hideBubble() = svc.main.post { hideBubbleNow() }

    fun togglePanel() = svc.main.post {
        if (busy) return@post
        if (panelShown) hidePanelNow() else {
            hideBubbleNow()
            refreshSpeakLabel()
            wm.addView(panel, panelLp); panelShown = true
        }
    }

    fun hidePanel() = svc.main.post { hidePanelNow() }

    fun setBusy(b: Boolean) = svc.main.post {
        busy = b
        if (!spriteAdded) return@post
        if (b) { spriteLp.flags = spriteLp.flags or NOT_TOUCHABLE; hidePanelNow() }
        else spriteLp.flags = spriteLp.flags and NOT_TOUCHABLE.inv()
        wm.updateViewLayout(sprite, spriteLp)
    }

    /** На время жеста окошко не должно перехватывать пальцы агента. */
    fun setGestureMode(on: Boolean) = svc.main.post {
        if (!bubbleShown) return@post
        bubbleLp.flags = if (on) bubbleLp.flags or NOT_TOUCHABLE else bubbleLp.flags and NOT_TOUCHABLE.inv()
        wm.updateViewLayout(bubble, bubbleLp)
    }

    /** Прячем персонажа и облачко, чтобы их не было на снимке экрана. */
    fun hideForShot(hide: Boolean) {
        svc.main.post {
            if (!spriteAdded) return@post
            sprite.alpha = if (hide) 0f else 1f
            if (bubbleShown) bubble.alpha = if (hide) 0f else 1f
        }
    }

    /** Переносит персонажа к точке экрана (в пикселях экрана) — «он рисует». */
    fun moveSpriteTo(x: Float, y: Float) = svc.main.post {
        if (!spriteAdded) return@post
        spriteLp.x = (x - spriteLp.width / 2f).toInt().coerceIn(-dp(20), screenW - spriteLp.width + dp(20))
        spriteLp.y = (y - spriteLp.height).toInt().coerceAtLeast(0)
        wm.updateViewLayout(sprite, spriteLp)
    }

    fun destroy() {
        bob?.cancel()
        try { if (panelShown) wm.removeView(panel) } catch (_: Exception) { }
        try { if (bubbleShown) wm.removeView(bubble) } catch (_: Exception) { }
        try { if (spriteAdded) wm.removeView(sprite) } catch (_: Exception) { }
        panelShown = false; bubbleShown = false; spriteAdded = false
    }

    // ---------- внутреннее (главный поток) ----------

    private fun hideBubbleNow() {
        if (bubbleShown) { wm.removeView(bubble); bubbleShown = false }
    }

    private fun hidePanelNow() {
        if (panelShown) { wm.removeView(panel); panelShown = false }
    }
}
