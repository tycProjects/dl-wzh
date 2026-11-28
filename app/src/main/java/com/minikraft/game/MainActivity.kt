package com.minikraft.game

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.*

class MainActivity : Activity() {
    private lateinit var game: Game
    private lateinit var glView: GameView
    private lateinit var info: TextView
    private lateinit var panel: LinearLayout
    private val hot = ArrayList<TextView>()
    private val slots = ArrayList<TextView>()
    private val recBtns = ArrayList<Button>()
    private val handler = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun lp(w: Int, h: Int, g: Int, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
        FrameLayout.LayoutParams(w, h, g).apply { setMargins(l, t, r, b) }
    private fun mk(label: String) = Button(this).apply { text = label; alpha = 0.75f; setPadding(0, 0, 0, 0); textSize = 18f }
    private fun hold(v: View, f: (Boolean) -> Unit) {
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> f(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> f(false)
            }
            true
        }
    }
    private fun label(id: Int, n: Int) = if (n <= 0) "" else B.name(id) + (if (n > 1) "\n×$n" else "")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        game = Game(this)
        glView = GameView(this, game)
        val root = FrameLayout(this)
        root.addView(glView)

        root.addView(TextView(this).apply { text = "+"; textSize = 28f; setTextColor(Color.WHITE) },
            FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        info = TextView(this).apply { setTextColor(Color.WHITE); setShadowLayer(3f, 1f, 1f, Color.BLACK); textSize = 12f }
        root.addView(info, lp(-2, -2, Gravity.TOP or Gravity.START, dp(12), dp(8)))

        // D-pad ⬆⬇⬅➡
        val s = dp(56); val ox = dp(14); val oy = dp(14)
        val up = mk("⬆"); hold(up) { game.dU = it }
        val dn = mk("⬇"); hold(dn) { game.dD = it }
        val lf = mk("⬅"); hold(lf) { game.dL = it }
        val rt = mk("➡"); hold(rt) { game.dR = it }
        val bl = Gravity.BOTTOM or Gravity.START
        root.addView(up, lp(s, s, bl, ox + s, 0, 0, oy + 2 * s))
        root.addView(lf, lp(s, s, bl, ox, 0, 0, oy + s))
        root.addView(rt, lp(s, s, bl, ox + 2 * s, 0, 0, oy + s))
        root.addView(dn, lp(s, s, bl, ox + s, 0, 0, oy))

        // Lompat & Turun
        val jumpBtn = mk("LOMPAT"); jumpBtn.textSize = 13f; hold(jumpBtn) { game.jump = it }
        root.addView(jumpBtn, lp(dp(100), dp(64), Gravity.BOTTOM or Gravity.END, 0, 0, dp(20), dp(90)))
        val downBtn = mk("TURUN ⬇"); downBtn.textSize = 13f; hold(downBtn) { game.down = it }
        root.addView(downBtn, lp(dp(100), dp(64), Gravity.BOTTOM or Gravity.END, 0, 0, dp(20), dp(16)))

        val flyBtn = mk("TERBANG: OFF").apply {
            textSize = 12f
            setOnClickListener { game.player.fly = !game.player.fly; text = "TERBANG: " + if (game.player.fly) "ON" else "OFF" }
        }
        root.addView(flyBtn, lp(dp(140), dp(44), Gravity.TOP or Gravity.END, 0, dp(8), dp(12), 0))
        val bagBtn = mk("TAS / CRAFT").apply {
            textSize = 12f
            setOnClickListener { panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
        }
        root.addView(bagBtn, lp(dp(140), dp(44), Gravity.TOP or Gravity.END, 0, dp(56), dp(12), 0))

        // Hotbar
        val bar = LinearLayout(this); bar.orientation = LinearLayout.HORIZONTAL
        for (i in 0 until 8) {
            val t = TextView(this).apply {
                textSize = 9f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                setOnClickListener { game.selected = i }
            }
            hot.add(t); bar.addView(t, LinearLayout.LayoutParams(dp(54), dp(54)).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        root.addView(bar, lp(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, 0, 0, dp(8)))

        buildPanel(root)
        setContentView(root)
        hideBars()
        tick()
    }

    private fun buildPanel(root: FrameLayout) {
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(0xEE202020.toInt()); visibility = View.GONE
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        val head = LinearLayout(this); head.orientation = LinearLayout.HORIZONTAL
        head.addView(TextView(this).apply { text = "TAS  (ketuk slot bawah untuk dipindah ke slot terpilih)"; setTextColor(Color.WHITE); textSize = 13f },
            LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(Button(this).apply { text = "TUTUP"; setOnClickListener { panel.visibility = View.GONE } })
        panel.addView(head)
        val body = LinearLayout(this); body.orientation = LinearLayout.HORIZONTAL
        val left = LinearLayout(this); left.orientation = LinearLayout.VERTICAL
        for (r in 0 until 4) {
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            for (c in 0 until 9) {
                val idx = r * 9 + c
                val t = TextView(this).apply {
                    textSize = 8f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
                    setOnClickListener {
                        game.ui.add(Runnable { if (idx < 8) game.selected = idx else game.swapSlots(idx, game.selected) })
                    }
                }
                slots.add(t); row.addView(t, LinearLayout.LayoutParams(dp(50), dp(50)).apply { setMargins(dp(1), dp(1), dp(1), dp(1)) })
            }
            left.addView(row)
        }
        body.addView(left)
        val sv = ScrollView(this); val rl = LinearLayout(this); rl.orientation = LinearLayout.VERTICAL
        for (r in game.recipes) {
            val sb = StringBuilder(B.name(r.out) + " ×" + r.n + "  ←  ")
            var k = 0
            while (k < r.ins.size) { sb.append(B.name(r.ins[k])).append(" ").append(r.ins[k + 1]); if (k + 2 < r.ins.size) sb.append(" + "); k += 2 }
            val b = Button(this).apply {
                text = sb.toString(); textSize = 11f; isAllCaps = false
                setOnClickListener { game.ui.add(Runnable { game.craft(r) }) }
            }
            recBtns.add(b); rl.addView(b)
        }
        sv.addView(rl)
        body.addView(sv, LinearLayout.LayoutParams(0, dp(210), 1f).apply { leftMargin = dp(10) })
        panel.addView(body)
        root.addView(panel, lp(-1, -2, Gravity.CENTER, dp(12), dp(8), dp(12), dp(8)))
    }

    private fun tick() {
        val p = game.player
        var t = "❤ ${p.hp.toInt()}/20   XYZ ${Math.floor(p.x.toDouble()).toInt()} ${Math.floor(p.y.toDouble()).toInt()} ${Math.floor(p.z.toDouble()).toInt()}   " +
            (if (game.daylight() > 0.35f) "Siang" else "Malam")
        if (game.msgT > 0f) t += "\n" + game.msg
        else t += "\nTahan = hancurkan | Tap = pasang/pakai/serang/naiki kuda"
        info.text = t
        for (i in 0 until 8) {
            hot[i].text = label(game.invId[i], game.invN[i])
            hot[i].setBackgroundColor(if (i == game.selected) 0xCCFFD54F.toInt() else 0x99000000.toInt())
            hot[i].setTextColor(if (i == game.selected) Color.BLACK else Color.WHITE)
        }
        if (panel.visibility == View.VISIBLE) {
            for (i in 0 until 36) {
                slots[i].text = label(game.invId[i], game.invN[i])
                slots[i].setBackgroundColor(if (i == game.selected) 0xCCFFD54F.toInt() else if (i < 8) 0xAA444444.toInt() else 0xAA222222.toInt())
                slots[i].setTextColor(if (i == game.selected) Color.BLACK else Color.WHITE)
            }
            for (i in game.recipes.indices) recBtns[i].isEnabled = game.canCraft(game.recipes[i])
        }
        handler.postDelayed({ tick() }, 200)
    }

    @Suppress("DEPRECATION")
    private fun hideBars() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) hideBars() }
    override fun onResume() { super.onResume(); glView.onResume() }
    override fun onPause() { super.onPause(); glView.onPause(); game.save() }
    override fun onDestroy() { super.onDestroy(); game.stop() }
}
