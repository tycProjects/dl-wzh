// Kotlin / Android 8cord VR / CameraX + MediaPipe Tasks Vision runtime; target: POCO X5 Pro 5G + VR Box 2.0.
package com.eightcord.vr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.hypot

class HandTrackingActivity : AppCompatActivity() {
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private lateinit var preview: PreviewView
    private lateinit var overlay: HandOverlay
    private lateinit var status: TextView
    private var landmarker: HandLandmarker? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var lastTimestampMs = 0L
    private var lastJarvisLaunchMs = 0L
    private var lastPinchClickMs = 0L
    private var pinchFrames = 0
    private var releaseFrames = 0
    private var pinchLatched = false
    private var clickCount = 0
    @Volatile private var isClosing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startHandTracking()
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), REQUEST_CAMERA)
        }
    }

    private fun buildUi() {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        preview = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        overlay = HandOverlay(this)
        val topPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 12, 16, 12)
            setBackgroundColor(0xB800101A.toInt())
        }
        status = TextView(this).apply {
            text = "Preparando câmera traseira…"
            textSize = 15f
            setTextColor(Color.WHITE)
        }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(Button(this).apply {
            text = "TESTAR CLIQUE"
            setOnClickListener { showClickFeedback("Clique manual de teste") }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(Button(this).apply {
            text = "ABRIR VR"
            setOnClickListener { startActivity(Intent(this@HandTrackingActivity, VrActivity::class.java)) }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        topPanel.addView(status)
        topPanel.addView(actions)
        root.addView(preview, FrameLayout.LayoutParams(-1, -1))
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        root.addView(topPanel, FrameLayout.LayoutParams(-1, -2, android.view.Gravity.TOP))
        setContentView(root)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startHandTracking()
        } else {
            status.text = "Permita o acesso à câmera para rastrear as mãos."
        }
    }

    private fun startHandTracking() {
        try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET)
                .build()
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.VIDEO)
                .setNumHands(2)
                .setMinHandDetectionConfidence(0.60f)
                .setMinHandPresenceConfidence(0.60f)
                .setMinTrackingConfidence(0.60f)
                .build()
            landmarker = HandLandmarker.createFromOptions(this, options)

            val providerFuture = ProcessCameraProvider.getInstance(this)
            providerFuture.addListener({
                if (isFinishing || isDestroyed || isClosing) return@addListener
                val provider = providerFuture.get()
                cameraProvider = provider
                val cameraPreview = Preview.Builder().build().also {
                    it.setSurfaceProvider(preview.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { imageProxy -> analyzeFrame(imageProxy) }
                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    cameraPreview,
                    analysis
                )
                status.text = "Câmera traseira ativa · mostre as mãos à frente do VR Box"
            }, ContextCompat.getMainExecutor(this))
        } catch (error: Exception) {
            status.text = "Não foi possível iniciar: ${error.localizedMessage ?: error.javaClass.simpleName}"
        }
    }

    private fun analyzeFrame(imageProxy: ImageProxy) {
        var padded: Bitmap? = null
        var cropped: Bitmap? = null
        var rotated: Bitmap? = null
        var mpImage: com.google.mediapipe.framework.image.MPImage? = null
        try {
            if (isClosing) return
            val plane = imageProxy.planes.firstOrNull() ?: return
            val rowStridePixels = plane.rowStride / 4
            if (rowStridePixels < imageProxy.width) return
            val buffer = plane.buffer
            buffer.rewind()
            padded = Bitmap.createBitmap(rowStridePixels, imageProxy.height, Bitmap.Config.ARGB_8888)
            padded.copyPixelsFromBuffer(buffer)

            val crop = imageProxy.cropRect
            cropped = Bitmap.createBitmap(
                padded,
                crop.left,
                crop.top,
                crop.width(),
                crop.height()
            )
            val rotation = imageProxy.imageInfo.rotationDegrees
            rotated = if (rotation == 0) cropped else {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
            }

            val timestamp = nextTimestamp()
            mpImage = BitmapImageBuilder(rotated).build()
            val result = landmarker?.detectForVideo(mpImage, timestamp) ?: return
            val resultWidth = rotated.width
            val resultHeight = rotated.height
            runOnUiThread {
                if (!isFinishing && !isDestroyed) updateResult(result, resultWidth, resultHeight)
            }
        } catch (error: Exception) {
            runOnUiThread {
                if (!isFinishing && !isDestroyed) status.text = "Rastreamento: ${error.localizedMessage ?: "erro de quadro"}"
            }
        } finally {
            mpImage?.close()
            if (rotated != null && rotated !== cropped) rotated.recycle()
            if (cropped != null && cropped !== padded) cropped.recycle()
            padded?.recycle()
            imageProxy.close()
        }
    }

    @Synchronized
    private fun nextTimestamp(): Long {
        val now = SystemClock.uptimeMillis()
        lastTimestampMs = maxOf(now, lastTimestampMs + 1L)
        return lastTimestampMs
    }

    private fun updateResult(result: HandLandmarkerResult, sourceWidth: Int, sourceHeight: Int) {
        val landmarks = result.landmarks()
        val normalizedHands = landmarks.map { hand -> hand.map { PointF(it.x(), it.y()) } }
        overlay.setFrame(normalizedHands, sourceWidth, sourceHeight)

        if (landmarks.isEmpty()) {
            resetPinchState()
            status.text = "Aguardando mãos · ${clickCount} cliques detectados"
            return
        }

        val first = landmarks.first()
        if (first.size < 21) return
        val pinchRatio = handPinchRatio(first)
        val pinchDetected = pinchRatio in 0f..PINCH_CLOSE_RATIO
        if (pinchDetected) {
            pinchFrames++
            releaseFrames = 0
        } else if (pinchRatio >= PINCH_RELEASE_RATIO) {
            releaseFrames++
            pinchFrames = 0
        }

        if (!pinchLatched && pinchFrames >= PINCH_STABLE_FRAMES &&
            SystemClock.uptimeMillis() - lastPinchClickMs >= CLICK_COOLDOWN_MS) {
            pinchLatched = true
            lastPinchClickMs = SystemClock.uptimeMillis()
            clickCount++
            overlay.showPinchFeedback()
            performHapticFeedback()
            status.text = "PINÇA: clique ${clickCount} · abra os dedos para rearmar"
            Toast.makeText(this, "Clique por pinça", Toast.LENGTH_SHORT).show()
        }
        if (pinchLatched && releaseFrames >= RELEASE_STABLE_FRAMES) {
            pinchLatched = false
            pinchFrames = 0
            releaseFrames = 0
        }

        val lGesture = isLGesture(first)
        if (lGesture) {
            status.text = "Gesto L detectado · Jarvis · ${clickCount} cliques"
            val now = SystemClock.uptimeMillis()
            if (now - lastJarvisLaunchMs > JARVIS_COOLDOWN_MS) {
                lastJarvisLaunchMs = now
                startActivity(Intent(this, AssistantActivity::class.java).putExtra("auto_listen", true))
            }
        } else if (!pinchLatched) {
            status.text = "Mãos: ${landmarks.size} · pinça ${if (pinchRatio < PINCH_RELEASE_RATIO) "pronta" else "aberta"} · cliques $clickCount"
        }
    }

    private fun handPinchRatio(points: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>): Float {
        val pinchDistance = distance(points[4].x(), points[4].y(), points[8].x(), points[8].y())
        val palmScale = distance(points[0].x(), points[0].y(), points[9].x(), points[9].y())
        if (palmScale < 0.025f) return Float.MAX_VALUE
        return pinchDistance / palmScale
    }

    private fun isLGesture(points: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>): Boolean {
        val thumbExtended = distance(points[4].x(), points[4].y(), points[2].x(), points[2].y()) > 0.12f
        val indexExtended = points[8].y() < points[6].y() - 0.035f
        val middleFolded = points[12].y() > points[10].y()
        val ringFolded = points[16].y() > points[14].y()
        val pinkyFolded = points[20].y() > points[18].y()
        return thumbExtended && indexExtended && middleFolded && ringFolded && pinkyFolded
    }

    private fun resetPinchState() {
        pinchFrames = 0
        releaseFrames = 0
        pinchLatched = false
    }

    private fun performHapticFeedback() {
        @Suppress("DEPRECATION")
        window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun showClickFeedback(message: String) {
        clickCount++
        overlay.showPinchFeedback()
        status.text = "$message · total $clickCount"
        performHapticFeedback()
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float = hypot(x1 - x2, y1 - y2)

    override fun onDestroy() {
        isClosing = true
        cameraProvider?.unbindAll()
        cameraExecutor.shutdownNow()
        landmarker?.close()
        landmarker = null
        super.onDestroy()
    }

    private companion object {
        const val REQUEST_CAMERA = 71
        const val MODEL_ASSET = "hand_landmarker_lite.task"
        const val PINCH_CLOSE_RATIO = 0.34f
        const val PINCH_RELEASE_RATIO = 0.52f
        const val PINCH_STABLE_FRAMES = 2
        const val RELEASE_STABLE_FRAMES = 3
        const val CLICK_COOLDOWN_MS = 450L
        const val JARVIS_COOLDOWN_MS = 3500L
    }
}

private class HandOverlay(context: android.content.Context) : View(context) {
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF45E8FF.toInt()
        strokeWidth = 4.5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFE66D.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val feedbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFE66D.toInt()
        textSize = 34f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private var hands: List<List<PointF>> = emptyList()
    private var sourceWidth = 1
    private var sourceHeight = 1
    private var feedbackUntil = 0L
    private val links = listOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 4,
        0 to 5, 5 to 6, 6 to 7, 7 to 8,
        5 to 9, 9 to 10, 10 to 11, 11 to 12,
        9 to 13, 13 to 14, 14 to 15, 15 to 16,
        13 to 17, 17 to 18, 18 to 19, 19 to 20, 0 to 17
    )

    fun setFrame(value: List<List<PointF>>, frameWidth: Int, frameHeight: Int) {
        hands = value
        sourceWidth = frameWidth.coerceAtLeast(1)
        sourceHeight = frameHeight.coerceAtLeast(1)
        postInvalidateOnAnimation()
    }

    fun showPinchFeedback() {
        feedbackUntil = SystemClock.uptimeMillis() + 420L
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sourceAspect = sourceWidth.toFloat() / sourceHeight.toFloat()
        val viewAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        val scale: Float
        val offsetX: Float
        val offsetY: Float
        if (sourceAspect > viewAspect) {
            scale = height.toFloat() / sourceHeight.toFloat()
            offsetX = (width - sourceWidth * scale) / 2f
            offsetY = 0f
        } else {
            scale = width.toFloat() / sourceWidth.toFloat()
            offsetX = 0f
            offsetY = (height - sourceHeight * scale) / 2f
        }
        fun screenX(x: Float) = offsetX + x * sourceWidth * scale
        fun screenY(y: Float) = offsetY + y * sourceHeight * scale

        hands.forEach { hand ->
            links.forEach { (start, end) ->
                if (start < hand.size && end < hand.size) {
                    canvas.drawLine(screenX(hand[start].x), screenY(hand[start].y), screenX(hand[end].x), screenY(hand[end].y), linePaint)
                }
            }
            hand.forEachIndexed { index, point ->
                val radius = if (index == 8 || index == 4) 8f else 4.5f
                canvas.drawCircle(screenX(point.x), screenY(point.y), radius, pointPaint)
            }
            if (hand.size > 8) {
                val x = screenX(hand[8].x)
                val y = screenY(hand[8].y)
                canvas.drawCircle(x, y, 19f, cursorPaint)
                canvas.drawLine(x - 25f, y, x + 25f, y, cursorPaint)
                canvas.drawLine(x, y - 25f, x, y + 25f, cursorPaint)
            }
        }
        if (SystemClock.uptimeMillis() < feedbackUntil) {
            canvas.drawText("CLIQUE", width / 2f - 52f, height * 0.78f, feedbackPaint)
            postInvalidateDelayed(50L)
        }
    }
}
