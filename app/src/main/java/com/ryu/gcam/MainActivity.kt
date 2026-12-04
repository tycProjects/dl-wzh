package com.ryu.gcam

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.*
import android.media.Image
import android.media.ImageReader
import android.os.*
import android.provider.MediaStore
import android.view.*
import android.util.Size
import android.widget.*
import java.io.OutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

class MainActivity : Activity() {
    private lateinit var preview: TextureView
    private lateinit var status: TextView
    private lateinit var capture: Button
    private lateinit var flash: Button
    private lateinit var switch: Button
    private lateinit var mode: TextView
    private var cameraManager: CameraManager? = null
    private var cameraId: String? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var previewRequest: CaptureRequest.Builder? = null
    private var background: HandlerThread? = null
    private var handler: Handler? = null
    private var useFlash = false
    private var lensFacing = CameraCharacteristics.LENS_FACING_BACK
    private var previewSize = Size(1280, 720)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        buildUi()
        cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        preview.surfaceTextureListener = textureListener
        if (hasPermissions()) openWhenReady() else requestPermissions(
            arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE), 40)
    }

    private fun buildUi() {
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        val top = android.widget.LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 12, 18, 12)
        }
        val brand = TextView(this).apply {
            text = "RYU  GCAM"; setTextColor(Color.WHITE); textSize = 20f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        status = TextView(this).apply {
            text = "  HD CAMERA"; setTextColor(Color.LTGRAY); textSize = 11f
        }
        top.addView(brand, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(status)
        root.addView(top)

        preview = TextureView(this).apply { setBackgroundColor(Color.DKGRAY) }
        root.addView(preview, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(12, 14, 12, 20)
        }
        mode = TextView(this).apply {
            text = "CINEMATIC   •   PHOTO   •   PORTRAIT"
            setTextColor(Color.WHITE); textSize = 12f
            setPadding(0, 4, 0, 18)
        }
        controls.addView(mode)
        val row = android.widget.LinearLayout(this).apply {
            gravity = Gravity.CENTER; orientation = android.widget.LinearLayout.HORIZONTAL
        }
        flash = makeButton("FLASH OFF") { useFlash = !useFlash; flash.text = if (useFlash) "FLASH ON" else "FLASH OFF" }
        switch = makeButton("FLIP") {
            lensFacing = if (lensFacing == CameraCharacteristics.LENS_FACING_BACK)
                CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            closeCamera(); openWhenReady()
        }
        capture = Button(this).apply {
            text = "●"; textSize = 30f; setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.rgb(245,245,245)); setStroke(7, Color.LTGRAY)
            }
            setOnClickListener { takePhoto() }
        }
        row.addView(flash)
        row.addView(capture, android.widget.LinearLayout.LayoutParams(92, 92).apply { setMargins(24, 0, 24, 0) })
        row.addView(switch)
        controls.addView(row)
        val hint = TextView(this).apply {
            text = "HDR AUTO  •  NATURAL COLOR  •  SAVE TO GALLERY"
            setTextColor(Color.GRAY); textSize = 10f; setPadding(0, 16, 0, 0)
        }
        controls.addView(hint)
        root.addView(controls)
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label; textSize = 10f; setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(35,35,35)); setOnClickListener { action() }
    }

    private fun hasPermissions() = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun openWhenReady() {
        if (!hasPermissions()) return
        if (preview.isAvailable) openCamera() else preview.surfaceTextureListener = textureListener
    }

    private val textureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) { openCamera() }
        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
    }

    private fun startThread() {
        background = HandlerThread("RYU-Camera").also { it.start() }
        handler = Handler(background!!.looper)
    }

    private fun openCamera() {
        if (!hasPermissions() || !preview.isAvailable) return
        try {
            startThread()
            val manager = cameraManager ?: return
            cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == lensFacing
            } ?: manager.cameraIdList.firstOrNull()
            val id = cameraId ?: return
            val chars = manager.getCameraCharacteristics(id)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(SurfaceTexture::class.java)
            if (!sizes.isNullOrEmpty()) {
                val chosen = sizes.minByOrNull { kotlin.math.abs(it.width.toFloat()/it.height - 16f/9f) }
                if (chosen != null) previewSize = chosen
            }
            reader = ImageReader.newInstance(previewSize.width, previewSize.height, ImageFormat.JPEG, 2)
            reader?.setOnImageAvailableListener({ r ->
                val image = r.acquireNextImage()
                saveImage(image)
            }, handler)
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) { device = camera; createPreview() }
                override fun onDisconnected(camera: CameraDevice) { camera.close(); device = null }
                override fun onError(camera: CameraDevice, error: Int) { camera.close(); device = null; runOnUiThread { status.text = " CAMERA ERROR $error" } }
            }, handler)
        } catch (e: Exception) {
            status.text = " CAMERA: ${e.message ?: "UNAVAILABLE"}"
        }
    }

    private fun createPreview() {
        try {
            val texture = preview.surfaceTexture ?: return
            texture.setDefaultBufferSize(previewSize.width, previewSize.height)
            val surface = Surface(texture)
            val request = device!!.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            request.addTarget(surface)
            request.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
            request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            request.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            previewRequest = request
            device!!.createCaptureSession(listOf(surface, reader!!.surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) {
                    session = s
                    try { s.setRepeatingRequest(request.build(), null, handler) } catch (_: Exception) {}
                    runOnUiThread { status.text = " CAMERA READY" }
                }
                override fun onConfigureFailed(s: CameraCaptureSession) { runOnUiThread { status.text = "PREVIEW FAILED" } }
            }, handler)
        } catch (e: Exception) { status.text = " PREVIEW ERROR" }
    }

    private fun takePhoto() {
        val cam = device ?: return
        val s = session ?: return
        val r = reader ?: return
        try {
            val request = cam.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
            request.addTarget(r.surface)
            request.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
            request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            request.set(CaptureRequest.CONTROL_AE_MODE,
                if (useFlash) CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH else CaptureRequest.CONTROL_AE_MODE_ON)
            s.capture(request.build(), object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                    runOnUiThread { status.text = " PHOTO SAVED" }
                }
            }, handler)
        } catch (e: Exception) { status.text = " CAPTURE FAILED" }
    }

    private fun saveImage(image: Image) {
        try {
            val buffer: ByteBuffer = image.planes[0].buffer
            val bytes = ByteArray(buffer.remaining()); buffer.get(bytes)
            val name = "RYU_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/RYU GCAM")
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) contentResolver.openOutputStream(uri).use { out: OutputStream? -> out?.write(bytes) }
        } catch (_: Exception) {
            runOnUiThread { status.text = " SAVE FAILED" }
        } finally { image.close() }
    }

    private fun closeCamera() {
        try { session?.close(); device?.close(); reader?.close() } catch (_: Exception) {}
        session = null; device = null; reader = null
        background?.quitSafely(); background = null; handler = null
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 40 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) openWhenReady()
        else status.text = " CAMERA PERMISSION REQUIRED"
    }

    override fun onResume() { super.onResume(); if (::preview.isInitialized && hasPermissions()) openWhenReady() }
    override fun onPause() { closeCamera(); super.onPause() }
}
