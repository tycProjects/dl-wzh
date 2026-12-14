package com.example.glasscam

import android.Manifest
import android.animation.ValueAnimator
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.ExifInterface
import android.os.*
import android.provider.MediaStore
import android.view.*
import android.view.animation.PathInterpolator
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.core.*
import androidx.camera.core.Camera
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.File
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.view.animation.OvershootInterpolator
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.util.concurrent.Executors
import kotlin.math.*

class Theme(val name: String, val a: String, val b: String, val line: String, val accent: String, val radius: Int)

private val THEMES = listOf(
    Theme("Liquid Glass", "#55FFFFFF", "#12FFFFFF", "#88FFFFFF", "#FFC928", 30),
    Theme("Kaca Bening", "#22FFFFFF", "#11FFFFFF", "#44FFFFFF", "#FFFFFF", 18),
    Theme("Kaca Gelap", "#AA101014", "#77101014", "#33FFFFFF", "#FFD60A", 22),
    Theme("Aurora", "#6600E5A0", "#557B4DFF", "#88B8FFF0", "#6CFFC8", 30),
    Theme("Neon", "#66000000", "#44000000", "#FF00E5FF", "#FF3DF2", 12),
    Theme("Emas", "#66B8860B", "#33201500", "#AAFFD700", "#FFD700", 24),
    Theme("Sakura", "#66FF8FB1", "#33FFD1DC", "#99FFE0EA", "#FFB3C7", 30))

private fun look(r: Float, g: Float, b: Float, ro: Float, go: Float, bo: Float, sat: Float) =
    ColorMatrix().apply {
        setSaturation(sat)
        postConcat(ColorMatrix(floatArrayOf(r,0f,0f,0f,ro, 0f,g,0f,0f,go, 0f,0f,b,0f,bo, 0f,0f,0f,1f,0f)))
    }

// urutan pertama = Standar (asli, otomatis aktif)
private val LUTS = listOf(
    "Standar" to look(1f,1f,1f,0f,0f,0f,1f),
    "Vivid" to look(1.06f,1.06f,1.06f,-6f,-6f,-6f,1.3f),
    "Hangat" to look(1.1f,1.02f,.9f,4f,0f,0f,1.05f),
    "Dingin" to look(.92f,1f,1.12f,0f,0f,4f,1f),
    "Dramatis" to look(1.22f,1.22f,1.22f,-28f,-28f,-28f,.9f),
    "Dramatis Dingin" to look(1.12f,1.22f,1.34f,-28f,-26f,-18f,.9f),
    "Dramatis Hangat" to look(1.34f,1.22f,1.08f,-24f,-28f,-32f,.95f),
    "Teal Orange" to look(1.14f,1.02f,.86f,-10f,0f,16f,1.1f),
    "Vintage" to look(.95f,.9f,.8f,22f,18f,14f,.75f),
    "Sakura" to look(1.08f,.96f,1.02f,10f,2f,8f,1f),
    "B&W" to look(1f,1f,1f,0f,0f,0f,0f),
    "Noir" to look(1.35f,1.35f,1.35f,-45f,-45f,-45f,0f))

private val LANGS = listOf("Indonesia", "Jawa", "Sunda", "English", "日本語", "العربية", "中文", "한국어", "Español", "Français", "Deutsch", "Русский")
// 0 kaca,1 gaya,2 hdr,3 bahasa,4 timer,5 grid,6 flash,7 foto,8 live,9 sinema,10 video,11 tersimpan,12 gagal,
// 13 potret,14 xpan,15 cahaya,16 rasio,17 kurva,18 watermark,19 tentang,20 kualitas,21 lensa,22 stabil
private val TEXT = listOf(
    "Kaca|Gaya|HDR|Bahasa|Timer|Garis|Lampu|FOTO|LIVE|SINEMA|VIDEO|Tersimpan|Gagal|POTRET|XPAN|Cahaya|Rasio|Kurva Zoom|Watermark|Tentang|Kualitas|Lensa|Stabil",
    "Kaca|Gaya|HDR|Basa|Wektu|Garis|Lampu|FOTO|URIP|SINEMA|VIDEO|Wis disimpen|Gagal|POTRET|XPAN|Cahya|Rasio|Kurva Zoom|Watermark|Babagan|Kualitas|Lensa|Stabil",
    "Kaca|Gaya|HDR|Basa|Waktos|Garis|Lampu|POTO|HIRUP|SINEMA|VIDÉO|Parantos disimpen|Gagal|POTRÉT|XPAN|Cahaya|Rasio|Kurva Zoom|Watermark|Ngeunaan|Kualitas|Lénsa|Stabil",
    "Glass|Style|HDR|Language|Timer|Grid|Flash|PHOTO|LIVE|CINEMA|VIDEO|Saved|Failed|PORTRAIT|XPAN|Exposure|Aspect|Zoom curve|Watermark|About|Quality|Lens|Stabilize",
    "ガラス|スタイル|HDR|言語|タイマー|グリッド|フラッシュ|写真|ライブ|シネマ|ビデオ|保存しました|失敗|ポートレート|XPAN|露出|比率|ズーム曲線|透かし|情報|画質|レンズ|手ぶれ補正",
    "زجاج|النمط|HDR|اللغة|المؤقت|الشبكة|الفلاش|صورة|حية|سينما|فيديو|تم الحفظ|فشل|بورتريه|XPAN|التعريض|النسبة|منحنى التقريب|علامة مائية|حول|الجودة|العدسة|تثبيت",
    "玻璃|风格|HDR|语言|定时|网格|闪光灯|照片|实况|电影|视频|已保存|失败|人像|XPAN|曝光|比例|变焦曲线|水印|关于|画质|镜头|防抖",
    "글래스|스타일|HDR|언어|타이머|격자|플래시|사진|라이브|시네마|비디오|저장됨|실패|인물|XPAN|노출|비율|줌 곡선|워터마크|정보|화질|렌즈|손떨림 보정",
    "Cristal|Estilo|HDR|Idioma|Temporizador|Cuadrícula|Flash|FOTO|LIVE|CINE|VÍDEO|Guardado|Error|RETRATO|XPAN|Exposición|Formato|Curva de zoom|Marca de agua|Acerca de|Calidad|Lente|Estabilizar",
    "Verre|Style|HDR|Langue|Minuteur|Grille|Flash|PHOTO|LIVE|CINÉMA|VIDÉO|Enregistré|Échec|PORTRAIT|XPAN|Exposition|Format|Courbe de zoom|Filigrane|À propos|Qualité|Objectif|Stabiliser",
    "Glas|Stil|HDR|Sprache|Timer|Raster|Blitz|FOTO|LIVE|KINO|VIDEO|Gespeichert|Fehler|PORTRÄT|XPAN|Belichtung|Format|Zoomkurve|Wasserzeichen|Info|Qualität|Objektiv|Stabilisieren",
    "Стекло|Стиль|HDR|Язык|Таймер|Сетка|Вспышка|ФОТО|LIVE|КИНО|ВИДЕО|Сохранено|Ошибка|ПОРТРЕТ|XPAN|Экспозиция|Формат|Кривая зума|Водяной знак|О приложении|Качество|Объектив|Стабилизация"
).map { it.split("|") }

