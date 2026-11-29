package com.faris.island.island

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.CornerRadius
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.Controls
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import com.faris.island.core.IslandActivity
import kotlinx.coroutines.delay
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
        pulse.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
    }

    // Touch feedback: the capsule dips a little under the finger and springs back (layer only;
    // the hit-box never changes). The swipe nudge below moves only the content INSIDE the capsule.
    val press = remember { Animatable(1f) }
    var nudgeX by remember { mutableFloatStateOf(0f) }

    var vDrag by remember { mutableFloatStateOf(0f) }
    var hOffset by remember { mutableFloatStateOf(0f) }
    var hDrag by remember { mutableFloatStateOf(0f) }
    var dismissAlpha by remember { mutableFloatStateOf(1f) }

    Row(
        modifier = Modifier
            .height(heightDp)
            .width(widthDp.coerceIn(88.dp, 480.dp))
            .graphicsLayer {
                translationX = hOffset
                alpha = dismissAlpha
                // Scale from the top-centre so the notch never lifts off the screen's top edge.
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                scaleX = pulse.value * press.value
                scaleY = pulse.value * press.value
            }
            .clip(shape)
            .background(capsuleBg)
            .pointerInput(activity.id, hasDoubleTap, hasLongPress) {
                // Faster single-tap path: default detectTapGestures waits the full system
                // double-tap timeout (~300 ms) whenever onDoubleTap is non-null, which feels
                // laggy when opening the expand panel. When double-tap is enabled we still
                // support it, but with a shorter 200 ms window so expand reacts quickly.
                val doubleTapHandler: (androidx.compose.ui.geometry.Offset) -> Unit = { tick(); latestOnDoubleTap() }
                val longPressHandler: (androidx.compose.ui.geometry.Offset) -> Unit = { tick(); latestOnLongPress() }
                if (!hasDoubleTap) {
                    detectTapGestures(
                        onPress = {
                            scope.launch { press.snapTo(0.965f) }
                            try { tryAwaitRelease() } finally {
                                scope.launch { press.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 620f)) }
                            }
                        },
                        onTap = { tick(); latestOnTap() },
                        onLongPress = if (hasLongPress) longPressHandler else null
                    )
                } else {
                    // STAGE170 double-tap window: widened 160 -> 200 ms. At 160 ms many real
                    // double taps (typical finger gap ~180-220 ms) fell outside the window, fired
                    // TWO single taps instead, and the double-tap action felt broken. 200 ms still
                    // stays well under the stock ~300 ms timeout, so a single tap opens the expand
                    // fast while a genuine double tap now registers reliably.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        scope.launch { press.snapTo(0.965f) }
                        val longJob = if (hasLongPress) scope.launch {
                            delay(280)
                            if (down.pressed) { tick(); latestOnLongPress() }
                        } else null
                        val up = waitForUpOrCancellation()
                        longJob?.cancel()
                        scope.launch { press.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 620f)) }
                        if (up == null) return@awaitEachGesture
                        // First tap released — wait briefly for a second tap.
                        val second = withTimeoutOrNull(200L) {
                            val d2 = awaitFirstDown(requireUnconsumed = false)
                            waitForUpOrCancellation()
                            d2
                        }
                        if (second != null) {
                            doubleTapHandler(second.position)
                        } else {
                            tick(); latestOnTap()
                        }
                    }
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
                                0f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium)
                            ) { nudgeX = value }
                        }
                    },
                    onDragCancel = {
                        hDrag = 0f
                        scope.launch {
                            Animatable(nudgeX).animateTo(
                                0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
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
                    // STAGE169: a new track's cover pops in (scale spring, one shot) instead of
                    // hard-swapping inside the capsule. Layer-only, no recomposition cost.
                    var artFirstShow by remember { mutableStateOf(true) }
                    val artPop = remember(activity.artwork) { Animatable(1f) }
                    LaunchedEffect(activity.artwork) {
                        if (artFirstShow) { artFirstShow = false; return@LaunchedEffect }
                        artPop.snapTo(0.62f)
                        artPop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
                    }
                    Image(
                        painter = rememberSafeBitmapPainter(activity.artwork),
                        contentDescription = null,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { scaleX = artPop.value; scaleY = artPop.value }
                            .clip(CircleShape),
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
            is IslandActivity.Ai -> {
                androidx.compose.material3.Text(
                    text = "AI",
                    color = capsuleInk,
                    fontSize = 10.sp,
                    maxLines = 1
                )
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
                    val badgePop = remember { Animatable(1f) }
                    LaunchedEffect(activity.messageCount) {
                        badgePop.snapTo(0.6f)
                        badgePop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
                    }
                    Box(
                        Modifier
                            .size(16.dp)
                            .graphicsLayer { scaleX = badgePop.value; scaleY = badgePop.value }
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


// 10 Hz maksimum: tiap tulis `phase` memicu satu frame jendela overlay (RenderThread + main + GPU).
// Ukuran data (stage225): ~10% satu core untuk ~15 fps. Frame tanpa perubahan piksel dilewati.
// Interval kini lewat DeviceProfile.equalizerTickMs: 33 ms normal, 66 ms saat Mode hemat daya /
// Low-End (gelombang berbasis dt, jadi tetap mulus; bangun jendela overlay tinggal separuh).

// Warna bar sebelum accent sampul siap atau bila sampul tanpa warna. Cerah, tidak pernah putih/gelap.
private val EQUALIZER_FALLBACK_COLOR = Color(0xFF5B8DEF)

/** Brightness band for the equalizer bars on a black capsule: never near-black, never full neon. */
private const val EQ_MIN_VALUE = 0.50f
private const val EQ_MAX_VALUE = 0.78f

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

/**
 * Equalizer di GPU (AGSL). Tiga bar dihitung per piksel dari satu fase dan satu amplitudo.
 * CPU hanya menulis dua float per tick; bentuk, anti-alias, dan sudut bulat dikerjakan GPU.
 * Bentuk sama dengan jalur Canvas di bawah: lebar bar, jarak, tinggi (30%..100%), dan sudut bulat.
 */
private const val EQUALIZER_AGSL = """
uniform float2 uSize;
uniform float uPhase;
uniform float uAmp;
uniform float4 uColor;
half4 main(float2 p) {
    float H = uSize.y;
    float barW = uSize.x / (3.0 * 2.2);
    float r = barW * 0.5;
    float alpha = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float wave = (sin(uPhase + fi * 1.1) + 1.0) * 0.5;
        float h = H * (0.30 + uAmp * wave * 0.70);
        float2 c = float2(fi * barW * 2.1 + r, H * 0.5);
        float2 hb = float2(0.0, max(h * 0.5 - r, 0.0));
        float2 q = abs(p - c) - hb;
        float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        alpha = max(alpha, clamp(0.5 - d, 0.0, 1.0));
    }
    float a = alpha * uColor.a;
    return half4(uColor.rgb * a, a);
}
"""

/**
 * Pool terbatas untuk RuntimeShader equalizer.
 *
 * Penyebab kebocoran native: dulu setiap instance MiniWaveform membuat RuntimeShader baru (kompilasi AGSL
 * ke objek native + program GPU) di remember{}. Setiap kali kapsul berpindah mode (compact <-> expanded,
 * rotasi, morph) instance lama dibuang tanpa melepas shadernya, dan memori native hanya kembali bila GC
 * kebetulan berjalan. Kini instance mengambil shader dari pool yang jumlahnya tetap ([MAX_SHADERS]) dan
 * mengembalikannya saat composable dibuang. Uniform selalu di-set tepat sebelum drawRect di main thread,
 * dan dua instance yang tampil bersamaan tidak pernah memakai shader yang sama.
 * Bila pool penuh atau API < 33, instance jatuh ke jalur Canvas (bar biasa), tanpa objek native baru.
 */
@android.annotation.SuppressLint("NewApi")
private object EqualizerShaderPool {
    private const val MAX_SHADERS = 4
    private val free = ArrayDeque<android.graphics.RuntimeShader>()
    private var created = 0

    @Synchronized
    fun acquire(): android.graphics.RuntimeShader? {
        if (android.os.Build.VERSION.SDK_INT < 33) return null
        free.removeLastOrNull()?.let { return it }
        if (created >= MAX_SHADERS) return null
        val shader = runCatching { android.graphics.RuntimeShader(EQUALIZER_AGSL) }.getOrNull() ?: return null
        created++
        return shader
    }

    @Synchronized
    fun release(shader: android.graphics.RuntimeShader) {
        if (!free.any { it === shader }) free.addLast(shader)
    }
}

@Composable
internal fun MiniWaveform(
    playing: Boolean,
    color: Color?,
    trackKey: String,
    width: Dp = 18.dp,
    height: Dp = 12.dp,
    /** Kapsul portrait: berhenti total saat panel expanded terbuka (kapsulnya hanya memudar di bawah panel). */
    pauseWhenExpanded: Boolean = false,
) {
    // Phase advances only while `animate` (attached, started, playing). The loop parks on
    // awaitVisible() when the screen is off, so nothing runs when the bars cannot be seen.
    var phase by remember { mutableFloatStateOf(0f) }
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var attached by remember(view) { mutableStateOf(view.isAttachedToWindow) }
    var lifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(view) {
        val attachListener = object : android.view.View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: android.view.View) { attached = true }
            override fun onViewDetachedFromWindow(v: android.view.View) { attached = false }
        }
        view.addOnAttachStateChangeListener(attachListener)
        attached = view.isAttachedToWindow
        onDispose { view.removeOnAttachStateChangeListener(attachListener) }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> lifecycleStarted = true
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_DESTROY -> lifecycleStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Kunci warna per lagu. Sebelum accent lagu ini siap, bar memakai warna cerah bawaan (bukan putih).
    // Begitu accent asli ada, warna dikunci dan perubahan berikutnya diabaikan, sehingga bar tidak
    // berkedip walau accent sempat null atau terhitung ulang.
    var colorLocked by remember(trackKey) { mutableStateOf(false) }
    var shownColor by remember(trackKey) { mutableStateOf(color ?: EQUALIZER_FALLBACK_COLOR) }
    if (!colorLocked) {
        shownColor = color ?: EQUALIZER_FALLBACK_COLOR
        if (color != null) colorLocked = true
    }
    // Battery saver: bars stop moving (no EqualizerClock tick at all). Akira does the same by
    // switching liveEqualizer off under power save. Bars keep their last shape, so nothing is redrawn.
    val systemSaver by com.faris.island.core.ScreenState.powerSave.collectAsState()
    // distinctUntilChanged: hanya perubahan expanded/tidak yang membangun ulang composable ini, bukan setiap push state.
    val expandedFlow = remember {
        com.faris.island.core.IslandBus.state.map { it.islandState == com.faris.island.core.IslandState.EXPANDED }.distinctUntilChanged()
    }
    val panelOpen by expandedFlow.collectAsState(initial = false)
    val animate = attached && lifecycleStarted && playing && !systemSaver && !(pauseWhenExpanded && panelOpen)
    // Amplitude eases in/out so play <-> pause is a smooth swell, never a jump.
    val amp = animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "mini-amp"
    )
    // Tone for the bars only: keep the accent's hue and saturation, but cap brightness so it reads as a
    // deeper tone (e.g. dark red) and never fades into the solid black capsule.
    val eqTone = remember(shownColor) { equalizerTone(shownColor) }
    val densityPx = androidx.compose.ui.platform.LocalDensity.current.density
    LaunchedEffect(animate) {
        if (animate) {
            // SATU loop master (EqualizerClock) untuk semua instance equalizer yang tampil.
            // Dulu tiap instance punya while(true) + delay sendiri — dua loop hidup bersamaan saat
            // morph compact ↔ expanded. Kini instance hanya menghitung phase dari timestamp tick;
            // interval, gating visibilitas (awaitVisible di loop master), dan interval Low-End
            // tetap persis sama.
            EqualizerClock.acquire()
            try {
                var last = android.os.SystemClock.uptimeMillis()
                var phaseLocal = phase
                var lastKey = Int.MIN_VALUE
                val heightPx = height.value * densityPx // sama dengan tinggi Canvas di bawah
                EqualizerClock.ticks.collect { now ->
                    val dt = (now - last).coerceIn(0L, 150L)
                    last = now
                    phaseLocal += dt * 0.0046f
                    // Tulis `phase` (dan karena itu memicu satu frame jendela overlay) HANYA bila tinggi
                    // salah satu dari 3 bar berubah paling sedikit 1 piksel. Dekat puncak gelombang
                    // geraknya lambat, jadi banyak tick tidak mengubah piksel apa pun dan frame dilewati.
                    val a = amp.value
                    var key = 0
                    for (i in 0 until 3) {
                        val wave = (sin(phaseLocal + i * 1.1f) + 1f) / 2f
                        val h = (heightPx * (0.30f + a * wave * 0.70f)).toInt().coerceIn(0, 1023)
                        key = (key shl 10) or h
                    }
                    if (key != lastKey) {
                        lastKey = key
                        phase = phaseLocal
                    }
                }
            } finally {
                EqualizerClock.release()
            }
        }
    }
    // Layer sendiri: gambar ulang bar (tiap tick) hanya merekam ulang layer 18x12 dp ini,
    // bukan seluruh pohon capsule (ikon, artwork, teks) di atasnya.
    // Shader diambil dari pool dan dikembalikan saat composable ini dibuang (tidak ada kompilasi per instance).
    val eqShader = remember { EqualizerShaderPool.acquire() }
    DisposableEffect(eqShader) {
        onDispose { eqShader?.let(EqualizerShaderPool::release) }
    }
    val eqPaint = remember { android.graphics.Paint() }
    Canvas(modifier = Modifier.size(width = width, height = height).graphicsLayer { }) {
        val gpuShader = eqShader
        if (gpuShader != null && !com.faris.island.core.DeviceProfile.staticGlass) {
            // GPU path: the phase and amplitude are read here, in draw, so only this layer is redrawn.
            val level = amp.value
            val tone = eqTone.copy(alpha = eqTone.alpha * (0.55f + 0.45f * level))
            gpuShader.setFloatUniform("uSize", size.width, size.height)
            gpuShader.setFloatUniform("uPhase", phase)
            gpuShader.setFloatUniform("uAmp", level)
            gpuShader.setFloatUniform("uColor", tone.red, tone.green, tone.blue, tone.alpha)
            drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, eqPaint.apply { shader = gpuShader })
            return@Canvas
        }
        val a = amp.value
        val n = 3
        val barW = size.width / (n * 2.2f)
        val tint = eqTone.copy(alpha = eqTone.alpha * (0.55f + 0.45f * a))
        for (i in 0 until n) {
            val wave = (sin(phase + i * 1.1f) + 1f) / 2f
            val h = size.height * (0.30f + a * wave * 0.70f)
            drawRoundRect(
                color = tint,
                topLeft = androidx.compose.ui.geometry.Offset(
                    i * (barW * 2.1f),
                    (size.height - h) / 2f
                ),
                size = androidx.compose.ui.geometry.Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f)
            )
        }
    }
}
