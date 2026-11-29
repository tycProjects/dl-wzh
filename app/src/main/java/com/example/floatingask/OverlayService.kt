package com.example.floatingask

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.IBinder
import android.util.Base64
import android.view.*
import android.widget.*
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

class OverlayService : Service() {

    companion object {
        var onImagePicked: ((Uri) -> Unit)? = null
    }

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var panel: LinearLayout? = null
    private var answerView: TextView? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun params(w: Int, h: Int, x: Int, y: Int) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START; this.x = x; this.y = y }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForeground(1, buildNotification())
        onImagePicked = { uri -> handleImage(uri) }
        showBubble()
    }

    override fun onDestroy() {
        scope.cancel()
        onImagePicked = null
        bubble?.let { wm.removeView(it) }
        panel?.let { wm.removeView(it) }
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val ch = "overlay"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Tombol mengambang", NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this, ch)
            .setContentTitle("FloatingAsk aktif")
            .setContentText("Tombol mengambang sedang berjalan")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .build()
    }

    /** Membuat view bisa digeser; mengembalikan true bila sedang digeser (bukan ketukan). */
    private fun makeDraggable(handle: View, target: View, lp: WindowManager.LayoutParams, onTap: (() -> Unit)? = null) {
        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f; var moved = false
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - tx).toInt(); val dy = (e.rawY - ty).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true
                    lp.x = sx + dx; lp.y = sy + dy
                    wm.updateViewLayout(target, lp)
                }
                MotionEvent.ACTION_UP -> if (!moved) onTap?.invoke()
            }
            true
        }
    }

    private fun showBubble() {
        val b = TextView(this).apply {
            text = "?"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#CC3B5BDB")) }
        }
        val lp = params(dp(52), dp(52), dp(8), dp(200))
        makeDraggable(b, b, lp) { togglePanel() }
        wm.addView(b, lp)
        bubble = b
    }

    private fun togglePanel() {
        if (panel != null) { wm.removeView(panel); panel = null; return }

        val p = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.parseColor("#F2FFFFFF")) }
        }
        val header = TextView(this).apply {
            text = "☰  FloatingAsk (geser di sini)"
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(4), 0, dp(8))
        }
        val pick = Button(this).apply { text = "Pilih foto soal" }
        val answer = TextView(this).apply { text = "Pilih foto untuk mendapat jawaban."; setTextColor(Color.BLACK) }
        val scroll = ScrollView(this).apply { addView(answer) }
        val close = Button(this).apply { text = "Tutup panel" }

        p.addView(header)
        p.addView(pick)
        p.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)))
        p.addView(close)

        val lp = params(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT, dp(40), dp(120))
        makeDraggable(header, p, lp)
        pick.setOnClickListener {
            startActivity(Intent(this, PickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        close.setOnClickListener { togglePanel() }

        wm.addView(p, lp)
        panel = p
        answerView = answer
    }

    private fun handleImage(uri: Uri) {
        answerView?.text = "Mengirim foto, mohon tunggu..."
        val key = getSharedPreferences("cfg", MODE_PRIVATE).getString("key", "").orEmpty()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val b64 = encodeImage(uri)
                    ClaudeClient.ask(
                        key, b64,
                        "Ini foto soal/materi. Jelaskan jawabannya langkah demi langkah dalam bahasa Indonesia, singkat dan jelas."
                    )
                } catch (e: Exception) { "Gagal: ${e.message}" }
            }
            answerView?.text = result
        }
    }

    private fun encodeImage(uri: Uri): String {
        val src = contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }
        val max = 1280f
        val scale = minOf(1f, max / maxOf(src.width, src.height))
        val bmp = Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