private val PRESETS = listOf("Linear" to floatArrayOf(0f,0f,1f,1f), "Ease" to floatArrayOf(.25f,.1f,.25f,1f),
    "Ease In-Out" to floatArrayOf(.42f,0f,.58f,1f), "Cinematic" to floatArrayOf(.7f,0f,.2f,1f), "Snap" to floatArrayOf(.1f,.9f,.2f,1f))

private class Overlay(c: Context) : View(c) {
    var grid = false; var band = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mask = Path()
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        mask.reset(); mask.addRoundRect(0f, 0f, w, h, 56f, 56f, Path.Direction.CW)
        cv.save(); cv.clipOutPath(mask); cv.drawColor(Color.BLACK); cv.restore() // hanya 4 sudut yang dihitamkan
        if (band > 0f) {
            val side = ((h - w / band) / 2).coerceAtLeast(0f)
            p.color = Color.BLACK; cv.drawRect(0f, 0f, w, side, p); cv.drawRect(0f, h - side, w, h, p)
        }
        if (grid) {
            p.color = 0x66FFFFFF; p.strokeWidth = 2f
            for (i in 1..2) { cv.drawLine(w * i / 3, 0f, w * i / 3, h, p); cv.drawLine(0f, h * i / 3, w, h * i / 3, p) }
        }
    }
}

// editor kurva bezier untuk zoom (seperti graph editor)
private class CurveView(c: Context, val p: FloatArray, val accent: Int) : View(c) {
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = accent }
    private val fp = Paint(Paint.ANTI_ALIAS_FLAG)
    private var drag = -1
    private fun px(v: Float) = v * width
    private fun py(v: Float) = height - v * height
    override fun onDraw(cv: Canvas) {
        fp.style = Paint.Style.FILL; fp.color = 0x22FFFFFF; cv.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fp)
        val path = Path(); path.moveTo(px(0f), py(0f)); path.cubicTo(px(p[0]), py(p[1]), px(p[2]), py(p[3]), px(1f), py(1f))
        pt.strokeWidth = 6f; cv.drawPath(path, pt)
        pt.strokeWidth = 2f
        cv.drawLine(px(0f), py(0f), px(p[0]), py(p[1]), pt); cv.drawLine(px(1f), py(1f), px(p[2]), py(p[3]), pt)
        fp.color = Color.WHITE
        cv.drawCircle(px(p[0]), py(p[1]), 18f, fp); cv.drawCircle(px(p[2]), py(p[3]), 18f, fp)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = (e.x / width).coerceIn(0f, 1f); val y = (1 - e.y / height).coerceIn(0f, 1f)
        if (e.action == MotionEvent.ACTION_DOWN) drag = if (hypot(x - p[0], y - p[1]) < hypot(x - p[2], y - p[3])) 0 else 2
        if (e.action == MotionEvent.ACTION_MOVE && drag >= 0) { p[drag] = x; p[drag + 1] = y; invalidate() }
        parent.requestDisallowInterceptTouchEvent(true); return true
    }
}

