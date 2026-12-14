package com.faris.island.island

import android.view.Choreographer
import com.faris.island.core.ScreenState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Pengaturan "Ombak musik" dari Settings. IslandRoot menyalinnya setiap perubahan. */
object WaveTuning {
    var enabled: Boolean by mutableStateOf(true)
}

/** Kecepatan fase bersama (rad per ms). Pelan: satu naik-turun sekitar setiap 2 detik. */
internal const val WAVE_RAD_PER_MS = 0.0035f

private const val SPIN_WRITE_INTERVAL_MS = 33L

/**
 * SATU sumber fase untuk semua animasi ombak. Loop Choreographer hanya berjalan saat ada pemakai aktif
 * (refcount) dan berhenti total bila tidak ada. Fase ditulis ~30 kali per detik agar gambar ulang tidak
 * berlebihan; dengan gerak sepelan ini langkah 30 Hz tetap terlihat mulus.
 */
object WaveClock {
    /** Fase bersama dalam radian. */
    val phase: MutableFloatState = mutableFloatStateOf(0f)

    private const val MAX_DT_MS = 50f
    private const val WRITE_INTERVAL_MS = 32L
    private val scope by lazy { CoroutineScope(Dispatchers.Main.immediate + SupervisorJob()) }
    private var refs = 0
    private var running = false
    private var scheduled = false
    private var lastNanos = -1L
    private var visibilityJob: Job? = null

    private val callback = Choreographer.FrameCallback { nanos -> tick(nanos) }

    @Synchronized
    fun acquire() {
        refs++
        running = true
        ensureVisibilityObserver()
        scheduleIfVisible()
    }

    @Synchronized
    fun release() {
        refs = (refs - 1).coerceAtLeast(0)
        if (refs == 0) {
            running = false
            visibilityJob?.cancel()
            visibilityJob = null
            if (scheduled) {
                scheduled = false
                Choreographer.getInstance().removeFrameCallback(callback)
            }
            lastNanos = -1L
        }
    }

    private fun ensureVisibilityObserver() {
        if (visibilityJob?.isActive == true) return
        visibilityJob = scope.launch {
            ScreenState.renderActive.collect { visible ->
                synchronized(this@WaveClock) {
                    if (!running) return@collect
                    if (visible) {
                        scheduleIfVisible()
                    } else {
                        if (scheduled) {
                            scheduled = false
                            Choreographer.getInstance().removeFrameCallback(callback)
                        }
                        lastNanos = -1L
                    }
                }
            }
        }
    }

    private fun scheduleIfVisible() {
        if (running && !scheduled && ScreenState.renderActive.value) {
            scheduled = true
            Choreographer.getInstance().postFrameCallbackDelayed(callback, WRITE_INTERVAL_MS)
        }
    }

    private fun tick(nanos: Long) {
        synchronized(this) {
            scheduled = false
            if (!running || !ScreenState.renderActive.value) {
                lastNanos = -1L
                return
            }
            if (lastNanos >= 0L) {
                val dtMs = ((nanos - lastNanos) / 1_000_000f).coerceIn(0f, MAX_DT_MS)
                phase.floatValue += dtMs * WAVE_RAD_PER_MS
            }
            lastNanos = nanos
            scheduled = true
            Choreographer.getInstance().postFrameCallbackDelayed(callback, WRITE_INTERVAL_MS)
        }
    }
}

/** Ikut fase bersama [WaveClock] selama [active]. Pemakai lain tidak membuat loop baru. */
@Composable
internal fun rememberWavePhase(active: Boolean): MutableFloatState {
    DisposableEffect(active) {
        if (active) WaveClock.acquire()
        onDispose { if (active) WaveClock.release() }
    }
    return WaveClock.phase
}

/**
 * Tiga warna untuk ombak: dari warna artwork yang berbeda (paling dominan dulu). Bila artwork hanya
 * memberi sedikit warna, sisanya dibuat dari warna pertama dengan variasi terang dan gelap.
 */
internal fun buildWavePalette(colors: List<Color>, fallback: Color?): List<Color> {
    val base = colors.take(3).ifEmpty { listOf(fallback ?: Color.White) }
    val out = base.toMutableList()
    val seed = out.first()
    var k = 0
    while (out.size < 3) {
        out += if (k % 2 == 0) lerp(seed, Color.White, 0.30f) else lerp(seed, Color.Black, 0.30f)
        k++
    }
    return out
}

