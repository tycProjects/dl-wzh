package com.example.glasscam

import android.Manifest
import android.animation.ValueAnimator
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import android.view.Gravity
import android.view.ScaleGestureDetector
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var preview: PreviewView
    private lateinit var timer: TextView
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var lens = CameraSelector.LENS_FACING_BACK
    private var videoMode = false
    private var zoomAnim: ValueAnimator? = null
    private val zoomButtons = mutableListOf<Pair<Float, TextView>>()
    private val modeButtons = mutableListOf<TextView>()
    private val ticker = object : Runnable {
        override fun run() {
            val s = (SystemClock.elapsedRealtime() - recStart) / 1000
            timer.text = "● %02d:%02d".format(s / 60, s % 60)
            timer.postDelayed(this, 500)
        }
    }
    private var recStart = 0L

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { if (it[Manifest.permission.CAMERA] == true) startCamera() else finish() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(R.layout.activity_main)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        preview = findViewById(R.id.preview)
        timer = findViewById(R.id.timer)
        buildPills()
        findViewById<View>(R.id.shutter).setOnClickListener { onShutter() }
        findViewById<View>(R.id.flip).setOnClickListener {
            lens = if (lens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT
                   else CameraSelector.LENS_FACING_BACK
            bind()
        }
        val pinch = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean {
                val z = camera?.cameraInfo?.zoomState?.value?.zoomRatio ?: return true
                setZoom(z * d.scaleFactor, animate = false); return true
            }
        })
        preview.setOnTouchListener { v, e -> pinch.onTouchEvent(e); if (e.action == android.view.MotionEvent.ACTION_UP) v.performClick(); true }

        val need = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (need.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) startCamera()
        else permLauncher.launch(need)
    }

    private fun pill(text: String): TextView = TextView(this).apply {
        this.text = text; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
        setPadding(dp(14), dp(9), dp(14), dp(9))
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildPills() {
        val zr = findViewById<LinearLayout>(R.id.zoomRow)
        listOf(0.6f, 1f, 2f, 3f, 5f).forEach { z ->
            val t = pill(if (z < 1f) "0,6" else "${z.toInt()}×")
            t.setOnClickListener { setZoom(z, animate = true) }
            zr.addView(t); zoomButtons += z to t
        }
        val mr = findViewById<LinearLayout>(R.id.modeRow)
        listOf("FOTO", "VIDEO").forEachIndexed { i, name ->
            val t = pill(name)
            t.setOnClickListener { if (recording == null) { videoMode = i == 1; refreshModes(); bind() } }
            mr.addView(t); modeButtons += t
        }
        refreshModes()
    }

    private fun refreshModes() = modeButtons.forEachIndexed { i, t ->
        t.setTextColor(if ((i == 1) == videoMode) Color.parseColor("#FFC928") else Color.WHITE)
        t.setBackgroundResource(if ((i == 1) == videoMode) R.drawable.glass else 0)
    }

    private fun startCamera() {
        ProcessCameraProvider.getInstance(this).also { f ->
            f.addListener({ provider = f.get(); bind() }, ContextCompat.getMainExecutor(this))
        }
    }

    private fun bind() {
        val p = provider ?: return
        p.unbindAll()
        val prev = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
        val selector = CameraSelector.Builder().requireLensFacing(lens).build()
        try {
            camera = if (videoMode) {
                val rec = Recorder.Builder().setQualitySelector(
                    QualitySelector.from(Quality.UHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.HD))).build()
                videoCapture = VideoCapture.withOutput(rec)
                p.bindToLifecycle(this, selector, prev, videoCapture!!)
            } else {
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
                p.bindToLifecycle(this, selector, prev, imageCapture!!)
            }
            camera?.cameraInfo?.zoomState?.observe(this) { s ->
                zoomButtons.forEach { (z, t) ->
                    t.visibility = if (z in s.minZoomRatio..s.maxZoomRatio) View.VISIBLE else View.GONE
                    val on = kotlin.math.abs(s.zoomRatio - z) < 0.15f
                    t.setTextColor(if (on) Color.parseColor("#FFC928") else Color.WHITE)
                }
            }
        } catch (e: Exception) { Toast.makeText(this, "Kamera gagal: ${e.message}", Toast.LENGTH_LONG).show() }
    }

    private fun setZoom(target: Float, animate: Boolean) {
        val cam = camera ?: return
        val s = cam.cameraInfo.zoomState.value ?: return
        val to = target.coerceIn(s.minZoomRatio, s.maxZoomRatio)
        zoomAnim?.cancel()
        if (!animate) { cam.cameraControl.setZoomRatio(to); return }
        zoomAnim = ValueAnimator.ofFloat(s.zoomRatio, to).apply {
            duration = 280; interpolator = DecelerateInterpolator()
            addUpdateListener { cam.cameraControl.setZoomRatio(it.animatedValue as Float) }
            start()
        }
    }

    private fun onShutter() = if (videoMode) toggleRecording() else takePhoto()

    private fun takePhoto() {
        val ic = imageCapture ?: return
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "GLASS_${System.currentTimeMillis()}.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/GlassCam")
        }
        val opts = ImageCapture.OutputFileOptions.Builder(contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv).build()
        ic.takePicture(opts, ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) =
                Toast.makeText(this@MainActivity, "Foto tersimpan", Toast.LENGTH_SHORT).show()
            override fun onError(e: ImageCaptureException) =
                Toast.makeText(this@MainActivity, "Gagal: ${e.message}", Toast.LENGTH_LONG).show()
        })
    }

    private fun toggleRecording() {
        val vc = videoCapture ?: return
        recording?.let { it.stop(); recording = null; return }
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "GLASS_${System.currentTimeMillis()}.mp4")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/GlassCam")
        }
        val out = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(cv).build()
        var pr = vc.output.prepareRecording(this, out)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            pr = pr.withAudioEnabled()
        recording = pr.start(ContextCompat.getMainExecutor(this)) { ev ->
            when (ev) {
                is VideoRecordEvent.Start -> { recStart = SystemClock.elapsedRealtime(); timer.visibility = View.VISIBLE; timer.post(ticker) }
                is VideoRecordEvent.Finalize -> {
                    timer.removeCallbacks(ticker); timer.visibility = View.GONE; recording = null
                    Toast.makeText(this, if (ev.hasError()) "Gagal merekam" else "Video tersimpan", Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }
}
