package com.jastmin.cam

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

class MainActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var captureButton: TextView
    private lateinit var modeButton: TextView
    private lateinit var statusText: TextView
    private lateinit var zoomSeek: SeekBar
    private lateinit var cameraExecutor: ExecutorService

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var camera: Camera? = null
    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private var isVideoMode = false
    private var isFront = false
    private var torchOn = false
    private var currentZoom = 1f
    private var maxZoom = 1f

    private val permissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.CAMERA] == true) startCamera()
        else Toast.makeText(this, "Izin kamera diperlukan untuk menjalankan aplikasi.", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        buildInterface()
        if (hasPermissions()) startCamera() else requestPermissions()
    }

    private fun hasPermissions(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun requestPermissions() {
        val list = mutableListOf(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT <= 32) list.add(Manifest.permission.RECORD_AUDIO)
        permissions.launch(list.toTypedArray())
    }

    private fun buildInterface() {
        val base = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(8, 8, 8))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 12, 18, 10)
        }
        val brand = TextView(this).apply {
            text = "JASTMIN CAM  /  ULTRA"
            textSize = 16f
            setTextColor(Color.rgb(224, 194, 125))
            letterSpacing = .08f
        }
        statusText = TextView(this).apply {
            text = "READY"
            textSize = 10f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(36), 1f))
        header.addView(statusText)
        base.addView(header)

        val previewFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        previewFrame.addView(previewView, FrameLayout.LayoutParams(-1, -1))

        val guide = TextView(this).apply {
            text = "●  AUTO     HDR READY"
            textSize = 10f
            setTextColor(Color.WHITE)
            setPadding(12, 8, 12, 8)
            setBackgroundColor(0x66000000)
        }
        previewFrame.addView(guide, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
            setMargins(dp(12), dp(12), 0, 0)
        })
        val focusHint = TextView(this).apply {
            text = "TAP TO FOCUS"
            textSize = 9f
            setTextColor(0xCCFFFFFF.toInt())
            setPadding(10, 6, 10, 6)
            setBackgroundColor(0x55000000)
        }
        previewFrame.addView(focusHint, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(14)
        })
        previewView.setOnTouchListener { _, event ->
            if (event.action == android.view.MotionEvent.ACTION_UP) {
                val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                val action = FocusMeteringAction.Builder(point).setAutoCancelDuration(3, java.util.concurrent.TimeUnit.SECONDS).build()
                camera?.cameraControl?.startFocusAndMetering(action)
                Toast.makeText(this, "Fokus diperbarui", Toast.LENGTH_SHORT).show()
            }
            true
        }
        base.addView(previewFrame, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 10, 18, 14)
        }

        val zoomRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val zoomLabel = TextView(this).apply {
            text = "1.0x"
            setTextColor(Color.WHITE)
            textSize = 12f
        }
        zoomSeek = SeekBar(this).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(214, 182, 108))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(214, 182, 108))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val ratio = 1f + (maxZoom - 1f) * progress / 100f
                        currentZoom = ratio
                        camera?.cameraControl?.setZoomRatio(ratio)
                        zoomLabel.text = String.format(Locale.US, "%.1fx", ratio)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        zoomRow.addView(zoomLabel, LinearLayout.LayoutParams(dp(48), dp(36)))
        zoomRow.addView(zoomSeek, LinearLayout.LayoutParams(0, dp(40), 1f))
        controls.addView(zoomRow)

        val modeRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 8)
        }
        modeButton = makeTextButton("FOTO") {
            isVideoMode = false
            modeButton.text = "FOTO"
            captureButton.text = "●"
            statusText.text = "PHOTO MODE"
        }
        val videoMode = makeTextButton("VIDEO") {
            isVideoMode = true
            modeButton.text = "VIDEO"
            captureButton.text = "■"
            statusText.text = "VIDEO MODE"
        }
        modeRow.addView(modeButton, LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(6) })
        modeRow.addView(videoMode, LinearLayout.LayoutParams(0, dp(42), 1f).apply { leftMargin = dp(6) })
        controls.addView(modeRow)

        val actionRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
        val gallery = makeTextButton("GALERI") { openGallery() }
        val flash = makeTextButton("FLASH") {
            torchOn = !torchOn
            camera?.cameraControl?.enableTorch(torchOn)
            text = if (torchOn) "FLASH ON" else "FLASH"
        }
        captureButton = TextView(this).apply {
            text = "●"
            textSize = 35f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(224, 194, 125))
            setOnClickListener { if (isVideoMode) toggleVideo() else takePhoto() }
        }
        val switch = makeTextButton("FLIP") { switchCamera() }
        actionRow.addView(gallery, LinearLayout.LayoutParams(0, dp(58), 1f))
        actionRow.addView(flash, LinearLayout.LayoutParams(0, dp(58), 1f))
        actionRow.addView(captureButton, LinearLayout.LayoutParams(0, dp(66), 1.2f))
        actionRow.addView(switch, LinearLayout.LayoutParams(0, dp(58), 1f))
        controls.addView(actionRow)

        val footer = TextView(this).apply {
            text = "PRO CAMERA  •  TAP VIEWFINDER TO FOCUS"
            textSize = 9f
            gravity = Gravity.CENTER
            setTextColor(0xFF888888.toInt())
            setPadding(0, 6, 0, 2)
        }
        controls.addView(footer)
        base.addView(controls)
        setContentView(base)
    }

    private fun makeTextButton(label: String, action: TextView.() -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(224, 194, 125))
            setBackgroundColor(0xFF202020.toInt())
            setPadding(8, 8, 8, 8)
            setOnClickListener { action(this) }
        }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            try {
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setJpegQuality(100)
                    .build()
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                    .build()
                videoCapture = VideoCapture.withOutput(recorder)
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, cameraSelector, preview, imageCapture, videoCapture)
                val state = camera?.cameraInfo?.zoomState?.value
                maxZoom = max(1f, state?.maxZoomRatio ?: 1f)
                zoomSeek.isEnabled = maxZoom > 1f
                statusText.text = if (maxZoom > 1f) "CAMERA READY" else "CAMERA READY"
            } catch (e: Exception) {
                statusText.text = "CAMERA ERROR"
                Toast.makeText(this, "Kamera tidak dapat dimulai: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val name = "JASTMIN_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/JastminCam")
        }
        val output = ImageCapture.OutputFileOptions.Builder(
            contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ).build()
        capture.takePicture(output, ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    Toast.makeText(this@MainActivity, "Foto tersimpan di Pictures/JastminCam", Toast.LENGTH_SHORT).show()
                }
                override fun onError(exception: ImageCaptureException) {
                    Toast.makeText(this@MainActivity, "Gagal mengambil foto: ${exception.message}", Toast.LENGTH_LONG).show()
                }
            })
    }

    private fun toggleVideo() {
        val capture = videoCapture ?: return
        val active = recording
        if (active != null) {
            active.stop()
            recording = null
            captureButton.text = "■"
            statusText.text = "VIDEO SAVED"
            return
        }
        val name = "JASTMIN_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/JastminCam")
        }
        val output = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values).build()
        var pending = capture.output.prepareRecording(this, output)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            pending = pending.withAudioEnabled()
        }
        recording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    captureButton.text = "■"
                    statusText.text = "RECORDING"
                }
                is VideoRecordEvent.Finalize -> {
                    if (event.hasError()) {
                        Toast.makeText(this, "Video gagal disimpan: ${event.error}", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, "Video tersimpan di Movies/JastminCam", Toast.LENGTH_SHORT).show()
                    }
                    recording = null
                    captureButton.text = "●"
                    statusText.text = "VIDEO MODE"
                }
            }
        }
    }

    private fun switchCamera() {
        if (recording != null) {
            Toast.makeText(this, "Hentikan rekaman sebelum mengganti kamera.", Toast.LENGTH_SHORT).show()
            return
        }
        isFront = !isFront
        cameraSelector = if (isFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        startCamera()
    }

    private fun openGallery() {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { startActivity(intent) }
        catch (_: Exception) {
            startActivity(android.content.Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