private val TWO_PI = (2.0 * PI).toFloat()

/**
 * Tiga area ombak di tepi bawah kapsul. Tiap area naik-turun di tempatnya dengan ritme berbeda,
 * boleh saling menumpuk, dan tingginya sekadar cukup (tidak mendominasi kapsul).
 */
private val waveAreaPaths = Array(3) { Path() }

internal fun DrawScope.drawWaveArea(phase: Float, colors: List<Color>, level: Float) {
    val w = size.width
    val h = size.height
    val minH = h * 0.12f
    val maxH = h * 0.34f
    val steps = 36
    val stepX = w / steps
    val tempo = floatArrayOf(1.00f, 0.78f, 0.60f)
    val spatialA = floatArrayOf(1.4f, 1.9f, 1.1f)
    val spatialB = floatArrayOf(2.6f, 1.6f, 3.1f)
    val alpha = floatArrayOf(0.90f, 0.70f, 0.50f)
    for (lane in 0 until 3) {
        val t = phase * tempo[lane]
        val ampMod = (0.70f + 0.30f * sin(phase * 0.5f + lane * 2.1f)).coerceIn(0.4f, 1f)
        val path = waveAreaPaths[lane].apply { reset() }
        path.moveTo(0f, h)
        for (i in 0..steps) {
            val xn = (i * stepX) / w
            val v = 0.6f * sin(t + TWO_PI * spatialA[lane] * xn) +
                0.4f * sin(t * 1.7f + TWO_PI * spatialB[lane] * xn + lane)
            val shape = 0.5f + 0.5f * v
            val height = (minH + (maxH - minH) * shape * ampMod) * level
            path.lineTo(i * stepX, h - height)
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, colors[lane].copy(alpha = alpha[lane] * level))
    }
}

/**
 * Parameter tiap ekor. Setiap ekor punya kecepatan putar (tempo), jumlah lilitan, dan fase awal sendiri,
 * sehingga ketiganya tidak pernah berputar serempak. Nilai tempo dipilih tidak berkelipatan bulat satu
 * sama lain agar pola pilinannya terus berubah.
 */
private val COMET_TEMPO = floatArrayOf(1.00f, 0.61f, 1.37f)
private val COMET_WRAPS = floatArrayOf(1.4f, 2.1f, 2.9f)
private val COMET_TWIST = floatArrayOf(0f, TWO_PI / 3f, TWO_PI * 2f / 3f)

/** Argumen sinus untuk satu ekor pada posisi relatif [u] (0 = ekor, 1 = kepala). */
private fun cometArg(u: Float, phase: Float, lane: Int): Float =
    TWO_PI * COMET_WRAPS[lane] * u + phase * COMET_TEMPO[lane] + COMET_TWIST[lane]

/** Simpangan vertikal satu ekor. Amplitudo tumbuh dari ekor (kecil) ke kepala (penuh). */
private fun cometY(u: Float, phase: Float, lane: Int, amp: Float): Float {
    val env = sqrt(u.coerceIn(0f, 1f))
    return amp * env * sin(cometArg(u, phase, lane))
}

/**
 * Bar progres lagu di potret, gaya komet. Bagian yang sudah diputar menjadi ekor komet: cukup tebal di
 * pangkal dan makin tebal menuju kepala (posisi pemutaran). Tiga untai dari tiga warna artwork berpilin
 * dengan kecepatan masing-masing; setiap segmen lebih tebal dan lebih terang saat menghadap depan,
 * sehingga pilinannya terlihat berputar. Bagian yang belum diputar tetap lurus dan redup.
 */
