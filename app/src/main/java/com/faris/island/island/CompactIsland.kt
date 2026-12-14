package com.faris.island.island

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.Controls
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.faris.island.core.IslandActivity
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

/**
 * Compact Island — AMOLED pure black.
 * Gestures:
 * - Tap / double / long as configured
 * - Vertical swipe up → expand (if enabled)
 * - Horizontal swipe → next/prev track (if swipeTracks) OR dismiss when large enough
 */
@Composable
fun CompactIsland(
    activity: IslandActivity,
    waterDrop: Boolean = true,
    iPhoneNotch: Boolean = false,
    widthDp: Dp = 112.dp,
    heightDp: Dp = 34.dp,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit = {},
    onLongPress: () -> Unit = {},
    onSwipeUp: () -> Unit = {},
    swipeTracks: Boolean = true,
    swipeExpand: Boolean = true,
    onHorizontalDismiss: () -> Unit = {},
    allowHorizontalGesture: Boolean = true,
    allowSwipeDismiss: Boolean = true,
    themeMode: String = "ADAPTIVE",
    hapticsEnabled: Boolean = false,
    /** When double tap / long press are set to "none", the tap fires instantly (no double-tap wait). */
    hasDoubleTap: Boolean = true,
    hasLongPress: Boolean = true
) {
    val shape = remember(waterDrop, iPhoneNotch) { if (iPhoneNotch) iPhoneNotchShape() else waterDropShape(topFlat = waterDrop) }
    // Foreground theme never changes the compact capsule's AMOLED-black surface.
    // Compact capsule keeps its original built-in white indicator in every text theme.
    val capsuleInk = Color.White
    val capsuleBg = Color.Black
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val latestOnHorizontalDismiss by rememberUpdatedState(onHorizontalDismiss)
    val haptic = LocalHapticFeedback.current
    val tick: () -> Unit = { if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    // Content pulse: the capsule briefly "breathes" when a new track / chat arrives. It only
    // scales the capsule's own layer (anchor stays fixed, hit-box does not change).
    val pulse = remember { Animatable(1f) }
    var firstPulse by remember { mutableStateOf(true) }
    LaunchedEffect(activity.id) {
        if (firstPulse) { firstPulse = false; return@LaunchedEffect }
        pulse.snapTo(0.93f)
        pulse.animateTo(1f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow))
    }

    // Touch feedback: the capsule dips a little under the finger and springs back (layer only;
    // the hit-box never changes). The swipe nudge below moves only the content INSIDE the capsule.
    val press = remember { Animatable(1f) }
    var nudgeX by remember { mutableFloatStateOf(0f) }

    var vDrag by remember { mutableFloatStateOf(0f) }
    var hOffset by remember { mutableFloatStateOf(0f) }
    var hDrag by remember { mutableFloatStateOf(0f) }
    var dismissAlpha by remember { mutableFloatStateOf(1f) }

    // Ombak ala NowBar: hanya saat musik diputar. Fase diperbarui per frame di rememberWavePhase dan
    // dibaca di fase draw, jadi tiap frame hanya menggambar ulang tanpa recomposition.
    val nowMedia = activity as? IslandActivity.Media
    val renderActive by com.faris.island.core.ScreenState.renderActive.collectAsState()
    // Saat ada panggilan, kapsul polos hitam: gelombang musik tidak ikut digambar.
    val nowPlaying = nowMedia?.isPlaying == true && WaveTuning.enabled && renderActive && activity !is IslandActivity.Call
    val wavePhase = rememberWavePhase(active = nowPlaying)
    val waveLevel by animateFloatAsState(
        targetValue = if (nowPlaying) 1f else 0f,
        animationSpec = speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessLow),
        label = "now-wave-level"
    )
    val wavePalette = remember(nowMedia?.accentColors, nowMedia?.accentColor) {
        buildWavePalette(nowMedia?.accentColors.orEmpty(), nowMedia?.accentColor)
    }

    Row(
        modifier = Modifier
            .height(heightDp)
            .width(widthDp.coerceIn(88.dp, 480.dp))
            .graphicsLayer {
                translationX = hOffset
                alpha = dismissAlpha
                // Scale from the top-centre so the notch never lifts off the screen's top edge.
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                val capsuleScale = minOf(pulse.value, press.value)
                scaleX = capsuleScale
                scaleY = capsuleScale
            }
            .clip(shape)
            .background(capsuleBg)
            .drawWithContent {
                // Digambar di bawah isi kapsul dan ikut terpotong bentuk kapsul (clip di atas).
                if (waveLevel > 0.01f) drawWaveArea(wavePhase.floatValue, wavePalette, waveLevel)
                drawContent()
            }
            .pointerInput(activity.id, hasDoubleTap, hasLongPress) {
                // Satu jalur untuk semua kapsul potret: aturan 1 dp (tekan-lama) dan 3 dp (tap) berlaku sama,
                // dengan atau tanpa tap dua kali.
                awaitEachGesture {
                    awaitCapsuleGesture(
                        onPressChange = { down ->
                            if (down) tick()
                            scope.launch {
                                if (down) press.snapTo(0.965f)
                                else press.animateTo(1f, speedSpring(dampingRatio = 1f, stiffness = 620f))
                            }
                        },
                        onTap = { latestOnTap() },
                        onDoubleTap = if (hasDoubleTap) ({ latestOnDoubleTap() }) else null,
                        onLongPress = if (hasLongPress) ({ latestOnLongPress() }) else null
                    )
                }
            }
            .pointerInput(activity.id, swipeExpand, allowSwipeDismiss) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        when {
                            vDrag < -28f && swipeExpand -> latestOnSwipeUp()
                            allowSwipeDismiss && vDrag > 36f -> latestOnHorizontalDismiss() // optional swipe-down dismiss
                        }
                        vDrag = 0f
                    },
                    onDragCancel = { vDrag = 0f },
                    onVerticalDrag = { _, amount -> vDrag += amount }
                )
            }
            .then(if (allowHorizontalGesture) Modifier.pointerInput(swipeTracks, allowSwipeDismiss, activity.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        // Track navigation is a gesture only: never translate the capsule itself.
                        // The icons inside follow the finger a few dp (rubber band) and spring back.
                        hDrag += amount
                        val maxPx = with(density) { 6.dp.toPx() }
                        nudgeX = (hDrag * 0.28f).coerceIn(-maxPx, maxPx)
                    },
                    onDragEnd = {
                        val threshold = with(density) { 42.dp.toPx() }
                        if (swipeTracks && abs(hDrag) >= threshold) {
                            if (hDrag < 0f) Controls.next() else Controls.prev()
                        } else if (allowSwipeDismiss && abs(hDrag) >= with(density) { 64.dp.toPx() }) {
                            latestOnHorizontalDismiss()
                        }
                        hDrag = 0f
                        scope.launch {
                            Animatable(nudgeX).animateTo(
                                0f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
                            ) { nudgeX = value }
                        }
                    },
                    onDragCancel = {
                        hDrag = 0f
                        scope.launch {
                            Animatable(nudgeX).animateTo(
                                0f, speedSpring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
                            ) { nudgeX = value }
                        }
                    }
                )
            } else Modifier)
            // The classic notch's top ears eat into the left/right edges: keep icons clear of them.
            .padding(horizontal = 8.dp + (if (iPhoneNotch) iPhoneNotchEar(widthDp.coerceIn(88.dp, 480.dp).value, heightDp.value).dp else 0.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        modifier = Modifier.fillMaxSize().graphicsLayer { translationX = nudgeX },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        when (activity) {
            is IslandActivity.Media -> {
                if (activity.artwork != null) {
                    // Artwork mengikuti satu pulse kapsul saat track berubah; tidak ada pop
                    // kedua yang membuat cover dan shell bergerak dengan waktu berbeda.
                    Image(
                        painter = rememberSafeBitmapPainter(activity.artwork),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = capsuleInk,
                        modifier = Modifier.size(16.dp)
                    )
                }
                // One indicator for both states: the bars dance while playing and ease down into
                // three resting pills when paused (no cross-fade to a different shape).
                Box(
                    Modifier.size(width = 18.dp, height = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MiniWaveform(
                    pauseWhenExpanded = true,
                        playing = activity.isPlaying,
                        color = activity.accentColor,
                        trackKey = activity.title + "\u0000" + activity.artist
                    )
                }
            }
            is IslandActivity.Call -> {
                if (activity.avatar != null) {
                    Image(
                        painter = rememberSafeBitmapPainter(activity.avatar),
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Call,
                        contentDescription = null,
                        tint = Color(0xFF34C759),
                        modifier = Modifier.size(16.dp)
                    )
                }
                // Panggilan tersambung: hanya avatar di tempat biasa. Tanpa nama, timer, atau titik status.
                if (!activity.isConnected) {
                    androidx.compose.material3.Text(
                        text = activity.callerName,
                        color = capsuleInk,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).padding(horizontal = 6.dp)
                    )
                    StatusDot(color = Color(0xFF34C759))
                }
            }
            is IslandActivity.Ai -> {
                // Hanya titik status; label "AI" di kapsul dihapus.
                StatusDot(color = capsuleInk, solidAlpha = 0.8f)
            }
            is IslandActivity.WhatsApp -> {
                if (activity.avatar != null) {
                    Image(
                        painter = rememberSafeBitmapPainter(activity.avatar),
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Chat,
                        contentDescription = null,
                        tint = Color(0xFF25D366),
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (activity.messageCount > 1) {
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF25D366)),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Text(
                            text = activity.messageCount.coerceAtMost(99).toString(),
                            color = capsuleInk,
                            fontSize = 9.sp
                        )
                    }
                } else {
                    StatusDot(color = Color(0xFF25D366), solidAlpha = 0.8f)
                }
            }
        }
      }
    }
}


