package com.aiscreentranslator.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * User-consented MediaProjection -> OCR -> Gemini translation -> floating caption.
 * Continuous mode samples at a conservative interval and suppresses repeated captions.
 */
class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var worker: HandlerThread? = null
    private var handler: Handler? = null
    private var overlay: TextView? = null
    private var windowManager: WindowManager? = null
    private val processing = AtomicBoolean(false)
    private var lastText = ""
    private var lastFrameAt = 0L
    private var mode = MODE_LIVE
    private val http = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS).build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        startForeground(NOTIFICATION_ID, notification())

        when (intent?.action) {
            ACTION_STOP -> stopCapture()
            ACTION_START -> startCapture(intent)
        }
        return START_NOT_STICKY
    }

    private fun startCapture(intent: Intent) {
        if (projection != null) stopCapture()
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_LIVE
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)

        if (data == null) {
            stopSelf()
            return
        }

        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)

            worker = HandlerThread("ScreenTranslatorCapture").also { it.start() }
            handler = Handler(worker!!.looper)
            imageReader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels,
                PixelFormat.RGBA_8888, 2)

            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopCapture()
                }
            }, handler)

            virtualDisplay = projection?.createVirtualDisplay(
                "AI Screen Translator",
                metrics.widthPixels, metrics.heightPixels, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface, null, handler
            )

            imageReader?.setOnImageAvailableListener({ reader ->
                val now = System.currentTimeMillis()
                if (now - lastFrameAt < if (mode == MODE_LIVE) 1300L else 900L) {
                    reader.acquireLatestImage()?.close()
                    return@setOnImageAvailableListener
                }
                if (!processing.compareAndSet(false, true)) {
                    reader.acquireLatestImage()?.close()
                    return@setOnImageAvailableListener
                }
                lastFrameAt = now
                val image = reader.acquireLatestImage()
                if (image == null) {
                    processing.set(false)
                    return@setOnImageAvailableListener
                }
                val bitmap = imageToBitmap(image)
                image.close()
                if (bitmap == null) {
                    processing.set(false)
                } else {
                    runOcr(bitmap)
                }
            }, handler)

            showOverlay("กำลังอ่านซับบนหน้าจอ…")
        } catch (e: Exception) {
            showOverlay("เริ่มแชร์หน้าจอไม่สำเร็จ: ${e.localizedMessage ?: "unknown error"}")
            stopCapture()
        }
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        return try {
            val plane = image.planes[0]
            val buffer: ByteBuffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * image.width
            val paddedWidth = image.width + rowPadding / pixelStride
            val full = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
            buffer.rewind()
            full.copyPixelsFromBuffer(buffer)
            Bitmap.createBitmap(full, 0, 0, image.width, image.height).also { full.recycle() }
        } catch (_: Exception) {
            null
        }
    }

    private fun runOcr(bitmap: Bitmap) {
        val input = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        recognizer.process(input)
            .addOnSuccessListener { result ->
                val text = result.textBlocks
                    .sortedBy { it.boundingBox?.top ?: 0 }
                    .joinToString("\n") { block -> block.text.trim() }
                    .trim()
                bitmap.recycle()
                if (text.isBlank() || text == lastText) {
                    processing.set(false)
                    return@addOnSuccessListener
                }
                lastText = text
                translate(text)
            }
            .addOnFailureListener {
                bitmap.recycle()
                showOverlay("อ่านข้อความไม่สำเร็จ ลองปรับคุณภาพซับหรือหยุดแล้วเริ่มใหม่")
                processing.set(false)
            }
    }

    private fun translate(source: String) {
        val prefs = getSharedPreferences("translator_settings", Context.MODE_PRIVATE)
        val key = prefs.getString("gemini_key", "").orEmpty()
        val model = prefs.getString("gemini_model", "gemini-2.5-flash").orEmpty()
        if (key.isBlank()) {
            showOverlay("พบข้อความ:\n$source\n\nกรุณาตั้งค่า Gemini API ในแอปก่อน")
            processing.set(false)
            if (mode == MODE_INSTANT) stopCapture()
            return
        }

        Thread {
            try {
                val prompt = "Translate this on-screen subtitle into natural, conversational Thai. " +
                    "The source may be Simplified Chinese, Traditional Chinese, or English. " +
                    "Preserve names and meaning. Return only the Thai translation, no explanation.\n\n" + source
                val parts = JSONArray().put(JSONObject().put("text", prompt))
                val body = JSONObject().put("contents",
                    JSONArray().put(JSONObject().put("parts", parts)))
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                    .header("x-goog-api-key", key)
                    .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("Gemini API HTTP ${response.code}")
                    val json = JSONObject(response.body?.string().orEmpty())
                    val translated = json.getJSONArray("candidates")
                        .getJSONObject(0).getJSONObject("content")
                        .getJSONArray("parts").getJSONObject(0).getString("text").trim()
                    showOverlay(translated)
                }
            } catch (e: Exception) {
                showOverlay("แปลไม่สำเร็จ: ${e.message ?: "ตรวจสอบอินเทอร์เน็ตและ API Key"}")
            } finally {
                processing.set(false)
                if (mode == MODE_INSTANT) handler?.postDelayed({ stopCapture() }, 3500)
            }
        }.start()
    }

    private fun showOverlay(message: String) {
        handler?.post {
            try {
                if (windowManager == null) windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
                val wm = windowManager ?: return@post
                if (overlay == null) {
                    overlay = TextView(this).apply {
                        setTextColor(Color.WHITE)
                        textSize = 17f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setPadding(28, 18, 28, 18)
                        background = GradientDrawable().apply {
                            setColor(0xE8202938.toInt())
                            cornerRadius = 28f
                            setStroke(2, 0xFF398BFF.toInt())
                        }
                    }
                    val params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                        y = 90
                    }
                    wm.addView(overlay, params)
                }
                overlay?.text = message
            } catch (_: Exception) { }
        }
    }

    private fun stopCapture() {
        try { imageReader?.setOnImageAvailableListener(null, null) } catch (_: Exception) {}
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        try { overlay?.let { windowManager?.removeView(it) } } catch (_: Exception) {}
        overlay = null
        windowManager = null
        worker?.quitSafely()
        worker = null
        handler = null
        processing.set(false)
        lastText = ""
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Screen translation",
                NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setContentTitle("AI Screen Translator")
            .setContentText("กำลังแชร์หน้าจอเพื่อแปลซับ • แตะหยุดจากแอปเพื่อจบ")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        try { virtualDisplay?.release() } catch (_: Exception) {}
        try { imageReader?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        try { overlay?.let { windowManager?.removeView(it) } } catch (_: Exception) {}
        worker?.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.aiscreentranslator.START"
        const val ACTION_STOP = "com.aiscreentranslator.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"
        const val EXTRA_MODE = "mode"
        const val MODE_INSTANT = "Instant"
        const val MODE_LIVE = "Live"
        private const val CHANNEL_ID = "screen_translation"
        private const val NOTIFICATION_ID = 4102
    }
}
