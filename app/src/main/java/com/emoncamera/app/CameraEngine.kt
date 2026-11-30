package com.emoncamera.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.hardware.camera2.CameraCharacteristics
import android.util.Rational
import android.view.Surface
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.MediaActionSound
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Size
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.camera.core.ZoomState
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
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.min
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
        const val ROLL_MS = 7000L
        const val VIDEO_DIR = "Movies/EmonCamera"
    }

    val settings = AppSettings(context)

    val previewView = PreviewView(context).apply {
        scaleType = PreviewView.ScaleType.FILL_CENTER
    }

    /** Preview kedua untuk jendela kecil (PiP) di mode Video Ganda. */
    val previewView2 = PreviewView(context).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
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
    var liveEnabled by mutableStateOf(true); private set
    var mode by mutableStateOf(CamMode.FOTO); private set
    /** Mode Video biasa (satu kamera). */
    val videoMode: Boolean get() = mode == CamMode.VIDEO
    /** Mode yang memakai torch (lampu terus) alih-alih flash. */
    val torchMode: Boolean get() = mode == CamMode.VIDEO || mode == CamMode.SELANG || mode == CamMode.GANDA
    /** Live Photo aktif (hanya di mode Foto). */
    val liveActive: Boolean get() = liveEnabled && mode == CamMode.FOTO
    var isRecording by mutableStateOf(false); private set
    var isBusy by mutableStateOf(false); private set
    var shutterTick by mutableIntStateOf(0); private set
    var lastThumb by mutableStateOf<Bitmap?>(null); private set
    var lastUri by mutableStateOf<Uri?>(null); private set
    var lastIsLive by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    // selang waktu
    var tlFrames by mutableIntStateOf(0); private set
    // panorama
    var panoActive by mutableStateOf(false); private set
    var panoKeys by mutableIntStateOf(0); private set
    var panoDir by mutableIntStateOf(0); private set
    // video ganda
    var dualActive by mutableStateOf(false); private set
    var dualSwapped by mutableStateOf(false); private set
    // mode Pro (kontrol manual)
    var proSupported by mutableStateOf(false); private set
    var proAeManual by mutableStateOf(false); private set
    var proIso by mutableIntStateOf(200); private set
    var proShutterNs by mutableStateOf(16_666_666L); private set
    var proAfManual by mutableStateOf(false); private set
    var proFocus by mutableFloatStateOf(0f); private set
    var proWb by mutableIntStateOf(0); private set
    var isoMin by mutableIntStateOf(50); private set
    var isoMax by mutableIntStateOf(1600); private set
    var shutMinNs by mutableStateOf(125_000L); private set
    var shutMaxNs by mutableStateOf(1_000_000_000L); private set
    var focusMaxDiopter by mutableFloatStateOf(0f); private set

    /** Frame terakhir yang dibekukan saat pindah lensa, supaya tidak ada layar hitam. */
    var transitionFrame by mutableStateOf<Bitmap?>(null); private set
    /** Naik tiap kali Live selesai disimpan (UI memakainya untuk getar). */
    var liveDoneTick by mutableIntStateOf(0); private set
    /** Teks proses latar belakang (ditampilkan bersama spinner selama isBusy). */
    var busyLabel by mutableStateOf<String?>(null); private set
    var stabSupported by mutableStateOf(false); private set
    var stabInfo by mutableStateOf("Tidak didukung"); private set

    /** Angka zoom yang ditampilkan ke pengguna (0.6x kalau lensa ultra-wide aktif). */
    val displayZoom: Float get() = if (usingUltra) ULTRA_LABEL * zoomRatio else zoomRatio

    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var recording2: Recording? = null
    private var videoCapture2: VideoCapture<Recorder>? = null
    private var dualPending = 0
    private var dualOk = 0
    private var dualUri: Uri? = null

    private val workExecutor = Executors.newSingleThreadExecutor()
    private var tl: TimelapseEncoder? = null
    private var tlFile: File? = null
    @Volatile private var tlBusy = false
    private var stitcher: PanoramaStitcher? = null
    @Volatile private var panoBusy = false
    private val tlRunnable = object : Runnable {
        override fun run() {
            if (tl == null) return
            tlTick()
            handler.postDelayed(this, settings.tlInterval * 1000L)
        }
    }
    private val panoRunnable = object : Runnable {
        override fun run() {
            if (!panoActive) return
            panoTick()
            handler.postDelayed(this, 130)
        }
    }
    private var owner: LifecycleOwner? = null
    private var expMin = 0
    private var expMax = 0
    private var countdownRunnable: Runnable? = null
    private var ultraSelector: CameraSelector? = null
    private var ultraChecked = false
    private var pendingZoom: Float? = null
    private var stabEis = false
    private var stabOis = false
    private var edgeHq = false
    private var nrHq = false

    // zoom: target terakhir yang diminta (tidak menunggu LiveData kamera yang telat)
    var zoomTarget = 1f; private set
    private var lastZoomCmd = 0L
    private var underflow = 1f
    private var rebinding = false
    private var lastSwitchAt = 0L
    private var zoomLive: LiveData<ZoomState>? = null
    private var zoomObserver: Observer<ZoomState>? = null
    private var streamObserver: Observer<PreviewView.StreamState>? = null
    private var freezeAt = 0L
    private var freezeToken = 0

    // framing Live: foto & klip memakai bidang pandang yang sama (ViewPort 3:4)
    private var viewportBroken = false
    private var boundViewport = false
    private var attemptVp = false

    // pra-rekam (rekaman bergulir)
    private inner class Roll(val file: File) {
        var rec: Recording? = null
        var startedAt = 0L
        var ready = false
        var intentional = false
        var claimed = false
        var onDone: ((Boolean) -> Unit)? = null
    }
    private var roll: Roll? = null
    private var rollFails = 0
    private var rollBroken = false
    private var rollSerial = 0
    private var clipActive = false
    private var visible = true
    private var lifecycleStarted = true
    private var lifecycleHooked = false
    private val rotateRunnable = Runnable {
        roll?.takeIf { !it.claimed }?.let { it.intentional = true; it.rec?.stop() }
    }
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
                if (it.name.startsWith("clip_") || it.name.startsWith("photo_") || it.name.startsWith("roll_") || it.name.startsWith("tl_") || it.name.startsWith("portrait_")) it.delete()
            }
        }.start()
    }

    // ---------------------------------------------------------------- bind
    /** Bekukan frame preview terakhir (ditampilkan UI sambil kamera di-bind ulang). */
    private fun freezeFrame() {
        val bmp = try { previewView.bitmap } catch (e: Exception) { null }
        if (bmp != null) {
            transitionFrame = bmp
            freezeAt = SystemClock.elapsedRealtime()
            val token = ++freezeToken
            // pengaman: lepas frame beku walau stream tidak melapor
            handler.postDelayed({ if (token == freezeToken) transitionFrame = null }, 1500)
        }
    }

    private fun releaseFrame() {
        if (transitionFrame == null) return
        val wait = max(0L, 450L - (SystemClock.elapsedRealtime() - freezeAt))
        val token = freezeToken
        handler.postDelayed({ if (token == freezeToken) transitionFrame = null }, wait)
    }

    fun bind(lifecycleOwner: LifecycleOwner) {
        owner = lifecycleOwner
        hookLifecycle(lifecycleOwner)
        if (camera != null) freezeFrame()
        rebinding = true
        roll?.let { if (!it.claimed) it.intentional = true }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            if (mode == CamMode.GANDA) {
                if (bindDual(provider, lifecycleOwner)) return@addListener
                mode = CamMode.FOTO   // tidak didukung: kembali ke Foto
            }
            dualActive = false
            videoCapture2 = null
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
                // lepas observer kamera lama agar tidak menumpuk
                zoomObserver?.let { zoomLive?.removeObserver(it) }
                provider.unbindAll()
                val useVp = framingWanted() && !viewportBroken
                val group = UseCaseGroup.Builder()
                    .addUseCase(preview).addUseCase(image).addUseCase(video)
                    .also { b ->
                        if (useVp) {
                            val rot = previewView.display?.rotation ?: Surface.ROTATION_0
                            b.setViewPort(
                                ViewPort.Builder(Rational(3, 4), rot).setScaleType(ViewPort.FILL_CENTER).build()
                            )
                        }
                    }.build()
                attemptVp = useVp
                val cam = provider.bindToLifecycle(lifecycleOwner, selector, group)
                boundViewport = useVp
                camera = cam
                imageCapture = image
                videoCapture = video

                val es = cam.cameraInfo.exposureState
                expMin = es.exposureCompensationRange.lower
                expMax = es.exposureCompensationRange.upper
                if (torchOn) cam.cameraControl.enableTorch(true)

                val live = cam.cameraInfo.zoomState
                val obs = Observer<ZoomState> { z ->
                    minZoom = z.minZoomRatio
                    maxZoom = z.maxZoomRatio
                    zoomRatio = z.zoomRatio
                    if (!usingUltra) mainMaxZoom = z.maxZoomRatio
                    // sinkronkan target hanya kalau tidak sedang ada perintah zoom baru
                    if (SystemClock.elapsedRealtime() - lastZoomCmd > 300) zoomTarget = z.zoomRatio
                }
                zoomLive = live
                zoomObserver = obs
                live.observe(lifecycleOwner, obs)

                // lepas frame beku begitu stream baru tampil
                streamObserver?.let { previewView.previewStreamState.removeObserver(it) }
                val so = Observer<PreviewView.StreamState> { st ->
                    if (st == PreviewView.StreamState.STREAMING) releaseFrame()
                }
                streamObserver = so
                previewView.previewStreamState.observe(lifecycleOwner, so)

                pendingZoom?.let { target ->
                    pendingZoom = null
                    val zs = live.value
                    val lo = zs?.minZoomRatio ?: 1f
                    val hi = zs?.maxZoomRatio ?: 1f
                    setZoom(target.coerceIn(lo, hi))
                }

                readStabilizerSupport(cam)
                applyCaptureOptions()
                rebinding = false
                updateRoll()
            } catch (e: Exception) {
                if (attemptVp) {
                    // framing 3:4 tidak didukung HP ini: ulangi tanpa ViewPort
                    viewportBroken = true
                    attemptVp = false
                    boundViewport = false
                    bind(lifecycleOwner)
                } else if (usingUltra) {
                    usingUltra = false
                    message = "Lensa ultra-wide gagal dibuka, kembali ke 1x"
                    bind(lifecycleOwner)
                } else {
                    rebinding = false
                    transitionFrame = null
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

            // lensa utama = yang dipilih CameraX untuk kamera belakang default
            val main = CameraSelector.DEFAULT_BACK_CAMERA.filter(provider.availableCameraInfos).firstOrNull()
                ?: backs.first()
            val mainFov = fov(main)
            val best = backs.filter { it != main }.maxByOrNull { fov(it) } ?: return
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
        if (mode == CamMode.GANDA) { swapDual(); return }
        cancelCountdown()
        usingUltra = false
        pendingZoom = null
        zoomTarget = 1f
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK)
            CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        owner?.let { bind(it) }
    }

    /** Ganti mode kamera. Tidak bisa saat sedang merekam / memproses. */
    fun selectMode(m: CamMode) {
        if (isRecording || isBusy || m == mode) return
        cancelCountdown()
        val old = mode
        mode = m
        if (!torchMode && torchOn) setTorch(false)
        if (m == CamMode.PRO && !proSupported) message = "Kontrol manual terbatas di HP ini"
        if (m == CamMode.GANDA || old == CamMode.GANDA) {
            owner?.let { bind(it) }
            return
        }
        applyCaptureOptions()
        updateRoll()
        rebindForFraming()
    }

    fun toggleLive() {
        if (isBusy || isRecording) return
        if (mode != CamMode.FOTO) { selectMode(CamMode.FOTO); return }
        liveEnabled = !liveEnabled
        applyStabilizer()
        updateRoll()
        rebindForFraming()
    }

    // ---------------------------------------------------------------- zoom / flash / exposure / fokus
    fun setZoom(ratio: Float) {
        val r = ratio.coerceIn(minZoom, maxZoom)
        zoomTarget = r
        lastZoomCmd = SystemClock.elapsedRealtime()
        camera?.cameraControl?.setZoomRatio(r)
    }

    /**
     * Cubit jari. Di lensa utama, cubit ke dalam melewati 1x akan pindah ke ultra-wide (0.6x),
     * dan di ultra-wide, cubit keluar melewati 1x akan kembali ke lensa utama.
     */
    fun pinchZoom(scale: Float) {
        if (scale == 1f) return
        val canSwitch = lensFacing == CameraSelector.LENS_FACING_BACK && hasUltra &&
            minZoom >= 0.99f && !rebinding && !isRecording && !isBusy &&
            SystemClock.elapsedRealtime() - lastSwitchAt > 700
        if (canSwitch) {
            if (!usingUltra) {
                if (zoomTarget <= minZoom + 0.02f && scale < 1f) {
                    underflow *= scale
                    if (underflow < 0.9f) { underflow = 1f; switchLens(true, null); return }
                } else underflow = 1f
            } else if (zoomTarget * scale >= 1f / ULTRA_LABEL) {
                switchLens(false, 1f)
                return
            }
        }
        setZoom(zoomTarget * scale)
    }

    /**
     * Tombol preset zoom (0.6 / 1 / 2 / 5).
     * - Kalau cukup dengan zoom biasa, panggil [smooth] (animasi dari layar).
     * - 0.6x: pakai zoom < 1x lensa utama bila ada, kalau tidak pindah ke lensa ultra-wide terpisah.
     */
    fun selectPreset(p: Float, smooth: (Float) -> Unit) {
        if (rebinding) return
        if (lensFacing != CameraSelector.LENS_FACING_BACK) { smooth(p); return }
        if (p < 1f) {
            when {
                usingUltra -> smooth(1f)
                // lensa utama sendiri bisa zoom < 1x (kamera logis): pakai nilai terdekat yang tersedia
                minZoom < 0.99f -> smooth(max(p, minZoom))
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
        lastSwitchAt = SystemClock.elapsedRealtime()
        usingUltra = ultra
        pendingZoom = zoomAfter
        zoomTarget = zoomAfter ?: 1f
        owner?.let { bind(it) }
    }

    // ---------------------------------------------------------------- stabilizer
    /** Baca kemampuan stabilizer kamera yang sedang aktif (OIS = optik, EIS = elektronik). */
    @OptIn(ExperimentalCamera2Interop::class)
    private fun readStabilizerSupport(cam: Camera) {
        stabEis = false
        stabOis = false
        edgeHq = false
        nrHq = false
        proSupported = false
        try {
            val c2 = Camera2CameraInfo.from(cam.cameraInfo)
            stabEis = c2.getCameraCharacteristic(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                ?.contains(CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON) == true
            stabOis = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                ?.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON) == true
            edgeHq = c2.getCameraCharacteristic(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES)
                ?.contains(CameraMetadata.EDGE_MODE_HIGH_QUALITY) == true
            nrHq = c2.getCameraCharacteristic(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES)
                ?.contains(CameraMetadata.NOISE_REDUCTION_MODE_HIGH_QUALITY) == true
            // kemampuan kontrol manual (mode Pro)
            val caps = c2.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            val manual = caps?.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) == true
            val isoR = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val expR = c2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            if (manual && isoR != null && expR != null) {
                isoMin = isoR.lower
                isoMax = min(isoR.upper, 6400)
                shutMinNs = max(expR.lower, 125_000L)          // paling cepat ~1/8000
                shutMaxNs = min(expR.upper, 2_000_000_000L)    // paling lambat 2 dtk
                proIso = proIso.coerceIn(isoMin, isoMax)
                proShutterNs = proShutterNs.coerceIn(shutMinNs, shutMaxNs)
                proSupported = true
            }
            focusMaxDiopter = c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
        } catch (e: Exception) { }
        stabSupported = stabEis || stabOis
        stabInfo = when {
            stabEis && stabOis -> "OIS + EIS"
            stabOis -> "OIS (optik)"
            stabEis -> "EIS (elektronik)"
            else -> "Tidak didukung"
        }
    }

    /**
     * Terapkan opsi kamera langsung ke kamera yang sedang jalan (tanpa bind ulang):
     * - Stabilizer: OIS aktif terus; EIS hanya saat Video / Live (EIS sedikit memotong bidang pandang).
     * - Penjernih (level 2+): mode tepi & peredam noise kualitas tinggi dari ISP kamera.
     */
    @OptIn(ExperimentalCamera2Interop::class)
    fun applyCaptureOptions() {
        val cam = camera ?: return
        try {
            val on = settings.stabilizer
            val b = CaptureRequestOptions.Builder()
            if (stabOis) b.setCaptureRequestOption(
                CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                if (on) CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON
                else CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF
            )
            if (stabEis) b.setCaptureRequestOption(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                if (on && (videoMode || mode == CamMode.GANDA || liveActive)) CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON
                else CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF
            )
            if (settings.clarity >= 2) {
                if (edgeHq) b.setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE, CameraMetadata.EDGE_MODE_HIGH_QUALITY
                )
                if (nrHq) b.setCaptureRequestOption(
                    CaptureRequest.NOISE_REDUCTION_MODE, CameraMetadata.NOISE_REDUCTION_MODE_HIGH_QUALITY
                )
            }
            // panorama: kunci exposure & white balance supaya warna antar bingkai sama
            if (panoActive) {
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
            }
            // mode Pro: kontrol manual
            if (mode == CamMode.PRO && proSupported) {
                if (proAeManual) {
                    val exp = proShutterNs.coerceIn(shutMinNs, shutMaxNs)
                    b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
                    b.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exp)
                    b.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, proIso.coerceIn(isoMin, isoMax))
                    b.setCaptureRequestOption(CaptureRequest.SENSOR_FRAME_DURATION, max(exp, 33_333_333L))
                }
                if (proAfManual && focusMaxDiopter > 0f) {
                    b.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                    b.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, proFocus.coerceIn(0f, focusMaxDiopter))
                }
                if (proWb != 0) {
                    b.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbModeFor(proWb))
                }
            }
            Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(b.build())
        } catch (e: Exception) { }
    }

    fun applyStabilizer() { applyCaptureOptions(); updateRoll() }

    /** Penjernih: Mati -> Lembut -> Standar -> Kuat -> Mati. */
    fun cycleClarity() {
        val next = (settings.clarity + 1) % Enhancer.NAMES.size
        settings.setClarity(next)
        applyCaptureOptions()
        message = "Penjernih: ${Enhancer.NAMES[next]}"
    }

    /** Durasi klip Live: 2 -> 3 -> 4 -> 5 -> 2 detik. */
    fun cycleLiveSeconds() {
        if (isBusy) return
        val next = if (settings.liveSeconds >= 5) 2 else settings.liveSeconds + 1
        settings.setLiveSeconds(next)
        message = "Klip Live: $next detik"
    }

    fun toggleStabilizer() {
        if (!stabSupported) { message = "Stabilizer tidak didukung kamera ini"; return }
        settings.setStabilizer(!settings.stabilizer)
        applyCaptureOptions()
        message = if (settings.stabilizer) "Stabilizer aktif" else "Stabilizer mati"
    }

    /** Foto: Off -> Auto -> On. Video: nyala/matikan senter (torch). */
    fun cycleFlash() {
        if (torchMode) { setTorch(!torchOn); return }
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
        // sedang menyimpan / menjahit: abaikan ketukan rana (mencegah rekaman ganda saat memproses)
        if (isBusy) return
        when (mode) {
            CamMode.VIDEO -> toggleVideo()
            CamMode.FOTO -> if (liveEnabled) captureLive() else capturePhoto()
            CamMode.POTRET -> capturePortrait()
            CamMode.PRO -> capturePhoto()
            CamMode.SELANG -> toggleTimelapse()
            CamMode.PANORAMA -> togglePanorama()
            CamMode.GANDA -> toggleDual()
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
        busyLabel = if (settings.clarity > 0) "Mempertajam foto…" else null
        val id = stamp()
        val still = File(context.cacheDir, "photo_$id.jpg")
        takeStill(still) { ok ->
            if (!ok) { isBusy = false; return@takeStill }
            Thread {
                // penjernih (software) lalu simpan ke galeri
                if (settings.clarity > 0) Enhancer.enhance(still, settings.clarity)
                val uri = try {
                    insertImage("IMG_$id") { out -> still.inputStream().use { it.copyTo(out) } }
                } catch (e: Exception) { null }
                still.delete()
                handler.post {
                    isBusy = false
                    if (uri != null) setLast(uri, live = false) else message = "Gagal menyimpan foto"
                }
            }.start()
        }
    }

    // ---------------------------------------------------------------- Potret (blur latar belakang)
    /**
     * Foto potret: orang dipisahkan dari latar lalu latar diburamkan (kekuatan = Pengaturan blur).
     * Foto asli ikut disimpan (bisa dimatikan) supaya blur bisa diubah lagi di galeri.
     * Kalau blur gagal, foto tetap tersimpan biasa.
     */
    private fun capturePortrait() {
        if (isBusy) return
        isBusy = true
        busyLabel = "Memproses potret…"
        val id = stamp()
        val still = File(context.cacheDir, "photo_$id.jpg")
        takeStill(still) { ok ->
            if (!ok) { isBusy = false; busyLabel = null; return@takeStill }
            Thread {
                var uri: Uri? = null
                var note: String? = null
                val strength = settings.blur / 100f
                try {
                    if (settings.clarity > 0) Enhancer.enhance(still, settings.clarity)
                    if (strength > 0.01f) {
                        val base = BackgroundBlur.decodeFile(still, 4096)
                        val r = if (base != null) BackgroundBlur.portrait(base, strength) else null
                        base?.recycle()
                        if (r != null) {
                            val out = File(context.cacheDir, "portrait_$id.jpg")
                            BackgroundBlur.writeJpeg(context, r.bitmap, out, exifFile = still)
                            r.bitmap.recycle()
                            if (settings.portraitKeepOriginal) {
                                insertImage("IMG_$id") { o -> still.inputStream().use { it.copyTo(o) } }
                            }
                            uri = insertImage("POTRET_$id") { o -> out.inputStream().use { it.copyTo(o) } }
                            out.delete()
                            if (r.fallback) note = "Tidak ada orang terdeteksi, blur memakai fokus tengah"
                        } else note = "Blur gagal, foto disimpan biasa"
                    }
                } catch (e: Throwable) {
                    note = "Blur gagal, foto disimpan biasa"
                }
                if (uri == null) {
                    uri = try {
                        insertImage("IMG_$id") { o -> still.inputStream().use { it.copyTo(o) } }
                    } catch (e: Exception) { null }
                }
                still.delete()
                handler.post {
                    isBusy = false
                    busyLabel = null
                    if (uri != null) {
                        setLast(uri, live = false)
                        note?.let { message = it }
                    } else message = "Gagal menyimpan foto"
                }
            }.start()
        }
    }

    /** Simpan gambar hasil edit (mis. blur dari galeri) sebagai salinan baru. Panggil dari thread latar belakang. */
    fun saveEditedPhoto(bmp: Bitmap, prefix: String, exifSource: Uri?): Uri? {
        val tmp = File(context.cacheDir, "portrait_${stamp()}.jpg")
        return try {
            BackgroundBlur.writeJpeg(context, bmp, tmp, exifUri = exifSource)
            insertImage("${prefix}_${stamp()}") { o -> tmp.inputStream().use { it.copyTo(o) } }
        } catch (e: Throwable) {
            null
        } finally {
            tmp.delete()
        }
    }

    // ---------------------------------------------------------------- Live Photo (Motion Photo)
    private fun framingWanted() = liveActive

    private fun rebindForFraming() {
        if (camera == null || rebinding || isBusy) return
        val want = framingWanted() && !viewportBroken
        if (want != boundViewport) owner?.let { bind(it) }
    }

    private fun hookLifecycle(o: LifecycleOwner) {
        if (lifecycleHooked) return
        lifecycleHooked = true
        lifecycleStarted = o.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        o.lifecycle.addObserver(LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> { lifecycleStarted = true; handler.post { updateRoll() } }
                Lifecycle.Event.ON_STOP -> {
                    lifecycleStarted = false
                    stopRoll()
                    if (tl != null) stopTimelapse()
                    if (panoActive) finishPano()
                }
                else -> {}
            }
        })
    }

    /** Dipanggil layar: rekaman bergulir hanya jalan saat layar kamera terlihat. */
    fun setCameraVisible(v: Boolean) {
        visible = v
        updateRoll()
    }

    // -------- pra-rekam: rekaman bergulir ~7 dtk per segmen, dibuang kalau tidak dipakai
    private fun wantRoll() = settings.livePreroll && !rollBroken && liveActive &&
        visible && lifecycleStarted && camera != null && !rebinding && !isRecording

    private fun updateRoll() {
        if (clipActive) return
        if (wantRoll()) { if (roll == null) startRoll() } else stopRoll()
    }

    private fun stopRoll() {
        handler.removeCallbacks(rotateRunnable)
        roll?.let { if (!it.claimed) { it.intentional = true; it.rec?.stop() } }
    }

    @SuppressLint("MissingPermission")
    private fun startRoll() {
        val vc = videoCapture ?: return
        val f = File(context.cacheDir, "roll_${rollSerial++}.mp4")
        val r = Roll(f)
        try {
            var p = vc.output.prepareRecording(context, FileOutputOptions.Builder(f).build())
            if (settings.liveAudio && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) p = p.withAudioEnabled()
            roll = r
            r.rec = p.start(mainExecutor) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        r.startedAt = SystemClock.elapsedRealtime()
                        r.ready = true
                        if (!r.claimed) {
                            handler.removeCallbacks(rotateRunnable)
                            handler.postDelayed(rotateRunnable, ROLL_MS)
                        }
                    }
                    is VideoRecordEvent.Finalize -> onRollFinalized(r, event)
                    else -> {}
                }
            }
        } catch (e: Exception) {
            if (roll === r) roll = null
            f.delete()
            noteRollFailure()
        }
    }

    private fun onRollFinalized(r: Roll, event: VideoRecordEvent.Finalize) {
        if (roll === r) roll = null
        val soft = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
            event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED
        val ok = !event.hasError() || soft
        if (r.claimed) {
            r.onDone?.invoke(ok)
            return
        }
        r.file.delete()
        if (ok) rollFails = 0
        else if (!r.intentional) noteRollFailure()
        handler.post { updateRoll() }
    }

    private fun noteRollFailure() {
        rollFails++
        if (rollFails >= 3 && !rollBroken) {
            rollBroken = true
            message = "Pra-rekam tidak didukung HP ini, Live memakai mode biasa"
        }
    }

    /** Ambil alih rekaman bergulir untuk dipakai jepretan ini (null = tidak tersedia). */
    private fun claimRoll(): Roll? {
        val r = roll ?: return null
        if (!r.ready || r.claimed || r.intentional || r.rec == null) return null
        r.claimed = true
        handler.removeCallbacks(rotateRunnable)
        return r
    }

    /** Tunggu sampai rekaman bergulir benar-benar berhenti (maks ~1 dtk), lalu jalankan [then]. */
    private fun awaitRollIdle(then: () -> Unit) {
        stopRoll()
        var tries = 0
        val check = object : Runnable {
            override fun run() {
                if (roll == null || ++tries > 20) then() else handler.postDelayed(this, 50)
            }
        }
        check.run()
    }

    /**
     * Live Photo ala iPhone: klip berisi bagian SEBELUM jepret (dari rekaman bergulir) + SESUDAH jepret,
     * foto diambil tepat saat rana ditekan. Semuanya digabung jadi satu file Motion Photo (JPEG + XMP + MP4).
     *
     * Kalau pra-rekam tidak tersedia (mis. baru dibuka atau HP tidak mendukung), klip direkam setelah jepret
     * saja. Kalau jepretan foto gagal tapi klip jadi, foto diambil dari frame klip; hasil Live diperiksa ulang
     * setelah disimpan supaya tidak jadi "foto biasa".
     */
    private fun captureLive() {
        if (isBusy) return
        isBusy = true
        busyLabel = null
        clipActive = true
        val id = stamp()
        val clip = File(context.cacheDir, "clip_$id.mp4")
        val still = File(context.cacheDir, "photo_$id.jpg")
        val totalMs = settings.liveSeconds * 1000L
        val frac = when (settings.liveMoment) { 0 -> 0.30f; 2 -> 0.70f; else -> 0.50f }
        val wantPre = (totalMs * frac).toLong()
        val wantPost = totalMs - wantPre
        val shutterAt = SystemClock.elapsedRealtime()
        val r = claimRoll()

        var photoUs = wantPre * 1000L        // posisi foto di dalam klip (us)
        var stillOk: Boolean? = null
        var clipOk: Boolean? = null
        var finished = false

        fun finish() {
            if (finished) return
            val s = stillOk ?: return
            val c = clipOk ?: return
            finished = true
            Thread {
                var clipGood = false
                if (r != null) {
                    // potong rekaman bergulir menjadi [sebelum jepret .. sesudah jepret]
                    if (c && r.file.length() > 1024) {
                        val shutterRel = (shutterAt - r.startedAt).coerceAtLeast(0L) * 1000L
                        val preAvailUs = (shutterRel - 150_000L).coerceAtLeast(0L)
                        val startUs = (shutterRel - minOf(wantPre * 1000L, preAvailUs)).coerceAtLeast(0L)
                        val base = ClipTrimmer.trim(r.file, clip, startUs)
                        if (base >= 0 && clip.length() > 1024) {
                            clipGood = true
                            photoUs = (shutterRel - base).coerceAtLeast(0L)
                        } else {
                            // pemotongan gagal: pakai seluruh segmen apa adanya
                            try { r.file.copyTo(clip, overwrite = true); clipGood = clip.length() > 1024 } catch (e: Exception) { }
                            photoUs = shutterRel
                        }
                    }
                    r.file.delete()
                } else clipGood = c && clip.length() > 1024

                var haveStill = s && still.length() > 0
                // cadangan: ambil foto dari frame klip bila jepretan gagal
                if (!haveStill && clipGood) haveStill = frameFromClip(clip, photoUs, still)
                if (haveStill && settings.clarity > 0) Enhancer.enhance(still, settings.clarity)

                var live = false
                val uri: Uri? = try {
                    when {
                        haveStill && clipGood -> {
                            val u = insertImage("LIVE_$id") { out -> MotionPhoto.write(still, clip, out, photoUs) }
                            live = u != null && MotionPhoto.clipLength(context, u) != null
                            u
                        }
                        haveStill -> insertImage("IMG_$id") { out -> still.inputStream().use { it.copyTo(out) } }
                        else -> null
                    }
                } catch (e: Exception) { null }

                if (live && settings.liveSaveClip) saveClipVideo(clip, id)
                still.delete()
                clip.delete()
                handler.post {
                    isBusy = false
                    if (uri != null) {
                        setLast(uri, live = live)
                        liveDoneTick++
                        if (!live) message = "Klip Live gagal, foto disimpan biasa"
                    } else message = "Gagal menyimpan Live Photo"
                    updateRoll()
                }
            }.start()
        }

        if (r != null) {
            // ada rekaman bergulir: foto diambil SEKARANG, klip dilanjutkan sampai sisa waktu sesudah jepret
            r.onDone = { ok ->
                clipOk = ok
                clipActive = false
                handler.post { updateRoll() }   // mulai bergulir lagi untuk jepretan berikutnya
                finish()
            }
            takeStill(still) { ok -> stillOk = ok; finish() }
            handler.postDelayed({ r.rec?.stop() }, wantPost)
        } else {
            // cadangan: rekam setelah jepret saja
            var photoAtMs = wantPre
            val startedAt = SystemClock.elapsedRealtime()
            awaitRollIdle {
                beginClip(clip) { ok ->
                    clipOk = ok
                    clipActive = false
                    handler.post { updateRoll() }
                    finish()
                }
                val t0 = SystemClock.elapsedRealtime()
                handler.postDelayed({
                    photoAtMs = SystemClock.elapsedRealtime() - t0
                    photoUs = photoAtMs * 1000L
                    takeStill(still) { ok -> stillOk = ok; finish() }
                }, wantPre)
                handler.postDelayed({ recording?.stop() }, totalMs)
            }
        }
    }

    /** Ambil satu frame dari klip sebagai JPEG (cadangan kalau jepretan foto gagal). */
    private fun frameFromClip(clip: File, atUs: Long, dest: File): Boolean {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(clip.absolutePath)
            val bmp = r.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST) ?: return false
            dest.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            bmp.recycle()
            dest.length() > 0
        } catch (e: Exception) { false } finally {
            try { r.release() } catch (e: Exception) { }
        }
    }

    /** Simpan klip Live juga sebagai video MP4 di Movies/EmonCamera. */
    private fun saveClipVideo(clip: File, id: String): Boolean {
        val cr = context.contentResolver
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "CLIP_$id.mp4")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, VIDEO_DIR)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return false
        return try {
            val out = cr.openOutputStream(uri) ?: throw IllegalStateException("Tidak bisa menulis file")
            out.use { o -> clip.inputStream().use { it.copyTo(o) } }
            cr.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            true
        } catch (e: Exception) {
            cr.delete(uri, null, null)
            false
        }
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
                val softError = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
                    event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED
                onFinalized(if (!event.hasError() || softError) event.outputResults.outputUri else null)
            }
        }
    }

    // ---------------------------------------------------------------- Pro (kontrol manual)
    private fun awbModeFor(i: Int) = when (i) {
        1 -> CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT
        2 -> CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
        3 -> CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT
        4 -> CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT
        else -> CameraMetadata.CONTROL_AWB_MODE_AUTO
    }

    private var applyScheduled = false
    private val applyRunnable = Runnable { applyScheduled = false; applyCaptureOptions() }

    /** Gabungkan banyak perubahan slider menjadi satu kiriman ke kamera (selalu memakai nilai terbaru). */
    private fun requestApply() {
        if (applyScheduled) return
        applyScheduled = true
        handler.postDelayed(applyRunnable, 45)
    }

    fun updateProAe(v: Boolean) { proAeManual = v; applyCaptureOptions() }
    fun updateProIso(v: Int) { proIso = v.coerceIn(isoMin, isoMax); requestApply() }
    fun updateProShutter(ns: Long) { proShutterNs = ns.coerceIn(shutMinNs, shutMaxNs); requestApply() }
    fun updateProAf(v: Boolean) { proAfManual = v; applyCaptureOptions() }
    fun updateProFocus(d: Float) { proFocus = d.coerceIn(0f, max(focusMaxDiopter, 0.01f)); requestApply() }
    fun updateProWb(i: Int) { proWb = i; applyCaptureOptions() }
    fun resetPro() {
        proAeManual = false; proAfManual = false; proWb = 0
        proIso = 200.coerceIn(isoMin, isoMax)
        proShutterNs = 16_666_666L.coerceIn(shutMinNs, shutMaxNs)
        proFocus = 0f
        applyCaptureOptions()
    }

    // ---------------------------------------------------------------- Selang waktu
    /** Mulai / selesai merekam selang waktu. Bingkai diambil dari preview tiap N detik lalu dijadikan video 30 fps. */
    private fun toggleTimelapse() {
        if (tl != null) { stopTimelapse(); return }
        val first = try { previewView.bitmap } catch (e: Exception) { null }
        if (first == null) { message = "Preview belum siap, coba lagi"; return }
        val sc = min(1f, 1920f / max(first.width, first.height).toFloat())
        val w = max(16, (first.width * sc).toInt() / 16 * 16)
        val h = max(16, (first.height * sc).toInt() / 16 * 16)
        val file = File(context.cacheDir, "tl_${stamp()}.mp4")
        val enc = TimelapseEncoder(file, w, h, 30)
        try {
            enc.start()
        } catch (e: Exception) {
            enc.abort()
            first.recycle()
            message = "Selang waktu tidak didukung HP ini"
            return
        }
        tl = enc
        tlFile = file
        tlFrames = 0
        isRecording = true
        previewView.keepScreenOn = true
        if (settings.sound) sound.play(MediaActionSound.START_VIDEO_RECORDING)
        workExecutor.execute {
            try {
                enc.addFrame(first)
                handler.post { tlFrames = enc.frameCount }
            } catch (e: Exception) {
                handler.post { message = "Encoder gagal merekam"; stopTimelapse(discard = true) }
            } finally {
                first.recycle()
            }
        }
        handler.postDelayed(tlRunnable, settings.tlInterval * 1000L)
    }

    private fun tlTick() {
        val enc = tl ?: return
        if (tlBusy) return
        val bmp = try { previewView.bitmap } catch (e: Exception) { null } ?: return
        tlBusy = true
        workExecutor.execute {
            try {
                enc.addFrame(bmp)
                handler.post { tlFrames = enc.frameCount }
            } catch (e: Exception) {
                handler.post { message = "Encoder gagal merekam"; stopTimelapse(discard = true) }
            } finally {
                bmp.recycle()
                tlBusy = false
            }
        }
    }

    private fun stopTimelapse(discard: Boolean = false) {
        val enc = tl ?: return
        tl = null
        handler.removeCallbacks(tlRunnable)
        previewView.keepScreenOn = false
        val file = tlFile
        val frames = tlFrames
        isBusy = true
        busyLabel = if (discard) null else "Menyimpan selang waktu…"
        if (!discard) message = null
        workExecutor.execute {
            var uri: Uri? = null
            val ok = if (discard) { enc.abort(); false } else enc.finish()
            val n = enc.frameCount
            if (ok && n >= 2 && file != null) uri = saveVideoFile(file, "TL_${stamp()}")
            file?.delete()
            handler.post {
                isRecording = false
                isBusy = false
                if (settings.sound) sound.play(MediaActionSound.STOP_VIDEO_RECORDING)
                if (uri != null) {
                    setLast(uri, live = false)
                    message = "Selang waktu tersimpan ($n bingkai, ${"%.1f".format(n / 30f)} dtk)"
                } else if (!discard) {
                    message = if (frames < 2) "Terlalu singkat, ambil minimal 2 bingkai" else "Selang waktu gagal disimpan"
                }
            }
        }
    }

    fun cycleTlInterval() {
        if (isRecording) return
        val list = listOf(1, 2, 3, 5, 10, 30)
        val next = list[(list.indexOf(settings.tlInterval).let { if (it < 0) 0 else it } + 1) % list.size]
        settings.setTlInterval(next)
        message = "Selang waktu: tiap $next detik"
    }

    // ---------------------------------------------------------------- Panorama
    private fun togglePanorama() {
        if (panoActive) finishPano() else startPano()
    }

    private fun startPano() {
        stitcher?.release()
        stitcher = PanoramaStitcher()
        panoKeys = 0
        panoDir = 0
        panoActive = true
        isRecording = true
        previewView.keepScreenOn = true
        applyCaptureOptions()   // kunci AE/AWB
        if (settings.sound) sound.play(MediaActionSound.START_VIDEO_RECORDING)
        handler.post(panoRunnable)
    }

    private fun panoTick() {
        val st = stitcher ?: return
        if (panoBusy) return
        val bmp = try { previewView.bitmap } catch (e: Exception) { null } ?: return
        panoBusy = true
        workExecutor.execute {
            try {
                st.add(bmp)
                val keys = st.keyCount
                val dir = st.direction
                handler.post {
                    panoKeys = keys
                    panoDir = dir
                    if (keys >= PanoramaStitcher.MAX_KEYS) finishPano()
                }
            } catch (e: Throwable) {
                // bingkai ini dilewati
            } finally {
                bmp.recycle()
                panoBusy = false
            }
        }
    }

    private fun finishPano() {
        if (!panoActive) return
        panoActive = false
        handler.removeCallbacks(panoRunnable)
        previewView.keepScreenOn = false
        applyCaptureOptions()
        val st = stitcher
        stitcher = null
        isBusy = true
        busyLabel = "Menjahit panorama…"
        workExecutor.execute {
            var uri: Uri? = null
            try {
                val out = st?.build()
                if (out != null) {
                    uri = insertImage("PANO_${stamp()}") { o -> out.compress(Bitmap.CompressFormat.JPEG, 92, o) }
                    out.recycle()
                }
            } catch (e: Throwable) {
                uri = null
            }
            st?.release()
            handler.post {
                isRecording = false
                isBusy = false
                if (settings.sound) sound.play(MediaActionSound.STOP_VIDEO_RECORDING)
                if (uri != null) {
                    setLast(uri, live = false)
                    message = "Panorama tersimpan"
                } else message = "Panorama gagal. Geser lebih pelan ke satu arah dan pilih pemandangan yang bertekstur"
            }
        }
    }

    // ---------------------------------------------------------------- Video ganda (dua kamera sekaligus)
    @OptIn(ExperimentalCamera2Interop::class)
    private fun facingOf(i: androidx.camera.core.CameraInfo): Int? = try {
        Camera2CameraInfo.from(i).getCameraCharacteristic(CameraCharacteristics.LENS_FACING)
    } catch (e: Exception) { null }

    /** Bind kamera belakang + depan sekaligus. false = tidak didukung (pesan sudah diisi). */
    @OptIn(ExperimentalCamera2Interop::class)
    private fun bindDual(provider: ProcessCameraProvider, lo: LifecycleOwner): Boolean {
        if (Build.VERSION.SDK_INT < 30) {
            message = "Video ganda butuh Android 11 ke atas"
            rebinding = false
            return false
        }
        return try {
            var back: androidx.camera.core.CameraInfo? = null
            var front: androidx.camera.core.CameraInfo? = null
            for (combo in provider.availableConcurrentCameraInfos) {
                val b = combo.firstOrNull { facingOf(it) == CameraCharacteristics.LENS_FACING_BACK }
                val f = combo.firstOrNull { facingOf(it) == CameraCharacteristics.LENS_FACING_FRONT }
                if (b != null && f != null) { back = b; front = f; break }
            }
            if (back == null || front == null) {
                message = "HP ini tidak mendukung dua kamera sekaligus"
                rebinding = false
                return false
            }
            val primary = if (dualSwapped) front else back
            val secondary = if (dualSwapped) back else front

            fun recorder() = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)))
                .build()
            val p1 = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val p2 = Preview.Builder().build().also { it.setSurfaceProvider(previewView2.surfaceProvider) }
            val v1 = VideoCapture.withOutput(recorder())
            val v2 = VideoCapture.withOutput(recorder())
            val g1 = UseCaseGroup.Builder().addUseCase(p1).addUseCase(v1).build()
            val g2 = UseCaseGroup.Builder().addUseCase(p2).addUseCase(v2).build()

            zoomObserver?.let { zoomLive?.removeObserver(it) }
            provider.unbindAll()
            val cc = provider.bindToLifecycle(
                listOf(
                    ConcurrentCamera.SingleCameraConfig(primary.cameraSelector, g1, lo),
                    ConcurrentCamera.SingleCameraConfig(secondary.cameraSelector, g2, lo)
                )
            )
            camera = cc.cameras[0]
            imageCapture = null
            videoCapture = v1
            videoCapture2 = v2
            dualActive = true
            boundViewport = false
            usingUltra = false
            readStabilizerSupport(cc.cameras[0])
            applyCaptureOptions()
            rebinding = false
            transitionFrame = null
            true
        } catch (e: Exception) {
            message = "Video ganda gagal dibuka: ${e.message}"
            rebinding = false
            transitionFrame = null
            false
        }
    }

    fun swapDual() {
        if (!dualActive || isRecording || isBusy) return
        dualSwapped = !dualSwapped
        owner?.let { bind(it) }
    }

    private fun toggleDual() {
        if (isRecording) {
            recording?.stop()
            recording2?.stop()
            return
        }
        val v1 = videoCapture
        val v2 = videoCapture2
        if (!dualActive || v1 == null || v2 == null) { message = "Kamera ganda belum siap"; return }
        val id = stamp()
        fun opts(name: String) = MediaStoreOutputOptions.Builder(
            context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, VIDEO_DIR)
        }).build()
        val firstName = "DUAL_${if (dualSwapped) "DEPAN" else "BELAKANG"}_$id"
        val secondName = "DUAL_${if (dualSwapped) "BELAKANG" else "DEPAN"}_$id"
        val pend1 = try { v1.output.prepareRecording(context, opts(firstName)) } catch (e: Exception) {
            message = "Gagal mulai merekam: ${e.message}"; return
        }
        val pend2 = try { v2.output.prepareRecording(context, opts(secondName)) } catch (e: Exception) {
            message = "Gagal mulai merekam: ${e.message}"; return
        }
        dualPending = 2
        dualOk = 0
        dualUri = null
        isRecording = true
        startPending(pend1, audio = true, withSound = true) { uri -> dualDone(uri) }
        recording2 = pend2.start(mainExecutor) { event ->
            if (event is VideoRecordEvent.Finalize) {
                recording2 = null
                val soft = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
                    event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED
                dualDone(if (!event.hasError() || soft) event.outputResults.outputUri else null)
            }
        }
    }

    private fun dualDone(uri: Uri?) {
        dualPending--
        if (uri != null) {
            dualOk++
            if (dualUri == null) dualUri = uri
        }
        if (dualPending <= 0) {
            isRecording = false
            if (settings.sound) sound.play(MediaActionSound.STOP_VIDEO_RECORDING)
            val u = dualUri
            if (u != null) {
                setLast(u, live = false)
                message = if (dualOk >= 2) "Tersimpan 2 video (belakang dan depan)" else "Hanya 1 video yang tersimpan"
            } else message = "Gagal merekam video ganda"
            dualUri = null
        }
    }

    /** Simpan file video dari cache ke Movies/EmonCamera. */
    private fun saveVideoFile(file: File, displayName: String): Uri? {
        val cr = context.contentResolver
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$displayName.mp4")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, VIDEO_DIR)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
        return try {
            val out = cr.openOutputStream(uri) ?: throw IllegalStateException("Tidak bisa menulis file")
            out.use { o -> file.inputStream().use { it.copyTo(o) } }
            cr.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            uri
        } catch (e: Exception) {
            cr.delete(uri, null, null)
            null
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
