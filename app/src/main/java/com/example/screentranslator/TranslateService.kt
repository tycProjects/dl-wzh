package com.example.screentranslator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.StaticLayout
import android.text.TextPaint
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

data class Item(val rect: Rect, val text: String, val bg: Int, val fg: Int)

/** Full-screen, touch-through view that paints translated text over the original text. */
class OverlayView(ctx: Context) : View(ctx) {
    private var items: List<Item> = emptyList()
    private val bgPaint = Paint()
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)

    fun setItems(l: List<Item>) {
        items = l
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        for (item in items) {
            bgPaint.color = item.bg
            val r = RectF(item.rect)
            r.inset(-4f, -2f)
            c.drawRect(r, bgPaint)

            tp.color = item.fg
            val w = item.rect.width().coerceAtLeast(40)
            var size = (item.rect.height() * 0.8f).coerceIn(20f, 80f)
            var lay: StaticLayout
            while (true) {
                tp.textSize = size
                lay = StaticLayout.Builder.obtain(item.text, 0, item.text.length, tp, w).build()
                if (lay.height <= item.rect.height() + 6 || size <= 18f) break
                size -= 2f
            }
            c.save()
            c.translate(item.rect.left.toFloat(), item.rect.top.toFloat())
            lay.draw(c)
            c.restore()
        }
    }
}

