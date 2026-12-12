package com.smartapk.editor.service
import android.app.Service; import android.content.Intent; import android.graphics.PixelFormat; import android.os.Build; import android.os.IBinder; import android.view.Gravity; import android.view.LayoutInflater; import android.view.MotionEvent; import android.view.View; import android.view.WindowManager; import android.widget.TextView
import com.smartapk.editor.R; import com.smartapk.editor.ui.DeveloperSectionActivity
class FloatingMenuService : Service() {
    private lateinit var wm: WindowManager; private var fv: View? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate(); wm = getSystemService(WINDOW_SERVICE) as WindowManager; fv = LayoutInflater.from(this).inflate(R.layout.layout_floating_menu, null)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 200 }
        fv?.findViewById<TextView>(R.id.tvFloatingInfo)?.setOnClickListener { startActivity(Intent(this, DeveloperSectionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        fv?.findViewById<TextView>(R.id.btnCloseFloating)?.setOnClickListener { stopSelf() }
        var ix = 0; var iy = 0; var tx = 0f; var ty = 0f
        fv?.setOnTouchListener { _, e -> when (e.action) { MotionEvent.ACTION_DOWN -> { ix = params.x; iy = params.y; tx = e.rawX; ty = e.rawY; true }; MotionEvent.ACTION_MOVE -> { params.x = ix + (e.rawX - tx).toInt(); params.y = iy + (e.rawY - ty).toInt(); wm.updateViewLayout(fv, params); true }; else -> false } }
        wm.addView(fv, params)
    }
    override fun onDestroy() { super.onDestroy(); fv?.let { wm.removeView(it) } }
}