// Tiap tick menulis `phase` dan memicu satu frame jendela overlay (RenderThread + main + GPU).
// Interval lewat DeviceProfile.equalizerTickMs (66 ms, sekitar 15 Hz, untuk semua tier). Tick berhenti
// saat tidak memutar atau tidak terlihat.

// Warna bar sebelum accent sampul siap atau bila sampul tanpa warna. Cerah, tidak pernah putih/gelap.
private val EQUALIZER_FALLBACK_COLOR = Color(0xFF5B8DEF)

/** Brightness band for the equalizer bars on a black capsule: never near-black, never full neon. */
private const val EQ_MIN_VALUE = 0.50f
private const val EQ_MAX_VALUE = 0.78f

/** Laju fase equalizer: radian per milidetik (~4,5 rad/dtk pada bar dasar). */
private const val EQ_RAD_PER_MS = 0.0045f

private fun equalizerTone(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[2] = hsv[2].coerceIn(EQ_MIN_VALUE, EQ_MAX_VALUE)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Titik status kecil, tanpa halo. Ukuran dan area sentuh tetap seperti sebelumnya. */
@Composable
private fun StatusDot(
    color: Color,
    sizeDp: Dp = 6.dp,
    solidAlpha: Float = 1f
) {
    Box(
        Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(color.copy(alpha = solidAlpha))
    )
}

@Composable
internal fun MiniWaveform(
    playing: Boolean,
    color: Color?,
    trackKey: String,
    width: Dp = 18.dp,
    height: Dp = 12.dp,
    /** Kapsul portrait: gunakan bentuk statis saat panel expanded terbuka. */
    pauseWhenExpanded: Boolean = false,
) {
    // Waveform dekoratif tidak memiliki clock/loop. Lima tinggi deterministik per track
    // membentuk siluet modern; satu spring pendek hanya berjalan saat status playback berubah.
    val expandedFlow = remember {
        com.faris.island.core.IslandBus.state.map {
            it.islandState == com.faris.island.core.IslandState.EXPANDED
        }.distinctUntilChanged()
    }
    val panelOpen by expandedFlow.collectAsState(initial = false)
    val renderActive by com.faris.island.core.ScreenState.renderActive.collectAsState()
    val visiblePlaying = playing && renderActive && !(pauseWhenExpanded && panelOpen)
    val amp by animateFloatAsState(
        targetValue = if (visiblePlaying) 1f else 0.34f,
        animationSpec = speedSpring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
        label = "waveform-state"
    )
    // Warna ikut accent terbaru setiap kali berubah (termasuk animasi accent). Bila accent lagu baru
    // belum siap, warna terakhir dari lagu yang sama tetap dipakai; penyimpanan ini direset per trackKey.
    val lastColor = remember(trackKey) { arrayOfNulls<Color>(1) }
    if (color != null) lastColor[0] = color
    val shownColor = color ?: lastColor[0] ?: EQUALIZER_FALLBACK_COLOR
    val eqTone = remember(shownColor) { equalizerTone(shownColor) }
    val heights = remember(trackKey) {
        val seed = trackKey.hashCode()
        List(3) { i ->
            val bits = (seed ushr (i * 5 % 24)) and 31
            0.30f + (bits / 31f) * 0.70f
        }
    }
    // Fase bergerak lewat satu clock bersama (EqualizerClock), hanya saat memutar dan terlihat.
    // Fase dibaca di fase draw, jadi tiap tick hanya menggambar ulang, tanpa recomposition.
    val phase = remember(trackKey) { mutableFloatStateOf(0f) }
    LaunchedEffect(visiblePlaying, trackKey) {
        if (!visiblePlaying) return@LaunchedEffect
        EqualizerClock.acquire()
        var last = -1L
        try {
            EqualizerClock.ticks.collect { now ->
                if (last >= 0L) phase.floatValue += (now - last) * EQ_RAD_PER_MS
                last = now
            }
        } finally {
            EqualizerClock.release()
        }
    }
    Canvas(modifier = Modifier.size(width = width, height = height)) {
        val t = phase.floatValue
        val n = heights.size
        val barW = size.width / (n * 1.9f)
        val gap = (size.width - n * barW) / (n - 1)
        for (i in 0 until n) {
            // Gelombang berjalan: fase bar berurutan, jadi denyutnya terasa mengalir dari kiri ke kanan.
            // Tinggi dasar dari track tetap sebagai bentuk; amplitudo dibuat lebih halus.
            val wobble = 0.5f + 0.5f * sin(t * 1.4f - i * 0.9f)
            val level = 0.4f * heights[i] + 0.6f * wobble
            val h = size.height * (0.25f + level * 0.75f * amp)
            drawRoundRect(
                color = eqTone.copy(alpha = eqTone.alpha * (0.68f + 0.32f * amp)),
                topLeft = Offset(i * (barW + gap), (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f)
            )
        }
    }
}

/** Jendela double tap: satu-satunya jeda yang boleh menunda tap tunggal membuka expand. */
/** Batas maksimal tunda tap tunggal saat double tap aktif. Tidak boleh lebih dari 200 ms. */
internal const val CAPSULE_DOUBLE_TAP_WINDOW_MS = 200L

/** Lama tahan yang dihitung sebagai tekan-lama. */
internal const val CAPSULE_LONG_PRESS_MS = 280L

/**
 * Pola sentuhan kapsul saat double tap aktif. Tap tunggal langsung dijalankan begitu jari lepas,
 * dan hanya menunggu [CAPSULE_DOUBLE_TAP_WINDOW_MS] untuk tap kedua. Tekan-lama diukur dari waktu
 * tahan sebenarnya, dan setelah tekan-lama tidak ada tap yang ikut dijalankan.
 */
internal suspend fun AwaitPointerEventScope.awaitCapsuleGesture(
    onPressChange: (Boolean) -> Unit,
    onTap: () -> Unit,
    onDoubleTap: (() -> Unit)?,
    onLongPress: (() -> Unit)?,
    /** Geser horizontal: true = lagu berikutnya, false = sebelumnya. Null = kapsul tidak menerima geser. */
    onSwipeTrack: ((Boolean) -> Unit)? = null,
) {
    val down = awaitFirstDown(requireUnconsumed = false)
    onPressChange(true)
    val startedAt = android.os.SystemClock.uptimeMillis()
    val startX = down.position.x
    val startY = down.position.y
    val swipeThresholdPx = 24.dp.toPx()
    // Tekan-lama hanya bila jari bergerak paling banyak 1 dp selama CAPSULE_LONG_PRESS_MS.
    val holdTolPx = 1.dp.toPx()
    // Geser dan batal-tap dimulai di atas 3 dp. Goyangan di bawah itu masih dianggap tap.
    val swipeStartPx = 3.dp.toPx()
    // Geser horizontal hanya dikenali bila kapsul menerimanya (game landscape). Aturan "sudah bergerak
    // bukan tap dan bukan tekan-lama" berlaku untuk semua kapsul, potret maupun landscape.
    val canSwipe = onSwipeTrack != null

    // Fase 1: tekan-lama atau awal geser.
    // - Tekan-lama hanya bila jari diam di bawah touch slop selama CAPSULE_LONG_PRESS_MS.
    // - Gerak melewati slop yang bukan geser horizontal (serong atau vertikal) membuat sentuhan "bergeser":
    //   tidak menjadi tap, tidak menjadi tekan-lama, dan tidak menjalankan aksi apa pun.
    var swiping = false
    var drifted = false
    var dragX = 0f
    var released = false
    var maxMove = 0f
    while (!released && !swiping) {
        val ev = if (onLongPress == null || drifted || maxMove > holdTolPx) {
            awaitPointerEvent()
        } else {
            val waitMs = CAPSULE_LONG_PRESS_MS - (android.os.SystemClock.uptimeMillis() - startedAt)
            if (waitMs > 0) withTimeoutOrNull(waitMs) { awaitPointerEvent() } else null
        }
        if (ev == null) {
            // Tekan-lama: waktu habis tanpa geser dan tanpa lepas.
            onLongPress?.invoke()
            waitForUpOrCancellation()
            onPressChange(false)
            return
        }
        val c = ev.changes.firstOrNull { it.id == down.id } ?: continue
        if (!c.pressed) {
            released = true
            continue
        }
        val dx = c.position.x - startX
        val dy = c.position.y - startY
        maxMove = maxOf(maxMove, abs(dx), abs(dy))
        if (canSwipe && abs(dx) > swipeStartPx && abs(dx) > abs(dy)) {
            swiping = true
            dragX = dx
            c.consume()
        } else if (abs(dx) > swipeStartPx || abs(dy) > swipeStartPx) {
            drifted = true
        }
    }

    // Fase 2: geser berjalan sampai jari lepas. Tidak ada tap atau tekan-lama setelah ini.
    if (swiping) {
        while (true) {
            val ev = awaitPointerEvent()
            val c = ev.changes.firstOrNull { it.id == down.id } ?: continue
            if (!c.pressed) break
            c.consume()
            dragX = c.position.x - startX
        }
        onPressChange(false)
        if (abs(dragX) >= swipeThresholdPx) onSwipeTrack?.invoke(dragX < 0f)
        return
    }

    // Fase 3: jari lepas. Sentuhan yang sudah bergerak (geser kurang jauh atau serong) bukan tap.
    onPressChange(false)
    if (drifted) return
    // Jari sempat bergerak lebih dari 1 dp lalu ditahan sampai tekan-lama: bukan tap.
    if (maxMove > holdTolPx && android.os.SystemClock.uptimeMillis() - startedAt >= CAPSULE_LONG_PRESS_MS) return
    if (onDoubleTap == null) {
        onTap()
        return
    }
    val second = withTimeoutOrNull(CAPSULE_DOUBLE_TAP_WINDOW_MS) { awaitFirstDown(requireUnconsumed = false) }
    if (second != null) {
        waitForUpOrCancellation()
        onDoubleTap()
    } else {
        onTap()
    }
}

