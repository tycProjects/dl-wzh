// Kotlin, Android (minSdk 26) - floating bubble + tabbed toggle panel, publishes state to StateServer
package dev.tater.ffmenu

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

class OverlayService : Service() {
    private var wm: WindowManager? = null
    private var bubble: TextView? = null
    private var panel: LinearLayout? = null
    private var panel_params: WindowManager.LayoutParams? = null
    private var panel_visible = false
    private var server: StateServer? = null
    private val state = ConcurrentHashMap<String, Boolean>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        start_in_foreground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val cfg = try {
            FeatureConfig.load(this)
        } catch (e: Exception) {
            Log.e(TAG, "features.json failed to load: ${e.message}")
            stopSelf()
            return
        }
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        for (t in cfg.tabs) for (f in t.features) state[f.id] = false

        val srv = StateServer(PORT) { snapshot() }
        srv.start()
        server = srv

        build_panel(cfg)
        show_bubble()
    }

    override fun onDestroy() {
        try { bubble?.let { wm?.removeView(it) } } catch (_: IllegalArgumentException) {}
        try { if (panel_visible) panel?.let { wm?.removeView(it) } } catch (_: IllegalArgumentException) {}
        panel_visible = false
        server?.stop()
        super.onDestroy()
    }

    private fun start_in_foreground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Menu", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, CHANNEL)
            .setContentTitle("FF Menu running")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun snapshot(): String = JSONObject(state as Map<*, *>).toString()

    private fun set_feature(id: String, on: Boolean) {
        state[id] = on
        server?.broadcast(snapshot())
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun overlay_params(w: Int, h: Int, x: Int, y: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

    private fun show_bubble() {
        val b = TextView(this).apply {
            text = "FF"
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textSize = 14f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1E1E2E"))
            }
        }
        val lp = overlay_params(dp(44), dp(44), dp(8), dp(200))
        make_draggable(b, lp, b) { toggle_panel() }
        wm?.addView(b, lp)
        bubble = b
    }

    private fun build_panel(cfg: FeatureConfig) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#EE14141E"))
            }
        }
        val header = TextView(this).apply {
            text = "FF MENU  (drag here)"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(dp(4), dp(4), dp(4), dp(8))
        }
        val tabs_row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(body) }

        root.addView(header)
        root.addView(tabs_row)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220)))

        for (tab in cfg.tabs) {
            val btn = Button(this).apply {
                text = tab.name
                textSize = 11f
                setOnClickListener { fill_tab(body, tab) }
            }
            tabs_row.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        cfg.tabs.firstOrNull()?.let { fill_tab(body, it) }

        val lp = overlay_params(dp(260), WindowManager.LayoutParams.WRAP_CONTENT, dp(60), dp(160))
        make_draggable(header, lp, root, null)
        panel = root
        panel_params = lp
    }

    private fun fill_tab(body: LinearLayout, tab: Tab) {
        body.removeAllViews()
        if (tab.features.isEmpty()) {
            body.addView(TextView(this).apply {
                text = "no features in this tab"
                setTextColor(Color.LTGRAY)
            })
            return
        }
        for (f in tab.features) {
            val sw = Switch(this).apply {
                text = if (f.bound) f.label else "${f.label} (unbound)"
                setTextColor(Color.WHITE)
                isChecked = state[f.id] == true
                setOnCheckedChangeListener { _, on -> set_feature(f.id, on) }
            }
            body.addView(sw)
        }
    }

    private fun toggle_panel() {
        val p = panel ?: return
        val lp = panel_params ?: return
        try {
            if (panel_visible) wm?.removeView(p) else wm?.addView(p, lp)
            panel_visible = !panel_visible
        } catch (e: RuntimeException) {
            Log.w(TAG, "panel toggle failed: ${e.message}")
        }
    }

    private fun make_draggable(handle: View, lp: WindowManager.LayoutParams, view: View, on_tap: (() -> Unit)?) {
        var down_x = 0f
        var down_y = 0f
        var start_x = 0
        var start_y = 0
        var moved = false
        val slop = dp(6)
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    down_x = e.rawX; down_y = e.rawY
                    start_x = lp.x; start_y = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - down_x
                    val dy = e.rawY - down_y
                    if (abs(dx) > slop || abs(dy) > slop) moved = true
                    if (moved) {
                        lp.x = start_x + dx.toInt()
                        lp.y = start_y + dy.toInt()
                        wm?.updateViewLayout(view, lp)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) on_tap?.invoke()
                    true
                }
                else -> false
            }
        }
    }

    companion object {
        const val PORT = 37100
        private const val TAG = "FfMenu"
        private const val CHANNEL = "ffmenu"
        private const val NOTIF_ID = 1
    }
}