class MainActivity : AppCompatActivity() {
    private lateinit var rootFrame: FrameLayout
    private lateinit var preview: PreviewView
    private lateinit var timer: TextView
    private lateinit var overlay: Overlay
    private lateinit var hdrBar: SeekBar
    private lateinit var evBar: SeekBar
    private lateinit var apBar: SeekBar
    private lateinit var thumb: ImageView
    private val pill by lazy { LinearLayout(this) }
    private val liveBadge by lazy { TextView(this) }
    private val lutRow by lazy { LinearLayout(this) }
    private var provider: ProcessCameraProvider? = null
    private var extensions: ExtensionsManager? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var lens = CameraSelector.LENS_FACING_BACK
    private var camId: String? = null
    // mode: 0 foto, 2 sinema, 3 video, 4 potret, 5 xpan
    private var mode = 0
    private var busy = false
    private var theme = 0; private var lut = 0; private var lang = 0
    private var hdr = 0; private var delaySec = 0; private var flash = 0 // 0 mati, 1 nyala, 2 otomatis
    private var live = false; private var liveOk = true; private var ratio = 0; private var aiOn = true; private var cineVideo = true
    private var stabOn = true; private var hq = true; private var wm = false; private var ap = 50
    private var curve = floatArrayOf(.25f, .1f, .25f, 1f)
    private var recStart = 0L
    private var compat = false
    private var zoomAnim: ValueAnimator? = null
    private var zoomChips = listOf<Pair<Float, TextView>>()
    private var lastUri: android.net.Uri? = null
    private var liveRec = false
    private var zoomGoal = 0f; private var zoomCur = 0f; private var zoomLoop = false; private var zoomUi = false
    private val ioPool = Executors.newFixedThreadPool(3)
    private val thumbCache = android.util.LruCache<String, Bitmap>(120)
    private val zoomFrame = object : Choreographer.FrameCallback {
        override fun doFrame(t: Long) {
            val cam = camera
            if (cam == null || zoomGoal <= 0f) { zoomLoop = false; return }
            if (zoomCur <= 0f) zoomCur = cam.cameraInfo.zoomState.value?.zoomRatio ?: zoomGoal
            zoomCur += (zoomGoal - zoomCur) * .22f
            val done = abs(zoomGoal - zoomCur) < .004f
            if (done) zoomCur = zoomGoal
            try { cam.cameraControl.setZoomRatio(zoomCur) } catch (_: Throwable) {}
            if (done) { zoomGoal = 0f; zoomCur = 0f; zoomLoop = false } else Choreographer.getInstance().postFrameCallback(this)
        }
    }
    private fun smoothZoom() { if (!zoomLoop) { zoomLoop = true; Choreographer.getInstance().postFrameCallback(zoomFrame) } }
    private var liveVid: File? = null; private var livePhoto: File? = null
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("glass", MODE_PRIVATE) }
    private val ticker = object : Runnable {
        override fun run() {
            val s = (SystemClock.elapsedRealtime() - recStart) / 1000
            timer.text = "● %02d:%02d".format(s / 60, s % 60)
            handler.postDelayed(this, 500)
        }
    }
    private val perm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it[Manifest.permission.CAMERA] == true) startCamera() else finish()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { prefs.edit().putString("crash", android.util.Log.getStackTraceString(e).take(1800)).commit() } catch (_: Throwable) {}
            old?.uncaughtException(t, e)
        }
        try { setup() } catch (t: Throwable) { showCrash(android.util.Log.getStackTraceString(t)) }
    }

    private fun showCrash(text: String) = try {
        prefs.edit().remove("crash").apply()
        AlertDialog.Builder(this).setTitle("Laporan error (kirim ke developer)")
            .setMessage(text.take(1800)).setPositiveButton("OK", null).show(); Unit
    } catch (_: Throwable) {}

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
    private fun s(i: Int) = TEXT[lang].getOrElse(i) { TEXT[3][i] }
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
    private fun accent() = Color.parseColor(THEMES[theme].accent)
    private fun isVideoMode() = mode == 3 || (mode == 2 && cineVideo)
    private fun save() = prefs.edit().putInt("theme", theme).putInt("lut", lut).putInt("lang", lang)
        .putInt("hdr", hdr).putBoolean("wm", wm).putBoolean("hq2", hq).putBoolean("stab", stabOn)
        .putString("curve", curve.joinToString(",")).apply()

    private fun setup() {
        setContentView(R.layout.activity_main)
        prefs.getString("crash", null)?.let { showCrash(it) }
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        theme = prefs.getInt("theme", 0).coerceIn(THEMES.indices)
        lut = prefs.getInt("lut", 0).coerceIn(LUTS.indices)
        lang = prefs.getInt("lang", 0).coerceIn(LANGS.indices)
        hdr = prefs.getInt("hdr", 0); wm = prefs.getBoolean("wm", false)
        hq = prefs.getBoolean("hq2", false); stabOn = prefs.getBoolean("stab", true)
        prefs.getString("curve", null)?.split(",")?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 4 }?.let { curve = it.toFloatArray() }
        preview = findViewById(R.id.preview); timer = findViewById(R.id.timer)
        rootFrame = preview.parent as FrameLayout
        overlay = Overlay(this)
        rootFrame.addView(overlay, 1, FrameLayout.LayoutParams(preview.layoutParams as FrameLayout.LayoutParams))
        rootFrame.addView(pill, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { topMargin = dp(40); marginStart = dp(16); marginEnd = dp(16) })
        rootFrame.addView(liveBadge.apply { text = "◎"; textSize = 17f; gravity = Gravity.CENTER; visibility = View.GONE },
            FrameLayout.LayoutParams(dp(38), dp(38), Gravity.TOP or Gravity.START).apply { topMargin = dp(106); marginStart = dp(20) })
        hdrBar = seek(100, 100, hdr) { hdr = it }
        evBar = seek(140, 10, 0) { v -> camera?.cameraInfo?.exposureState?.exposureCompensationRange?.let {
            camera?.cameraControl?.setExposureCompensationIndex(it.lower + v) } }
        apBar = seek(100, 100, ap) { ap = it }
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(lutRow) }
        rootFrame.addView(scroll, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = dp(220); marginStart = dp(12) })
        findViewById<View>(R.id.menuBtn).apply { press(this); setOnClickListener { menu() } }
        findViewById<View>(R.id.shutter).apply { press(this); setOnClickListener { onShutter() } }
        findViewById<View>(R.id.flip).apply { press(this); setOnClickListener {
            if (busy || recording != null) return@setOnClickListener
            animate().rotationBy(180f).setDuration(300).start()
            lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
            bind()
        } }
        thumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = glass()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
            }
            clipToOutline = true; press(this); setOnClickListener { openLast() }
        }
        rootFrame.addView(thumb, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM or Gravity.START).apply { marginStart = dp(20); bottomMargin = dp(30) })
        gestures(); loadLast(); buildUi(); applyLut()
        splash()
        val need = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (need.all { granted(it) }) startCamera() else perm.launch(need)
    }

    private fun seek(top: Int, max: Int, init: Int, change: (Int) -> Unit) = SeekBar(this).apply {
        this.max = max; progress = init; visibility = View.GONE
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, v: Int, user: Boolean) { if (user) change(v) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { save(); if (this@apply === hdrBar) { buildUi(); bind() } }
        })
        rootFrame.addView(this, FrameLayout.LayoutParams(-1, dp(40)).apply { topMargin = dp(top) })
    }

    private fun glass() = THEMES[theme].let { t ->
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor(t.a), Color.parseColor(t.b))).apply {
            cornerRadius = dp(t.radius).toFloat(); setStroke(dp(1), Color.parseColor(t.line))
        }
    }

    // efek tekan "liquid": mengecil cepat, lalu melenting kembali + getar halus
    private fun press(v: View) = v.setOnTouchListener { x, e ->
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { x.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                x.animate().cancel(); x.animate().scaleX(.84f).scaleY(.84f).setDuration(110).start() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                x.animate().scaleX(1f).scaleY(1f).setDuration(480).setInterpolator(OvershootInterpolator(3.4f)).start()
        }
        false
    }

    private fun chip(text: String, on: Boolean, click: () -> Unit) = TextView(this).apply {
        this.text = text; textSize = 13f; gravity = Gravity.CENTER
        setTextColor(if (on) accent() else Color.WHITE)
        setPadding(dp(11), dp(8), dp(11), dp(8))
        press(this); setOnClickListener { click() }
        foreground = RippleDrawable(ColorStateList.valueOf(0x66FFFFFF), null, GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(Color.WHITE) })
    }

    private fun pick(title: String, items: List<String>, cur: Int, done: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(items.toTypedArray(), cur) { d, i ->
            d.dismiss(); done(i); save(); buildUi() }.show()
    }

    private fun toggle(v: View) { v.visibility = if (v.visibility == View.GONE) View.VISIBLE else View.GONE }

    private fun buildUi() {
        pill.removeAllViews(); pill.background = null
        liveBadge.background = glass(); liveBadge.setTextColor(accent())
        liveBadge.visibility = if (live && liveOk && mode == 0) View.VISIBLE else View.GONE
        val ci = camera?.cameraInfo
        fun icon(t: String, on: Boolean, f: () -> Unit) =
            pill.addView(chip(t, on, f).apply { textSize = 21f }, LinearLayout.LayoutParams(0, -2, 1f))
        if (ci?.hasFlashUnit() == true) {
            icon(if (flash == 2) "⚡A" else "⚡", flash > 0) { flash = (flash + 1) % 3; applyFlash(); buildUi() }
            pill.getChildAt(pill.childCount - 1).alpha = if (flash == 0) .5f else 1f
        }
        if (mode == 0 && liveOk) icon("◎", live) { live = !live; buildUi(); bind() }
        icon(if (delaySec == 0) "⏱" else "${delaySec}s", delaySec > 0) { delaySec = when (delaySec) { 0 -> 3; 3 -> 10; else -> 0 }; buildUi() }
        if (mode == 2 || mode == 4) icon("AI", aiOn) { aiOn = !aiOn; buildUi() }
        if (mode == 2) icon(if (cineVideo) "🎥" else "📷", false) {
            cineVideo = !cineVideo; apBar.visibility = if (cineVideo) View.GONE else View.VISIBLE; buildUi(); bind() }
        icon(if (ratio == 0) "3:4" else "9:16", false) { ratio = 1 - ratio; buildUi(); bind() }

        lutRow.removeAllViews()
        LUTS.forEachIndexed { i, l -> lutRow.addView(chip(l.first, lut == i) { lut = i; save(); applyLut(); buildUi() }.apply {
            textSize = 12f; background = glass() }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) }) }

        val modes = findViewById<LinearLayout>(R.id.modeRow)
        modes.removeAllViews(); modes.background = glass()
        for (i in listOf(4, 0, 5, 2, 3)) modes.addView(chip(s(if (i == 4) 13 else if (i == 5) 14 else 7 + i), mode == i) {
            if (mode != i && !busy && recording == null) {
                mode = i
                overlay.band = if (i == 5) 65f / 24f else 0f; overlay.invalidate()
                apBar.visibility = if (i == 4 || (i == 2 && !cineVideo)) View.VISIBLE else View.GONE
                buildUi(); bind()
            }
        }.apply { textSize = 11f; setPadding(dp(9), dp(8), dp(9), dp(8)) })
        findViewById<View>(R.id.flip).background = glass(); findViewById<View>(R.id.menuBtn).background = glass()
        buildZoom()
    }

    private fun menu() {
        val dim = FrameLayout(this).apply { setBackgroundColor(0xAA000000.toInt()); isClickable = true; tag = "ov" }
        dim.setOnClickListener { rootFrame.removeView(dim) }
        val grid = GridLayout(this).apply { columnCount = 3; background = glass(); setPadding(dp(14), dp(14), dp(14), dp(14)) }
        fun tile(icon: String, label: String, on: Boolean, act: () -> Unit) {
            val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(10), dp(8), dp(10), dp(8)); minimumWidth = dp(88) }
            v.addView(TextView(this).apply { text = icon; textSize = 19f; gravity = Gravity.CENTER
                setTextColor(if (on) accent() else Color.WHITE); background = glass() }, LinearLayout.LayoutParams(dp(56), dp(56)))
            v.addView(TextView(this).apply { text = label; textSize = 10f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); maxLines = 2 })
            v.setOnClickListener { rootFrame.removeView(dim); act() }
            grid.addView(v)
        }
        tile("◍", s(21), camId != null) { layerDialog() }
        if (camera?.cameraInfo?.exposureState?.isExposureCompensationSupported == true) tile("±", s(15), false) { toggle(evBar) }
        tile("HDR", "${s(2)} ${hdr}%", hdr > 0) {
            val v = listOf(0, 25, 50, 75, 100)
            pick("${s(2)} Layer", listOf("Off", "Lembut 25%", "Sedang 50%", "Kuat 75%", "Maks 100%"), v.indexOf(hdr)) {
                hdr = v[it]; hdrBar.progress = hdr; hdrBar.visibility = if (hdr > 0) View.VISIBLE else View.GONE; bind() }
        }
        tile("#", s(5), overlay.grid) { overlay.grid = !overlay.grid; overlay.invalidate() }
        tile("◐", s(1), lut > 0) { pick(s(1), LUTS.map { it.first }, lut) { lut = it; applyLut() } }
        tile("◇", s(0), false) { pick(s(0), THEMES.map { it.name }, theme) { theme = it } }
        tile("∿", s(17), false) { curveDialog() }
        tile("▣", s(18), wm) { wm = !wm; save() }
        tile("HD", s(20) + if (hq) " 4K" else " FHD", hq) { hq = !hq; save(); bind() }
        tile("A文", s(3), false) { pick(s(3), LANGS, lang) { lang = it } }
        tile("≋", s(22), stabOn) { stabOn = !stabOn; save(); bind() }
        tile("ⓘ", s(19), false) { about() }
        dim.addView(grid, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        rootFrame.addView(dim)
    }

    private fun curveDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), 0) }
        val cv = CurveView(this, curve, accent())
        box.addView(cv, LinearLayout.LayoutParams(-1, dp(200)))
        PRESETS.forEach { (n, v) -> box.addView(chip(n, false) { v.copyInto(curve); cv.invalidate() }) }
        AlertDialog.Builder(this).setTitle(s(17)).setView(box).setPositiveButton("OK", null)
            .setOnDismissListener { save() }.show()
    }

    private fun about() = AlertDialog.Builder(this).setTitle("GlassCam 3.0")
        .setMessage("Dibuat oleh Fauzii & Renzz").setPositiveButton("OK", null)
        .setNeutralButton("▶") { _, _ -> splash() }.show()

    private fun splash() {
        val box = FrameLayout(this).apply { setBackgroundColor(0xFF0B0D16.toInt()); isClickable = true }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; alpha = 0f; scaleX = .8f; scaleY = .8f }
        col.addView(TextView(this).apply { text = "◉"; textSize = 64f; setTextColor(accent()); gravity = Gravity.CENTER })
        col.addView(TextView(this).apply { text = "GlassCam"; textSize = 30f; setTextColor(Color.WHITE); letterSpacing = .3f; gravity = Gravity.CENTER })
        val dev = TextView(this).apply { text = "Fauzii & Renzz"; textSize = 17f; letterSpacing = .2f; gravity = Gravity.CENTER; setPadding(0, dp(14), 0, 0) }
        val sh = LinearGradient(0f, 0f, 300f, 0f, intArrayOf(0xFF777777.toInt(), Color.WHITE, accent(), 0xFF777777.toInt()), null, Shader.TileMode.MIRROR)
        dev.paint.shader = sh; col.addView(dev)
        box.addView(col, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); rootFrame.addView(box)
        col.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(900).start()
        ValueAnimator.ofFloat(0f, 1f).apply { duration = 1400; repeatCount = 1
            addUpdateListener { sh.setLocalMatrix(Matrix().apply { setTranslate(it.animatedValue as Float * 600f, 0f) }); dev.invalidate() }; start() }
        handler.postDelayed({ box.animate().alpha(0f).setDuration(500).withEndAction { rootFrame.removeView(box) }.start() }, 2400)
    }

    private fun lbl(v: Float) = if (v < .95f) "%.1f".format(v).replace('.', ',') else "${v.toInt()}"

    private fun buildZoom() {
        val row = findViewById<LinearLayout>(R.id.zoomRow)
        row.removeAllViews(); row.background = glass(); zoomChips = emptyList()
        val z = camera?.cameraInfo?.zoomState?.value ?: return
        zoomChips = ((if (z.minZoomRatio < .95f) listOf(z.minZoomRatio) else listOf()) +
            listOf(1f, 2f, 3f, 5f, 10f).filter { it <= z.maxZoomRatio }).map { v ->
            val c = chip(lbl(v), false) { zoomTo(v) }.apply { minWidth = dp(44) }; row.addView(c); v to c }
        updateZoom()
    }

    private fun updateZoom() {
        val z = camera?.cameraInfo?.zoomState?.value ?: return
        zoomChips.forEach { (v, c) ->
            val on = abs(z.zoomRatio - v) < .15f
            val t = if (on) "%.1f×".format(z.zoomRatio) else lbl(v)
            if (c.text.toString() != t) c.text = t
            c.setTextColor(if (on) accent() else Color.WHITE)
        }
    }

    private fun wantCompat() = lut > 0 && !isVideoMode()
    private fun lutPaint(on: Boolean) = preview.setLayerType(if (on) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE,
        if (on) Paint().apply { colorFilter = ColorMatrixColorFilter(LUTS[lut].second) } else null)

    private fun applyLut() { if (wantCompat() != compat) bind() else lutPaint(compat) }

    private fun applyFlash() {
        imageCapture?.flashMode = when (flash) { 1 -> ImageCapture.FLASH_MODE_ON; 2 -> ImageCapture.FLASH_MODE_AUTO; else -> ImageCapture.FLASH_MODE_OFF }
        try { camera?.cameraControl?.enableTorch(isVideoMode() && flash == 1) } catch (_: Throwable) {}
    }

    private fun gestures() {
        val pinch = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean {
                val z = camera?.cameraInfo?.zoomState?.value ?: return true
                zoomAnim?.cancel()
                zoomGoal = ((if (zoomGoal > 0f) zoomGoal else z.zoomRatio) * d.scaleFactor).coerceIn(z.minZoomRatio, z.maxZoomRatio)
                smoothZoom()
                return true
            }
        })
        val tap = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                val pt = preview.meteringPointFactory.createPoint(e.x, e.y)
                camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(pt).build())
                return true
            }
        })
        preview.setOnTouchListener { _, e -> pinch.onTouchEvent(e); if (e.pointerCount == 1) tap.onTouchEvent(e); true }
    }

    // zoom mengikuti kurva bezier buatan sendiri
    private fun zoomTo(target: Float) {
        val cam = camera ?: return
        val from = cam.cameraInfo.zoomState.value?.zoomRatio ?: return
        zoomAnim?.cancel()
        zoomGoal = 0f
        val ip = PathInterpolator(curve[0], curve[1], curve[2], curve[3])
        zoomAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 650; interpolator = ip
            addUpdateListener { cam.cameraControl.setZoomRatio(from * (target / from).pow(it.animatedValue as Float)) }
            start()
        }
    }

    private fun lenses(): List<Pair<String, String>> {
        val p = provider ?: return emptyList()
        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return p.availableCameraInfos.mapNotNull { ci ->
            try {
                val id = Camera2CameraInfo.from(ci).cameraId
                val ch = cm.getCameraCharacteristics(id)
                if (ch.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) null else {
                    val f = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                    val sz = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                    if (f == null || sz == null) null else id to "${(f * 43.27f / hypot(sz.width, sz.height)).roundToInt()}mm (id $id)"
                }
            } catch (_: Throwable) { null }
        }
    }

    private fun eqMm(): Float? = try {
        val id = Camera2CameraInfo.from(camera!!.cameraInfo).cameraId
        val ch = (getSystemService(Context.CAMERA_SERVICE) as CameraManager).getCameraCharacteristics(id)
        val f = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
        val sz = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        if (f == null || sz == null) null else f * 43.27f / hypot(sz.width, sz.height)
    } catch (_: Throwable) { null }

    // daftar "layer" lensa: kamera fisik + panjang fokus ekuivalen 13–200mm (yang masuk jangkauan zoom HP)
    private fun layerDialog() {
        val z = camera?.cameraInfo?.zoomState?.value ?: return toast("—")
        val names = ArrayList<String>(); val acts = ArrayList<() -> Unit>()
        val ls = lenses()
        if (ls.size > 1) ls.forEach { (id, lb) -> names.add("◍ $lb"); acts.add { camId = id; bind() } }
        val eq = eqMm()
        if (eq != null) listOf(13, 16, 24, 28, 35, 50, 70, 85, 105, 135, 200).forEach { mm ->
            val r = mm / eq
            if (r >= z.minZoomRatio * .98f && r <= z.maxZoomRatio) { names.add("${mm}mm  ·  ${"%.1f".format(r)}×"); acts.add { zoomTo(r) } }
        }
        if (names.isEmpty()) toast("—") else pick(s(21), names, -1) { acts[it]() }
    }

    private fun startCamera() {
        val f = ProcessCameraProvider.getInstance(this)
        f.addListener({
            try {
                val p = f.get(); provider = p; bind()
                val x = ExtensionsManager.getInstanceAsync(this, p)
                x.addListener({ try { extensions = x.get(); if (hdr > 0) bind() } catch (_: Exception) {} }, ContextCompat.getMainExecutor(this))
            } catch (e: Exception) { toast("${s(12)}: ${e.message}") }
        }, ContextCompat.getMainExecutor(this))
    }

    // stabilisasi video: EIS + OIS (bila HP mendukung)
    private fun <T> stab(b: ExtendableBuilder<T>) {
        try {
            val e = Camera2Interop.Extender(b)
            e.setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON)
        } catch (_: Throwable) {}
    }

    private fun recorder(q: Quality, st: Boolean): VideoCapture<Recorder> {
        val b = VideoCapture.Builder(Recorder.Builder()
            .setQualitySelector(QualitySelector.from(q, FallbackStrategy.lowerQualityOrHigherThan(Quality.HD))).build())
        b.setTargetFrameRate(android.util.Range(30, 30))
        if (st && stabOn) stab(b)
        return b.build()
    }

    private fun sel(full: Boolean) = ResolutionSelector.Builder()
        .setAspectRatioStrategy(if (ratio == 0) AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY else AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
        .setResolutionStrategy(if (full) ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY else
            ResolutionStrategy(android.util.Size(1920, if (ratio == 0) 1440 else 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()

    private fun baseSelector(): CameraSelector {
        val b = CameraSelector.Builder().requireLensFacing(lens)
        val id = camId
        if (id != null && lens == CameraSelector.LENS_FACING_BACK)
            b.addCameraFilter { l -> l.filter { Camera2CameraInfo.from(it).cameraId == id }.ifEmpty { l } }
        return b.build()
    }

    private fun bind() {
        val p = provider ?: return
        if (busy || recording != null) return
        zoomAnim?.cancel()
        camera?.cameraInfo?.zoomState?.removeObservers(this)
        p.unbindAll(); imageCapture = null; videoCapture = null
        compat = wantCompat(); lutPaint(compat)
        preview.implementationMode = if (compat) PreviewView.ImplementationMode.COMPATIBLE else PreviewView.ImplementationMode.PERFORMANCE
        val eff = if (mode == 0 && live && liveOk) 1 else if (mode == 2 && !cineVideo) 4 else mode
        val pb = Preview.Builder().setResolutionSelector(sel(false))
        if (eff == 2 || eff == 3) {
            if (stabOn) stab(pb)
            pb.setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy(android.util.Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build())
        }
        val prev = pb.build().also { it.setSurfaceProvider(preview.surfaceProvider) }
        var selector = try { baseSelector() } catch (_: Throwable) { CameraSelector.Builder().requireLensFacing(lens).build() }
        fun photo() = ImageCapture.Builder().setResolutionSelector(sel(true)).setJpegQuality(100)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
        fun photoLive() = ImageCapture.Builder().setJpegQuality(100).setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(ResolutionStrategy(android.util.Size(4000, 3000), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()).build()
        try {
            camera = when (eff) {
                1 -> try {
                    imageCapture = photoLive(); videoCapture = recorder(Quality.HD, false)
                    p.bindToLifecycle(this, selector, prev, imageCapture!!, videoCapture!!)
                } catch (e: Exception) {
                    p.unbindAll(); videoCapture = null; liveOk = false; live = false; imageCapture = photo()
                    p.bindToLifecycle(this, selector, prev, imageCapture!!)
                }
                2, 3 -> {
                    videoCapture = recorder(if (hq) Quality.UHD else Quality.FHD, true)
                    p.bindToLifecycle(this, selector, prev, videoCapture!!)
                }
                else -> {
                    val x = extensions
                    if (hdr > 0 && x != null && x.isExtensionAvailable(selector, ExtensionMode.HDR))
                        selector = x.getExtensionEnabledCameraSelector(selector, ExtensionMode.HDR)
                    imageCapture = photo()
                    p.bindToLifecycle(this, selector, prev, imageCapture!!)
                }
            }
            applyFlash()
            camera?.cameraInfo?.exposureState?.exposureCompensationRange?.let { evBar.max = it.upper - it.lower; evBar.progress = -it.lower }
            buildUi()
            camera?.cameraInfo?.zoomState?.observe(this) {
                if (!zoomUi) { zoomUi = true; handler.postDelayed({ zoomUi = false; updateZoom() }, 90) } }
        } catch (e: Exception) { camera = null; toast("${s(12)}: ${e.message}") }
    }

    override fun onKeyDown(code: Int, e: KeyEvent): Boolean {
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return super.onKeyDown(code, e)
        if (e.repeatCount == 0) onShutter()
        return true
    }

    private fun onShutter() {
        if (camera == null) return
        if (recording != null && isVideoMode()) { recording?.stop(); recording = null; return }
        if (busy) return
        busy = true
        countdown(delaySec)
    }

    private fun countdown(n: Int) {
        if (n > 0) {
            timer.visibility = View.VISIBLE; timer.text = "$n"
            handler.postDelayed({ countdown(n - 1) }, 1000); return
        }
        timer.visibility = View.GONE
        try {
            when {
                isVideoMode() -> { busy = false; record(null) }
                mode == 0 && live && liveOk && videoCapture != null -> {
                    liveVid = null; livePhoto = null; liveRec = true
                    record(File(cacheDir, "live_${System.currentTimeMillis()}.mp4"))
                    handler.postDelayed({ takePhoto(false, true) }, 1500)
                    handler.postDelayed({ if (busy && liveRec) { busy = false; liveRec = false; livePhoto = null; liveVid = null; toast(s(12)) } }, 15000)
                    handler.postDelayed({ recording?.stop(); recording = null }, 3000)
                }
                else -> takePhoto(true, false)
            }
        } catch (t: Throwable) { busy = false; toast("${s(12)}: ${t.message}") }
    }

    private fun values(name: String, mime: String, dir: String) = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/GlassCam")
    }

    private fun takePhoto(release: Boolean, isLive: Boolean) {
        val ic = imageCapture ?: run { busy = false; return }
        val tmp = File(cacheDir, "shot_${System.currentTimeMillis()}.jpg")
        preview.animate().alpha(.4f).setDuration(70).withEndAction { preview.animate().alpha(1f).duration = 120 }
        ic.takePicture(ImageCapture.OutputFileOptions.Builder(tmp).build(), worker, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                if (isLive) { livePhoto = tmp; finishLive() } else {
                    val ok = try { val u = export(tmp, null); runOnUiThread { setThumb(u) }; true } catch (t: Throwable) { false }
                    tmp.delete(); done(if (ok) s(11) else s(12))
                }
            }
            override fun onError(e: ImageCaptureException) { if (isLive) busy = false; done("${s(12)}: ${e.message}") }
            fun done(msg: String) = runOnUiThread { if (release) busy = false; toast(msg) }
        })
    }

    // foto + video 3 detik digabung jadi satu file Motion Photo (MVIMG_*.jpg)
    private fun finishLive() {
        val ph = livePhoto; val v = liveVid
        if (ph == null || v == null) return
        livePhoto = null; liveVid = null
        worker.execute {
            val ok = try { val u = export(ph, v); runOnUiThread { setThumb(u) }; true } catch (t: Throwable) { false }
            ph.delete(); v.delete()
            runOnUiThread { busy = false; liveRec = false; toast(if (ok) s(11) else s(12)) }
        }
    }

    private fun motion(jpg: ByteArray, mp4: ByteArray): ByteArray {
        val n = mp4.size
        val xmp = "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">" +
            "<rdf:Description rdf:about=\"\" xmlns:GCamera=\"http://ns.google.com/photos/1.0/camera/\" " +
            "xmlns:Container=\"http://ns.google.com/photos/1.0/container/\" xmlns:Item=\"http://ns.google.com/photos/1.0/container/item/\" " +
            "GCamera:MotionPhoto=\"1\" GCamera:MotionPhotoVersion=\"1\" GCamera:MotionPhotoPresentationTimestampUs=\"1500000\" " +
            "GCamera:MicroVideo=\"1\" GCamera:MicroVideoVersion=\"1\" GCamera:MicroVideoOffset=\"$n\" GCamera:MicroVideoPresentationTimestampUs=\"1500000\">" +
            "<Container:Directory><rdf:Seq><rdf:li rdf:parseType=\"Resource\"><Container:Item Item:Mime=\"image/jpeg\" Item:Semantic=\"Primary\" Item:Length=\"0\" Item:Padding=\"0\"/></rdf:li>" +
            "<rdf:li rdf:parseType=\"Resource\"><Container:Item Item:Mime=\"video/mp4\" Item:Semantic=\"MotionPhoto\" Item:Length=\"$n\" Item:Padding=\"0\"/></rdf:li>" +
            "</rdf:Seq></Container:Directory></rdf:Description></rdf:RDF></x:xmpmeta>"
        val body = ("http://ns.adobe.com/xap/1.0/\u0000" + xmp).toByteArray(Charsets.UTF_8)
        val at = if ((jpg[2].toInt() and 255) == 0xFF && (jpg[3].toInt() and 255) == 0xE1) 4 + ((jpg[4].toInt() and 255) shl 8 or (jpg[5].toInt() and 255)) else 2
        val o = ByteArrayOutputStream(jpg.size + n + body.size + 8)
        o.write(jpg, 0, at); o.write(0xFF); o.write(0xE1); o.write((body.size + 2) shr 8); o.write((body.size + 2) and 255)
        o.write(body); o.write(jpg, at, jpg.size - at); o.write(mp4)
        return o.toByteArray()
    }

    private fun export(file: File, mp4: File?): android.net.Uri {
        val needs = lut != 0 || hdr != 0 || wm || mode != 0
        val md = mode; val m = LUTS[lut].second; val amt = hdr / 100f; val stamp = wm; val apv = ap; val ai = aiOn
        var bytes = if (!needs) file.readBytes() else ByteArrayOutputStream().also { bo ->
            val bm = process(file, m, amt, md, stamp, apv, ai); bm.compress(Bitmap.CompressFormat.JPEG, 100, bo); bm.recycle() }.toByteArray()
        if (mp4 != null) bytes = motion(bytes, mp4.readBytes())
        val name = (if (mp4 != null) "MVIMG_" else "GLASS_") + System.currentTimeMillis() + ".jpg"
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values(name, "image/jpeg", "Pictures")) ?: error("MediaStore")
        try { contentResolver.openOutputStream(uri)!!.use { it.write(bytes) } }
        catch (t: Throwable) { contentResolver.delete(uri, null, null); throw t }
        return uri
    }

    // AI: ML Kit memisahkan orang dari latar; kalau gagal, jatuh ke blur radial
    private fun aiMask(bm: Bitmap): Bitmap? = try {
        val sc = min(1f, 768f / max(bm.width, bm.height))
        val small = if (sc < 1f) Bitmap.createScaledBitmap(bm, max(1, (bm.width * sc).toInt()), max(1, (bm.height * sc).toInt()), true) else bm
        val seg = Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build())
        val m = Tasks.await(seg.process(InputImage.fromBitmap(small, 0)))
        val buf = m.buffer
        val px = IntArray(m.width * m.height) { val c = buf.float; ((((c - .35f) / .3f).coerceIn(0f, 1f)) * 255).toInt() shl 24 }
        seg.close()
        Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888)
    } catch (_: Throwable) { null }

    private fun portrait(bm: Bitmap, strength: Int, ai: Boolean): Bitmap {
        val w = bm.width; val h = bm.height
        val k = 6 + strength / 6
        var blur = bm; var cw = w; var ch = h
        while (cw / 2 >= w / k && cw > 16) { cw /= 2; ch /= 2; blur = Bitmap.createScaledBitmap(blur, cw, ch, true) }
        while (cw < w) { cw = min(w, cw * 2); ch = if (cw == w) h else ch * 2; blur = Bitmap.createScaledBitmap(blur, cw, ch, true) }
        val out = blur.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val layer = c.saveLayer(null, null)
        c.drawBitmap(bm, 0f, 0f, null)
        val mk = if (ai) aiMask(bm) else null
        val mp = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        if (mk != null) c.drawBitmap(mk, null, Rect(0, 0, w, h), mp) else {
            mp.shader = RadialGradient(w / 2f, h * .45f, max(w, h) * .55f, intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, .4f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), mp)
        }
        c.restoreToCount(layer)
        return out
    }

    private fun process(file: File, matrix: ColorMatrix, amount: Float, md: Int, stamp: Boolean, apv: Int, ai: Boolean): Bitmap {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        var sample = 1
        while (o.outWidth.toLong() * o.outHeight / (sample * sample) > 24_000_000) sample *= 2
        val src = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })!!
        val deg = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }
        val turned = Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(deg) }, true)
        var r = Bitmap.createBitmap(turned.width, turned.height, Bitmap.Config.ARGB_8888)
        Canvas(r).drawBitmap(turned, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(matrix).apply { if (amount > 0) postConcat(ColorMatrix().apply { setSaturation(1f + amount * .3f) }) }) })
        turned.recycle(); if (src !== turned) src.recycle()
        if (amount > 0) { // kurva global: bayangan terangkat, highlight terjaga, tanpa kotak-kotak
            val c = IntArray(256) { val g = (it / 255f).pow(1f - .3f * amount); (g * 255f + amount * .14f * 255f * sin(2 * PI * g.toDouble()).toFloat()).roundToInt().coerceIn(0, 255) }
            val row = IntArray(r.width)
            for (y in 0 until r.height) {
                r.getPixels(row, 0, r.width, 0, y, r.width, 1)
                for (x in row.indices) { val v = row[x]; row[x] = Color.rgb(c[v shr 16 and 255], c[v shr 8 and 255], c[v and 255]) }
                r.setPixels(row, 0, r.width, 0, y, r.width, 1)
            }
        }
        if (md == 5) { val bh = (r.width * 24f / 65f).toInt().coerceAtLeast(1)
            if (bh < r.height) r = Bitmap.createBitmap(r, 0, (r.height - bh) / 2, r.width, bh) }
        if (md == 4 || md == 2) r = portrait(r, apv, ai)
        if (stamp) {
            if (!r.isMutable) r = r.copy(Bitmap.Config.ARGB_8888, true)
            val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = r.width / 30f; setShadowLayer(6f, 0f, 0f, Color.BLACK) }
            Canvas(r).drawText("GlassCam · Fauzii & Renzz", r.width / 40f, r.height - r.width / 40f, t)
        }
        return r
    }

    private fun setThumb(u: android.net.Uri) {
        lastUri = u
        worker.execute { try {
            val bm = contentResolver.loadThumbnail(u, android.util.Size(200, 200), null)
            runOnUiThread { thumb.setImageBitmap(bm) }
        } catch (_: Throwable) {} }
    }

    private fun loadLast() = worker.execute { try {
        val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        contentResolver.query(base, arrayOf(MediaStore.Images.Media._ID), "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("Pictures/GlassCam%"), "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
            if (c.moveToFirst()) { val u = ContentUris.withAppendedId(base, c.getLong(0)); runOnUiThread { setThumb(u) } }
        }
    } catch (_: Throwable) {} }

    private fun openLast() = gallery()

    override fun onBackPressed() {
        val t = rootFrame.getChildAt(rootFrame.childCount - 1)
        if (t?.tag == "ov") rootFrame.removeView(t) else super.onBackPressed()
    }

    private class Item(val uri: android.net.Uri, val video: Boolean, val name: String)

    private fun listMedia(): List<Item> {
        val out = ArrayList<Pair<Long, Item>>()
        fun q(base: android.net.Uri, video: Boolean, path: String) {
            contentResolver.query(base, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED),
                "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf(path), null)?.use { c ->
                while (c.moveToNext()) out.add(c.getLong(2) to Item(ContentUris.withAppendedId(base, c.getLong(0)), video, c.getString(1) ?: ""))
            }
        }
        try { q(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, "Pictures/GlassCam%"); q(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, "Movies/GlassCam%") } catch (_: Throwable) {}
        return out.sortedByDescending { it.first }.map { it.second }
    }

    private fun gallery() {
        val box = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); isClickable = true; tag = "ov"; alpha = 0f; animate().alpha(1f).setDuration(240).start() }
        val title = TextView(this).apply { text = "GlassCam"; textSize = 20f; setTextColor(Color.WHITE) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(chip("←", false) { rootFrame.removeView(box) }.apply { textSize = 24f }); bar.addView(title)
        box.addView(bar, FrameLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(36); marginStart = dp(8) })
        val grid = GridView(this).apply { numColumns = 3; horizontalSpacing = dp(3); verticalSpacing = dp(3); clipToPadding = false; setPadding(dp(3), 0, dp(3), dp(24)) }
        box.addView(grid, FrameLayout.LayoutParams(-1, -1).apply { topMargin = dp(96) })
        rootFrame.addView(box)
        ioPool.execute {
            val items = listMedia()
            runOnUiThread {
                title.text = "GlassCam  ·  ${items.size}"
                if (items.isEmpty()) box.addView(TextView(this).apply { text = "◎"; textSize = 40f; setTextColor(Color.GRAY) }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
                grid.adapter = object : BaseAdapter() {
                    override fun getCount() = items.size
                    override fun getItem(i: Int) = items[i]
                    override fun getItemId(i: Int) = i.toLong()
                    override fun getView(i: Int, v: View?, parent: ViewGroup?): View {
                        val cell = (v as? FrameLayout) ?: FrameLayout(this@MainActivity).apply {
                            layoutParams = AbsListView.LayoutParams(-1, (resources.displayMetrics.widthPixels - dp(12)) / 3)
                            setBackgroundColor(0xFF1A1A1A.toInt())
                            addView(ImageView(this@MainActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP }, FrameLayout.LayoutParams(-1, -1))
                            addView(TextView(this@MainActivity).apply { textSize = 15f; setTextColor(Color.WHITE); setShadowLayer(5f, 0f, 0f, Color.BLACK) },
                                FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { topMargin = dp(5); marginStart = dp(7) })
                        }
                        val iv = cell.getChildAt(0) as ImageView; val badge = cell.getChildAt(1) as TextView
                        val m = items[i]; val key = m.uri.toString()
                        badge.text = if (m.name.startsWith("MVIMG_")) "◎" else if (m.video) "▶" else ""
                        iv.tag = key; iv.setImageBitmap(thumbCache.get(key))
                        if (thumbCache.get(key) == null) ioPool.execute { try {
                            val bm = contentResolver.loadThumbnail(m.uri, android.util.Size(320, 320), null)
                            thumbCache.put(key, bm); runOnUiThread { if (iv.tag == key) iv.setImageBitmap(bm) }
                        } catch (_: Throwable) {} }
                        return cell
                    }
                }
                grid.setOnItemClickListener { _, _, i, _ -> viewer(items, i, box) }
            }
        }
    }

    private fun viewer(items: List<Item>, start: Int, galleryBox: FrameLayout) {
        var idx = start
        val v = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); isClickable = true; tag = "ov"; alpha = 0f; animate().alpha(1f).setDuration(200).start() }
        val img = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        val vid = VideoView(this).apply { visibility = View.GONE }
        val count = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f }
        v.addView(img, FrameLayout.LayoutParams(-1, -1)); v.addView(vid, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        v.addView(count, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(44) })
        val liveBtn = chip("◎", true) {}.apply { textSize = 20f }
        fun cur() = items[idx]
        fun play(u: android.net.Uri) {
            img.visibility = View.GONE; vid.visibility = View.VISIBLE; vid.setVideoURI(u)
            vid.setOnCompletionListener { if (cur().name.startsWith("MVIMG_")) { vid.visibility = View.GONE; img.visibility = View.VISIBLE } }
            vid.start()
        }
        fun load() {
            vid.stopPlayback(); vid.visibility = View.GONE; img.visibility = View.VISIBLE; img.setImageBitmap(null)
            val m = cur(); count.text = "${idx + 1} / ${items.size}"
            liveBtn.visibility = if (m.name.startsWith("MVIMG_")) View.VISIBLE else View.GONE
            if (m.video) play(m.uri) else ioPool.execute { try {
                val bm = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, m.uri)) { d, info, _ ->
                    d.setTargetSampleSize(max(1, max(info.size.width, info.size.height) / 2048)) }
                runOnUiThread { if (cur() === m) img.setImageBitmap(bm) }
            } catch (_: Throwable) { runOnUiThread { toast(s(12)) } } }
        }
        liveBtn.setOnClickListener { val m = cur(); ioPool.execute { try {
            val b = contentResolver.openInputStream(m.uri)!!.use { it.readBytes() }
            var at = -1
            for (i in b.size - 4 downTo 4) if (b[i] == 'f'.code.toByte() && b[i + 1] == 't'.code.toByte() && b[i + 2] == 'y'.code.toByte() && b[i + 3] == 'p'.code.toByte()) { at = i - 4; break }
            val f = File(cacheDir, "play.mp4"); f.writeBytes(b.copyOfRange(at, b.size))
            runOnUiThread { play(android.net.Uri.fromFile(f)) }
        } catch (_: Throwable) { runOnUiThread { toast(s(12)) } } } }
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (abs(vx) < 900 || abs(vx) < abs(vy)) return false
                val n = idx + if (vx < 0) 1 else -1
                if (n in items.indices) { idx = n; load() }
                return true
            }
        })
        v.setOnTouchListener { _, e -> gd.onTouchEvent(e) }
        val row = LinearLayout(this).apply { background = glass(); setPadding(dp(8), dp(4), dp(8), dp(4)) }
        row.addView(chip("✕", false) { rootFrame.removeView(v) }.apply { textSize = 20f })
        row.addView(liveBtn)
        row.addView(chip("⤴", false) {
            val m = cur()
            try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(contentResolver.getType(m.uri) ?: "image/jpeg")
                .putExtra(Intent.EXTRA_STREAM, m.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)) } catch (_: Throwable) { toast(s(12)) }
        }.apply { textSize = 20f })
        row.addView(chip("🗑", false) {
            try { contentResolver.delete(cur().uri, null, null); rootFrame.removeView(v); rootFrame.removeView(galleryBox); loadLast(); gallery() } catch (_: Throwable) { toast(s(12)) }
        }.apply { textSize = 20f })
        v.addView(row, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(36) })
        rootFrame.addView(v); load()
    }

    private fun record(f: File?) {
        val vc = videoCapture ?: return
        try {
            val pr0 = if (f != null) vc.output.prepareRecording(this, FileOutputOptions.Builder(f).build())
            else vc.output.prepareRecording(this, MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                .setContentValues(values("GLASS_${System.currentTimeMillis()}.mp4", "video/mp4", "Movies")).build())
            val pr = if (granted(Manifest.permission.RECORD_AUDIO)) pr0.withAudioEnabled() else pr0
            recording = pr.start(ContextCompat.getMainExecutor(this)) { ev ->
                if (ev is VideoRecordEvent.Start && f == null) {
                    recStart = SystemClock.elapsedRealtime(); timer.visibility = View.VISIBLE; handler.post(ticker)
                } else if (ev is VideoRecordEvent.Finalize) {
                    recording = null
                    if (f != null) { if (ev.hasError()) { busy = false; toast(s(12)) } else { liveVid = f; finishLive() } }
                    else {
                        handler.removeCallbacks(ticker); timer.visibility = View.GONE
                        toast(if (ev.hasError()) s(12) else s(11))
                        if (!ev.hasError()) setThumb(ev.outputResults.outputUri)
                    }
                }
            }
        } catch (e: Exception) { busy = false; toast("${s(12)}: ${e.message}") }
    }

    override fun onStop() {
        handler.removeCallbacksAndMessages(null)
        recording?.stop(); recording = null; busy = false; timer.visibility = View.GONE
        super.onStop()
    }

    override fun onDestroy() { worker.shutdown(); super.onDestroy() }
}