internal fun DrawScope.drawWaveLines(phase: Float, colors: List<Color>, progress: Float, bandPx: Float) {
    val w = size.width
    val h = size.height
    val center = h * 0.5f
    val amp = minOf(bandPx * 1.35f, h * 0.42f)
    // Ekor dibuat lebih tebal dari versi sebelumnya agar terbaca sebagai komet.
    val lineW = bandPx * 1.25f
    val split = progress.coerceIn(0f, 1f) * w
    drawLine(
        color = Color.White.copy(alpha = 0.32f),
        start = Offset(split, center),
        end = Offset(w, center),
        strokeWidth = lineW * 0.6f,
        cap = StrokeCap.Round
    )
    if (split < 2f) return

    drawCometAuras(phase, colors, split, center, h)

    val steps = 36
    for (lane in 0 until 3) {
        val color = colors[lane]
        for (i in 0 until steps) {
            val u0 = i.toFloat() / steps
            val u1 = (i + 1).toFloat() / steps
            val x0 = u0 * split
            val x1 = u1 * split
            val y0 = center - cometY(u0, phase, lane, amp)
            val y1 = center - cometY(u1, phase, lane, amp)
            // Kedalaman putaran di tengah segmen: nilai dekat 1 = untai menghadap depan.
            val um = (u0 + u1) * 0.5f
            val depth = (cos(cometArg(um, phase, lane)) + 1f) * 0.5f
            // Ujung ekor tetap cukup tebal (tidak memudar sampai hilang), lalu makin tebal ke kepala.
            val taper = 0.35f + 0.65f * um * um
            val width = lineW * taper * (0.55f + 0.45f * depth)
            val alpha = (0.45f + 0.55f * depth) * (0.5f + 0.5f * um)
            drawLine(
                color = color.copy(alpha = alpha.coerceIn(0f, 1f)),
                start = Offset(x0, y0),
                end = Offset(x1, y1),
                strokeWidth = width.coerceAtLeast(0.8f),
                cap = StrokeCap.Round
            )
        }
    }

    // Kepala komet: inti cerah dengan cahaya lembut. Bulatan pemutar digambar di ProgressSection.
    drawCircle(
        color = Color.White.copy(alpha = 0.40f),
        radius = lineW * 1.6f,
        center = Offset(split, center)
    )
}

/** Tiga aura lembut di sepanjang ekor, masing-masing memakai satu warna dari palet artwork. */
// Brush aura hanya dibuat ulang saat warna atau ukuran berubah, bukan tiap frame.
private var auraColors: List<Color>? = null
private var auraRadius = -1f
private var auraBrushes: Array<Brush>? = null

private fun DrawScope.drawCometAuras(phase: Float, colors: List<Color>, split: Float, center: Float, h: Float) {
    val radius = h * 1.6f
    if (auraBrushes == null || auraRadius != radius || auraColors != colors) {
        auraColors = colors.toList()
        auraRadius = radius
        auraBrushes = Array(3) { i ->
            val c = colors[i]
            Brush.radialGradient(
                colors = listOf(c.copy(alpha = 0.45f), c.copy(alpha = 0f)),
                center = Offset.Zero,
                radius = radius
            )
        }
    }
    val brushes = auraBrushes!!
    val anchors = floatArrayOf(0.30f, 0.62f, 1.00f)
    for (i in 0 until 3) {
        val cx = split * anchors[i]
        val cy = center + sin(phase * (0.5f + 0.15f * i) + i * 2.1f) * h * 0.18f
        translate(cx, cy) {
            drawCircle(brush = brushes[i], radius = radius, center = Offset.Zero)
        }
    }
}

/**
 * Fase putaran sampul dan piringan, diperbarui setiap frame layar (vsync). [WaveClock] menulis 30 Hz
 * yang cocok untuk gelombang, tetapi untuk putaran yang terlihat terus-menerus itu menimbulkan langkah
 * yang patah-patah. Coroutine ini hanya hidup selama [active], jadi tidak ada kerja saat diam.
 */
@Composable
internal fun rememberSpinPhase(active: Boolean): MutableFloatState {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var last = -1L
        while (true) {
            // Tidak ada kerja saat layar mati, terkunci, atau overlay dilepas.
            ScreenState.awaitVisible()
            val now = android.os.SystemClock.elapsedRealtimeNanos()
            if (last >= 0L) {
                val dtMs = ((now - last) / 1_000_000f).coerceIn(0f, 50f)
                phase.floatValue += dtMs * WAVE_RAD_PER_MS
            }
            last = now
            // 30 Hz, sama dengan WaveClock: tidak lagi membangunkan CPU setiap vsync (60–120 Hz).
            delay(SPIN_WRITE_INTERVAL_MS)
        }
    }
    return phase
}
