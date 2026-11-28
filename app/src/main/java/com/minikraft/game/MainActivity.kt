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
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.floor

class MainActivity : Activity() {
    private lateinit var game: Game
    private lateinit var glView: GameView
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var info: TextView
    private lateinit var blockBtn: Button

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        game = Game(this)
        glView = GameView(this, game)
        val root = FrameLayout(this)
        root.addView(glView)

        root.addView(TextView(this).apply {
            text = "+"; textSize = 28f; setTextColor(Color.WHITE)
        }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        info = TextView(this).apply { setTextColor(Color.WHITE); setShadowLayer(3f, 1f, 1f, Color.BLACK); textSize = 12f }
        root.addView(info, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(dp(12), dp(8), 0, 0) })

        val jumpBtn = Button(this).apply {
            text = "LOMPAT"; alpha = 0.7f
            setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> game.jump = true
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> game.jump = false
                }
                true
            }
        }
        root.addView(jumpBtn, FrameLayout.LayoutParams(dp(110), dp(70), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(24), dp(24)) })

        val flyBtn = Button(this).apply {
            text = "TERBANG: OFF"; alpha = 0.7f
            setOnClickListener { game.player.fly = !game.player.fly; text = "TERBANG: " + if (game.player.fly) "ON" else "OFF" }
        }
        root.addView(flyBtn, FrameLayout.LayoutParams(dp(150), dp(48), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(8), dp(12), 0) })

        blockBtn = Button(this).apply {
            alpha = 0.7f
            setOnClickListener { game.selected = (game.selected + 1) % B.hotbar.size; refreshBlock() }
        }
        root.addView(blockBtn, FrameLayout.LayoutParams(dp(150), dp(48), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(60), dp(12), 0) })
        refreshBlock()

        setContentView(root)
        hideBars()
        tick()
    }

    private fun refreshBlock() { blockBtn.text = "BLOK: " + B.names[B.hotbar[game.selected]] }

    private fun tick() {
        val p = game.player
        info.text = "XYZ: ${floor(p.x).toInt()} ${floor(p.y).toInt()} ${floor(p.z).toInt()}  |  Chunk: ${game.world.chunks.size}\n" +
            "Tap = hancurkan, tahan = pasang. Kiri = gerak, kanan = lihat"
        handler.postDelayed({ tick() }, 300)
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
