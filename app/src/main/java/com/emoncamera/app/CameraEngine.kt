package com.emoncamera.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.hardware.camera2.CameraCharacteristics
import android.media.MediaActionSound
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Size
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.PendingRecording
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
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.atan
import kotlin.math.roundToInt

/**
 * Seluruh logika kamera: preview, foto, Live Photo (Motion Photo), video, zoom 0.6x / 1x / 2x / 5x,
 * flash/torch, fokus, exposure, timer, suara rana.
 */
class CameraEngine(private val context: Context) {

    companion object {
        /** Label zoom untuk lensa ultra-wide terpisah. */
        const val ULTRA_LABEL = 0.6f
        const val PHOTO_DIR = "Pictures/EmonCamera"
        const val VIDEO_DIR = "Movies/EmonCamera"
    }

    val settings = AppSettings(context)

    val previewView = PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
    }

    // ---- state untuk UI ----
    var lensFacing by mutableIntStateOf(CameraSelector.LENS_FACING_BACK); private set
    var zoomRatio by mutableFloatStateOf(1f); private set
    var minZoom by mutableFloatStateOf(1f); private set
    var maxZoom by mutableFloatStateOf(1f); private set
    /** Zoom maksimum lensa utama (dipakai untuk menampilkan tombol 2x/5x walau sedang di ultra-wide). */
    var mainMaxZoom by mutableFloatStateOf(1f); private set
    var usingUltra by mutableStateOf(false); private set
    var hasUltra by mutableStateOf(false); private set
    var flashMode by mutableIntStateOf(ImageCapture.FLASH_MODE_OFF); private set
    var torchOn by mutableStateOf(false); private set
    var timerSeconds by mutableIntStateOf(0); private set
    var countdown by mutableStateOf<Int?>(null); private set
    var liveEnabled by mutableStateOf(true)
    private val _videoMode = mutableStateOf(false)
    var videoMode: Boolean
        get() = _videoMode.value
        set(value) {
            if (isRecording) return
            cancelCountdown()
            _videoMode.value = value
            if (!value && torchOn) setTorch(false)
        }
    var isRecording by mutableStateOf(false); private set
    var isBusy by mutableStateOf(false); private set
    var shutterTick by mutableIntStateOf(0); private set
    var lastThumb by mutableStateOf<Bitmap?>(null); private set
    var lastUri by mutableStateOf<Uri?>(null); private set
    var lastIsLive by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    /** Angka zoom yang ditampilkan ke pengguna (0.6x kalau lensa ultra-wide aktif). */
    val displayZoom: Float get() = if (usingUltra) ULTRA_LABEL * zoomRatio else zoomRatio

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var owner: LifecycleOwner? = null
    private var expMin = 0
    private var expMax = 0
    private var countdownRunnable: Runnable? = null
    private var ultraSelector: CameraSelector? = null
    private var ultraChecked = false
    private var pendingZoom: Float? = null
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    private val handler = Handler(Looper.getMainLooper())
    private val sound = MediaActionSound().apply {
        load(MediaActionSound.SHUTTER_CLICK)
        load(MediaActionSound.START_VIDEO_RECORDING)
        load(MediaActionSound.STOP_VIDEO_RECORDING)
    }

    init {
        refreshLast()
        // bersihkan sisa file sementara dari sesi sebelumnya
        Thread {
            context.cacheDir.listFiles()?.forEach {
                if (it.name.startsWith("clip_") || it.name.startsWith("photo_")) it.delete()
            }
        }.start()
    }

    // ---------------------------------------------------------------- bind
    fun bind(lifecycleOwner: LifecycleOwner) {
        owner = lifecycleOwner
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            if (!ultraChecked) {
                detectUltraWide(provider)
                ultraChecked = true
            }

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val image = ImageCapture.Builder()
                .setCaptureMode(
                    if (settings.maxQuality) ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                    else ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                )
                .setFlashMode(flashMode)
                .build()
            val q = when (settings.videoQuality) {
                0 -> Quality.HD
                2 -> Quality.UHD
                else -> Quality.FHD
            }
            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(q, FallbackStrategy.lowerQualityOrHigherThan(q))
                )
                .build()
            val video = VideoCapture.withOutput(recorder)

            val ultraSel = ultraSelector
            val selector =
                if (lensFacing == CameraSelector.LENS_FACING_BACK && usingUltra && ultraSel != null) ultraSel
                else CameraSelector.Builder().requireLensFacing(lensFacing).build()

            try {
                provider.unbindAll()
                val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, image, video)
                camera = cam
                imageCapture = image
                videoCapture = video

                val es = cam.cameraInfo.exposureState
                expMin = es.exposureCompensationRange.lower
                expMax = es.exposureCompensationRange.upper
                if (torchOn) cam.cameraControl.enableTorch(true)

                cam.cameraInfo.zoomState.observe(lifecycleOwner) { z ->
                    minZoom = z.minZoomRatio
                    maxZoom = z.maxZoomRatio
                    zoomRatio = z.zoomRatio
                    if (!usingUltra) mainMaxZoom = z.maxZoomRatio
                }

                pendingZoom?.let { target ->
                    pendingZoom = null
                    val zs = cam.cameraInfo.zoomState.value
                    val lo = zs?.minZoomRatio ?: 1f
                    val hi = zs?.maxZoomRatio ?: 1f
                    cam.cameraControl.setZoomRatio(target.coerceIn(lo, hi))
                }
            } catch (e: Exception) {
                if (usingUltra) {
                    usingUltra = false
                    message = "Lensa ultra-wide gagal dibuka, kembali ke 1x"
                    bind(lifecycleOwner)
                } else {
                    message = "Gagal membuka kamera: ${e.message}"
                }
            }
        }, mainExecutor)
    }

    /**
     * Cari lensa ultra-wide yang berdiri sendiri (HP yang tidak menampilkan zoom < 1x di lensa utama).
     * Dipilih kamera belakang dengan sudut pandang (FOV) paling lebar bila jauh lebih lebar dari lensa utama.
     */
    @OptIn(ExperimentalCamera2Interop::class)
    private fun detectUltraWide(provider: ProcessCameraProvider) {
        ultraSelector = null
        hasUltra = false
        try {
            val backs = provider.availableCameraInfos.filter {
                Camera2CameraInfo.from(it)
                    .getCameraCharacteristic(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
            if (backs.size < 2) return

            fun fov(info: androidx.camera.core.CameraInfo): Double {
                val c = Camera2CameraInfo.from(info)
                val focal = c.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    ?.minOrNull() ?: return 0.0
                val sensor = c.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                    ?: return 0.0
                if (focal <= 0f) return 0.0
                return 2.0 * Math.toDegrees(atan((sensor.width / (2f * focal)).toDouble()))
            }

            val mainFov = fov(backs.first())
            val best = backs.drop(1).maxByOrNull { fov(it) } ?: return
            if (mainFov > 0.0 && fov(best) > mainFov * 1.25) {
                ultraSelector = best.cameraSelector
                hasUltra = true
            }
        } catch (e: Exception) {
            ultraSelector = null
            hasUltra = false
        }
    }

    fun flip() {
        if (isRecording || isBusy) return
        cancelCountdown()
        usingUltra = false
        pendingZoom = null
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK)
            CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        owner?.let { bind(it) }
    }

    // ---------------------------------------------------------------- zoom / flash / exposure / fokus
    fun setZoom(ratio: Float) {
        camera?.cameraControl?.setZoomRatio(ratio.coerceIn(minZoom, maxZoom))
    }

    /**
     * Tombol preset zoom (0.6 / 1 / 2 / 5).
     * - Kalau cukup dengan zoom biasa, panggil [smooth] (animasi dari layar).
     * - 0.6x: pakai zoom < 1x lensa utama bila ada, kalau tidak pindah ke lensa ultra-wide terpisah.
     */
    fun selectPreset(p: Float, smooth: (Float) -> Unit) {
        if (lensFacing != CameraSelector.LENS_FACING_BACK) { smooth(p); return }
        if (p < 1f) {
            when {
                usingUltra -> smooth(1f)
                minZoom <= p + 0.01f -> smooth(p)
                hasUltra -> switchLens(true, null)
                else -> message = "Lensa ultra-wide 0.6x tidak terdeteksi di HP ini"
            }
        } else {
            if (usingUltra) switchLens(false, p) else smooth(p)
        }
    }

    private fun switchLens(ultra: Boolean, zoomAfter: Float?) {
        if (isRecording || isBusy) { message = "Tunggu sampai selesai merekam"; return }
        cancelCountdown()
        usingUltra = ultra
        pendingZoom = zoomAfter
        owner?.let { bind(it) }
    }

    /** Foto: Off -> Auto -> On. Video: nyala/matikan senter (torch). */
    fun cycleFlash() {
        if (videoMode) { setTorch(!torchOn); return }
        flashMode = when (flashMode) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        }
        imageCapture?.flashMode = flashMode
    }

    private fun setTorch(on: Boolean) {
        torchOn = on
        camera?.cameraControl?.enableTorch(on)
    }

    fun cycleTimer() {
        timerSeconds = when (timerSeconds) { 0 -> 3; 3 -> 10; else -> 0 }
    }

    fun focus(x: Float, y: Float) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point)
            .setAutoCancelDuration(4, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    /** frac: -1f .. +1f dari rentang exposure kamera. */
    fun setExposure(frac: Float) {
        val idx = if (frac >= 0f) (frac * expMax).roundToInt() else (frac * -expMin).roundToInt()
        camera?.cameraControl?.setExposureCompensationIndex(idx.coerceIn(expMin, expMax))
    }

    // ---------------------------------------------------------------- shutter + timer
    fun onShutter() {
        if (countdown != null) { cancelCountdown(); return }
        if (timerSeconds > 0 && !isRecording && !isBusy) startCountdown(timerSeconds) else performCapture()
    }

    private fun performCapture() {
        when {
            videoMode -> toggleVideo()
            liveEnabled -> captureLive()
            else -> capturePhoto()
        }
    }

    private fun startCountdown(n: Int) {
        countdown = n
        val r = object : Runnable {
            override fun run() {
                val c = (countdown ?: return) - 1
                if (c <= 0) {
                    countdown = null
                    performCapture()
                } else {
                    countdown = c
                    handler.postDelayed(this, 1000)
                }
            }
        }
        countdownRunnable = r
        handler.postDelayed(r, 1000)
    }

    private fun cancelCountdown() {
        countdownRunnable?.let { handler.removeCallbacks(it) }
        countdownRunnable = null
        countdown = null
    }

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())

    // ---------------------------------------------------------------- foto biasa
    private fun capturePhoto() {
        if (isBusy) return
        isBusy = true
        savePhoto("IMG_${stamp()}") { uri ->
            isBusy = false
            if (uri != null) setLast(uri, live = false)
        }
    }

    private fun savePhoto(name: String, onDone: (Uri?) -> Unit) {
        val ic = imageCapture ?: return onDone(null)
        if (settings.sound) sound.play(MediaActionSound.SHUTTER_CLICK)
        shutterTick++
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, PHOTO_DIR)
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

    // ---------------------------------------------------------------- Live Photo (Motion Photo)
    /**
     * Rekam klip (2-4 dtk) sambil mengambil foto di tengahnya, lalu keduanya digabung menjadi satu file
     * Motion Photo (JPEG + XMP + MP4). Hasilnya terbaca sebagai Live Photo di Google Foto & galeri yang mendukung,
     * dan di dalam galeri EmonCamera. Klip juga bisa dibagikan sebagai video ke TikTok / Instagram.
     */
    private fun captureLive() {
        if (isBusy) return
        isBusy = true
        val id = stamp()
        val clip = File(context.cacheDir, "clip_$id.mp4")
        val still = File(context.cacheDir, "photo_$id.jpg")
        val totalMs = settings.liveSeconds * 1000L
        val photoDelay = (totalMs * 0.45f).toLong()
        var photoAtMs = photoDelay
        var stillOk: Boolean? = null
        var clipOk: Boolean? = null
        var finished = false

        fun finish() {
            if (finished) return
            val s = stillOk ?: return
            val c = clipOk ?: return
            finished = true
            val withClip = s && c && clip.length() > 0
            val usUs = photoAtMs * 1000L
            Thread {
                val uri: Uri? = try {
                    when {
                        withClip -> insertImage("LIVE_$id") { out -> MotionPhoto.write(still, clip, out, usUs) }
                        s -> insertImage("IMG_$id") { out -> still.inputStream().use { it.copyTo(out) } }
                        else -> null
                    }
                } catch (e: Exception) { null }
                still.delete()
                clip.delete()
                handler.post {
                    isBusy = false
                    if (uri != null) {
                        setLast(uri, live = withClip)
                        if (s && !withClip) message = "Klip Live gagal, foto disimpan biasa"
                    } else message = "Gagal menyimpan Live Photo"
                }
            }.start()
        }

        val startedAt = SystemClock.elapsedRealtime()
        beginClip(clip) { ok -> clipOk = ok; finish() }

        handler.postDelayed({
            photoAtMs = SystemClock.elapsedRealtime() - startedAt
            takeStill(still) { ok -> stillOk = ok; finish() }
        }, photoDelay)
        handler.postDelayed({ recording?.stop() }, totalMs)
    }

    private fun takeStill(file: File, onDone: (Boolean) -> Unit) {
        val ic = imageCapture ?: return onDone(false)
        if (settings.sound) sound.play(MediaActionSound.SHUTTER_CLICK)
        shutterTick++
        val opts = ImageCapture.OutputFileOptions.Builder(file).build()
        ic.takePicture(opts, mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(r: ImageCapture.OutputFileResults) = onDone(true)
            override fun onError(e: ImageCaptureException) {
                message = "Gagal ambil foto: ${e.message}"
                onDone(false)
            }
        })
    }

    private fun beginClip(file: File, onFinalized: (Boolean) -> Unit) {
        val vc = videoCapture ?: return onFinalized(false)
        val pending = try {
            vc.output.prepareRecording(context, FileOutputOptions.Builder(file).build())
        } catch (e: Exception) { return onFinalized(false) }
        startPending(pending, audio = settings.liveAudio, withSound = false) { uri -> onFinalized(uri != null) }
    }

    /** Simpan gambar JPEG ke MediaStore (Pictures/EmonCamera) memakai penulis [write]. */
    private fun insertImage(name: String, write: (OutputStream) -> Unit): Uri? {
        val cr = context.contentResolver
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, PHOTO_DIR)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
        return try {
            val stream = cr.openOutputStream(uri) ?: throw IllegalStateException("Tidak bisa menulis file")
            stream.use(write)
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            cr.update(uri, done, null, null)
            uri
        } catch (e: Exception) {
            cr.delete(uri, null, null)
            null
        }
    }

    // ---------------------------------------------------------------- video
    private fun toggleVideo() {
        if (isRecording) {
            recording?.stop()
            return
        }
        val vc = videoCapture ?: return
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_${stamp()}")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, VIDEO_DIR)
        }
        val opts = MediaStoreOutputOptions.Builder(
            context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(cv).build()
        val pending = try {
            vc.output.prepareRecording(context, opts)
        } catch (e: Exception) {
            message = "Gagal mulai merekam: ${e.message}"
            return
        }
        isRecording = true
        startPending(pending, audio = true, withSound = true) { uri ->
            isRecording = false
            if (settings.sound) sound.play(MediaActionSound.STOP_VIDEO_RECORDING)
            if (uri != null) setLast(uri, live = false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startPending(
        pending: PendingRecording,
        audio: Boolean,
        withSound: Boolean,
        onFinalized: (Uri?) -> Unit
    ) {
        var p = pending
        if (audio && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) p = p.withAudioEnabled()

        if (withSound && settings.sound) sound.play(MediaActionSound.START_VIDEO_RECORDING)
        recording = p.start(mainExecutor) { event ->
            if (event is VideoRecordEvent.Finalize) {
                recording = null
                onFinalized(if (!event.hasError()) event.outputResults.outputUri else null)
            }
        }
    }

    // ---------------------------------------------------------------- galeri mini
    private fun setLast(uri: Uri, live: Boolean) {
        lastUri = uri
        lastIsLive = live
        Thread {
            val bmp = thumbnail(uri, 256)
            handler.post { lastThumb = bmp }
        }.start()
    }

    /** Muat ulang thumbnail dari media terbaru di folder EmonCamera. */
    fun refreshLast() {
        Thread {
            val first = MediaRepo.load(context).firstOrNull()
            handler.post {
                if (first == null) {
                    lastThumb = null; lastUri = null; lastIsLive = false
                } else setLast(first.uri, first.isLive)
            }
        }.start()
    }

    fun thumbnail(uri: Uri, size: Int): Bitmap? = try {
        context.contentResolver.loadThumbnail(uri, Size(size, size), null)
    } catch (e: Exception) { null }

    fun decode(uri: Uri, sample: Int): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
            d.setTargetSampleSize(sample)
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (e: Exception) { null }
}