class TranslateService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())

    private var projection: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var overlay: OverlayView? = null
    private var fab: TextView? = null
    private var wm: WindowManager? = null

    private var rec: TextRecognizer? = null
    private val langId by lazy { LanguageIdentification.getClient() }
    private val translators = HashMap<String, Translator>()
    private var srcCode: String? = null
    private var tgt = "th"

    private var auto = false
    private var started = false
    private var prevSig: IntArray? = null
    private var lastErr = 0L
    private var W = 0
    private var H = 0

    override fun onBind(i: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == "STOP") {
            stopSelf(); return START_NOT_STICKY
        }
        if (started) return START_NOT_STICKY
        started = true

        startFg()

        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra("data", Intent::class.java)
        else intent.getParcelableExtra("data")
        if (data == null) {
            stopSelf(); return START_NOT_STICKY
        }
        tgt = intent.getStringExtra("tgt") ?: "th"
        srcCode = intent.getStringExtra("src")?.ifEmpty { null }
        rec = when (intent.getStringExtra("rec")) {
            "zh" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            "ja" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            "ko" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }

        setupCapture(intent.getIntExtra("code", 0), data)
        setupOverlay()
        startLoop()
        return START_NOT_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("st", "Screen Translator", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 0, Intent(this, TranslateService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "st")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("ตัวแปลหน้าจอกำลังทำงาน")
            .setContentText("แตะปุ่ม 🌐 ที่ลอยอยู่เพื่อเริ่ม/หยุดแปล")
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_delete), "หยุด", stop
                ).build()
            )
            .build()
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    }

    @Suppress("DEPRECATION")
    private fun setupCapture(code: Int, data: Intent) {
        val dm = DisplayMetrics()
        getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(dm)
        W = dm.widthPixels
        H = dm.heightPixels

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(code, data)
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                main.post { stopSelf() }
            }
        }, main)
        projection = p

        val r = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 2)
        reader = r
        vd = p.createVirtualDisplay(
            "st", W, H, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null
        )
    }

    private fun setupOverlay() {
        val w = getSystemService(WindowManager::class.java)
        wm = w

        val ov = OverlayView(this)
        overlay = ov
        val lp = WindowManager.LayoutParams(
            W, H, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        w.addView(ov, lp)

        val sz = (56 * resources.displayMetrics.density).toInt()
        val f = TextView(this).apply {
            text = "🌐"
            textSize = 24f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC1E88E5.toInt())
            }
        }
        fab = f
        val flp = WindowManager.LayoutParams(
            sz, sz, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        flp.gravity = Gravity.TOP or Gravity.START
        flp.x = W - sz - 16
        flp.y = H / 3
        f.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = flp.x; oy = flp.y; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        if (moved) { flp.x = ox + dx; flp.y = oy + dy; w.updateViewLayout(v, flp) }
                    }
                    MotionEvent.ACTION_UP -> if (!moved) toggle()
                }
                return true
            }
        })
        w.addView(f, flp)
    }

    private fun toggle() {
        auto = !auto
        fab?.text = if (auto) "⏹" else "🌐"
        if (!auto) {
            overlay?.setItems(emptyList())
            overlay?.alpha = 1f
            prevSig = null
        }
    }

    private fun startLoop() {
        scope.launch {
            while (isActive) {
                if (auto) {
                    try {
                        cycle()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        prevSig = null
                        overlay?.alpha = 1f
                        overlay?.visibility = View.VISIBLE
                        toastOnce("แปลไม่สำเร็จ (ครั้งแรกต้องต่ออินเทอร์เน็ตเพื่อโหลดโมเดลภาษา)")
                    }
                }
                delay(2500)
            }
        }
    }

    private suspend fun cycle() {
        val ov = overlay ?: return
        // Hide our own overlay for a moment so OCR sees only the real screen.
        ov.visibility = View.INVISIBLE
        delay(220)
        val bmp = grab()
        ov.visibility = View.VISIBLE
        if (bmp == null) return

        val sig = signature(bmp)
        if (!changed(prevSig, sig)) {
            bmp.recycle(); ov.alpha = 1f; return
        }
        prevSig = sig
        ov.alpha = 0.5f
        val items = try { process(bmp) } finally { bmp.recycle() }
        if (auto) ov.setItems(items)
        ov.alpha = 1f
    }

    private fun grab(): Bitmap? {
        val img = reader?.acquireLatestImage() ?: return null
        try {
            val pl = img.planes[0]
            val rowPx = pl.rowStride / pl.pixelStride
            val full = Bitmap.createBitmap(rowPx, H, Bitmap.Config.ARGB_8888)
            full.copyPixelsFromBuffer(pl.buffer)
            if (rowPx == W) return full
            val c = Bitmap.createBitmap(full, 0, 0, W, H)
            full.recycle()
            return c
        } finally {
            img.close()
        }
    }

    private fun signature(b: Bitmap): IntArray {
        val s = Bitmap.createScaledBitmap(b, 48, 27, true)
        val px = IntArray(48 * 27)
        s.getPixels(px, 0, 48, 0, 0, 48, 27)
        if (s !== b) s.recycle()
        return IntArray(px.size) { val c = px[it]; (Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c)) / 10 }
    }

    private fun changed(a: IntArray?, b: IntArray): Boolean {
        if (a == null || a.size != b.size) return true
        var n = 0
        for (i in a.indices) if (abs(a[i] - b[i]) > 24) n++
        return n.toFloat() / a.size > 0.005f
    }

    private suspend fun process(bmp: Bitmap): List<Item> {
        val r = rec ?: return emptyList()
        val vis = r.process(InputImage.fromBitmap(bmp, 0)).await()
        val out = ArrayList<Item>()
        for (b in vis.textBlocks) {
            val box = b.boundingBox ?: continue
            val text = b.text.replace('\n', ' ').trim()
            if (text.length < 2) continue

            var sc = srcCode
            if (sc == null) {
                val tag = langId.identifyLanguage(text).await()
                sc = TranslateLanguage.fromLanguageTag(tag.substringBefore('-'))
            }
            if (sc == null || sc == tgt) continue

            val t = translate(text, sc) ?: continue
            if (t.isBlank() || t == text) continue

            val bg = dominant(bmp, box)
            val lum = (Color.red(bg) * 299 + Color.green(bg) * 587 + Color.blue(bg) * 114) / 1000
            out.add(Item(Rect(box), t, bg, if (lum > 140) Color.BLACK else Color.WHITE))
        }
        return out
    }

    private suspend fun translate(text: String, s: String): String? {
        val key = "$s>$tgt"
        val tr = translators.getOrPut(key) {
            toastOnce("กำลังเตรียมโมเดลแปลภาษา (ครั้งแรกต้องใช้อินเทอร์เน็ต)")
            Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(s).setTargetLanguage(tgt).build()
            )
        }
        tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        return tr.translate(text).await()
    }

    /** Most common colour inside the text box = its background colour. */
    private fun dominant(b: Bitmap, r: Rect): Int {
        val l = r.left.coerceIn(0, b.width - 1)
        val t = r.top.coerceIn(0, b.height - 1)
        val rr = r.right.coerceIn(l + 1, b.width)
        val bb = r.bottom.coerceIn(t + 1, b.height)
        val counts = HashMap<Int, Int>()
        var best = Color.WHITE
        var bc = 0
        val stepX = maxOf(1, (rr - l) / 20)
        val stepY = maxOf(1, (bb - t) / 6)
        var y = t
        while (y < bb) {
            var x = l
            while (x < rr) {
                val c = b.getPixel(x, y)
                val k = ((Color.red(c) shr 4) shl 8) or ((Color.green(c) shr 4) shl 4) or (Color.blue(c) shr 4)
                val n = (counts[k] ?: 0) + 1
                counts[k] = n
                if (n > bc) { bc = n; best = c }
                x += stepX
            }
            y += stepY
        }
        return best or 0xFF000000.toInt()
    }

    private fun toastOnce(msg: String) {
        val now = System.currentTimeMillis()
        if (now - lastErr < 10000) return
        lastErr = now
        main.post { Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show() }
    }

    override fun onDestroy() {
        scope.cancel()
        try { overlay?.let { wm?.removeView(it) } } catch (e: Exception) { }
        try { fab?.let { wm?.removeView(it) } } catch (e: Exception) { }
        try { vd?.release() } catch (e: Exception) { }
        try { reader?.close() } catch (e: Exception) { }
        try { projection?.stop() } catch (e: Exception) { }
        try { rec?.close() } catch (e: Exception) { }
        translators.values.forEach { try { it.close() } catch (e: Exception) { } }
        super.onDestroy()
    }
}
