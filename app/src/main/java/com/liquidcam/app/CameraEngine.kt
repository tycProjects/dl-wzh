package com.liquidcam.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Seluruh logika kamera: preview, foto, Live Photo, video, zoom (0.6x dst), flash, fokus.
 */
class CameraEngine(private val context: Context) {

    val previewView = PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
    }

    // ---- state untuk UI ----
    var lensFacing by mutableIntStateOf(CameraSelector.LENS_FACING_BACK); private set
    var zoomRatio by mutableFloatStateOf(1f); private set
    var minZoom by mutableFloatStateOf(1f); private set
    var maxZoom by mutableFloatStateOf(1f); private set
    var flashMode by mutableIntStateOf(ImageCapture.FLASH_MODE_OFF); private set
    var liveEnabled by mutableStateOf(true)
    var videoMode by mutableStateOf(false)
    var isRecording by mutableStateOf(false); private set
    var isBusy by mutableStateOf(false); private set
    var lastThumb by mutableStateOf<Bitmap?>(null); private set
    var lastPhotoUri by mutableStateOf<Uri?>(null); private set
    var lastVideoUri by mutableStateOf<Uri?>(null); private set
    var lastIsLive by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var owner: LifecycleOwner? = null
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val handler = Handler(Looper.getMainLooper())

    // ---------------------------------------------------------------- bind
    fun bind(lifecycleOwner: LifecycleOwner) {
        owner = lifecycleOwner
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val image = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setFlashMode(flashMode)
                .build()
            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(
                        Quality.FHD,
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                    )
                )
                .build()
            val video = VideoCapture.withOutput(recorder)
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()

            try {
                provider.unbindAll()
                val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, image, video)
                camera = cam
                imageCapture = image
                videoCapture = video
                cam.cameraInfo.zoomState.observe(lifecycleOwner) { z ->
                    minZoom = z.minZoomRatio
                    maxZoom = z.maxZoomRatio
                    zoomRatio = z.zoomRatio
                }
            } catch (e: Exception) {
                message = "Gagal membuka kamera: ${e.message}"
            }
        }, mainExecutor)
    }

    fun flip() {
        if (isRecording || isBusy) return
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK)
            CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        owner?.let { bind(it) }
    }

    // ---------------------------------------------------------------- zoom / flash / fokus
    fun setZoom(ratio: Float) {
        camera?.cameraControl?.setZoomRatio(ratio.coerceIn(minZoom, maxZoom))
    }

    fun cycleFlash() {
        flashMode = when (flashMode) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        }
        imageCapture?.flashMode = flashMode
    }

    fun focus(x: Float, y: Float) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point)
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    // ---------------------------------------------------------------- shutter
    fun onShutter() {
        when {
            videoMode -> toggleVideo()
            liveEnabled -> captureLive()
            else -> capturePhoto()
        }
    }

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())

    private fun capturePhoto() {
        if (isBusy) return
        isBusy = true
        savePhoto("IMG_${stamp()}") { uri ->
            isBusy = false
            if (uri != null) setLast(uri, null, live = false)
        }
    }

    private fun savePhoto(name: String, onDone: (Uri?) -> Unit) {
        val ic = imageCapture ?: return onDone(null)
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/LiquidCam")
        }
        val opts = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv
        ).build()
        ic.takePicture(opts, mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) = onDone(r.savedUri)
            override fun onError(e: ImageCaptureException) {
                message = "Gagal simpan foto: ${e.message}"
                onDone(null)
            }
        })
    }

    /** Live Photo: rekam klip ±2,3 dtk, foto diambil di detik ke-1 (momen di tengah klip). */
    private fun captureLive() {
        if (isBusy) return
        isBusy = true
        val name = "LIVE_${stamp()}"
        var photoUri: Uri? = null

        startRecording(name) { videoUri ->
            isBusy = false
            if (photoUri != null) setLast(photoUri, videoUri, live = videoUri != null)
        }
        handler.postDelayed({
            savePhoto(name) { uri ->
                photoUri = uri
                if (uri != null) setLast(uri, null, live = true)
            }
        }, 1000)
        handler.postDelayed({ recording?.stop() }, 2300)
    }

    // ---------------------------------------------------------------- video
    private fun toggleVideo() {
        if (isRecording) {
            recording?.stop()
            return
        }
        isRecording = true
        startRecording("VID_${stamp()}") { uri ->
            isRecording = false
            if (uri != null) setLast(null, uri, live = false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startRecording(name: String, onFinalized: (Uri?) -> Unit) {
        val vc = videoCapture ?: return onFinalized(null)
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/LiquidCam")
        }
        val opts = MediaStoreOutputOptions.Builder(
            context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(cv).build()

        var pending = vc.output.prepareRecording(context, opts)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) pending = pending.withAudioEnabled()

        recording = pending.start(mainExecutor) { event ->
            if (event is VideoRecordEvent.Finalize) {
                recording = null
                onFinalized(if (!event.hasError()) event.outputResults.outputUri else null)
            }
        }
    }

    // ---------------------------------------------------------------- galeri mini
    private fun setLast(photo: Uri?, video: Uri?, live: Boolean) {
        lastPhotoUri = photo
        lastVideoUri = video
        lastIsLive = live
        val source = photo ?: video ?: return
        Thread {
            val bmp = try {
                if (photo != null) decode(photo, 4)
                else context.contentResolver.loadThumbnail(source, Size(256, 256), null)
            } catch (e: Exception) { null }
            handler.post { lastThumb = bmp }
        }.start()
    }

    fun decode(uri: Uri, sample: Int): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
            d.setTargetSampleSize(sample)
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (e: Exception) { null }
}
