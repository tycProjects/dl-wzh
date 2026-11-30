package com.emoncamera.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import java.util.Locale

private val Yellow = Color(0xFFFFD60A)
private val Red = Color(0xFFFF3B30)

// ======================================================================= izin
@Composable
fun CameraApp() {
    val context = LocalContext.current
    fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(has(Manifest.permission.CAMERA)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted = has(Manifest.permission.CAMERA) }
    val request = { launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }

    LaunchedEffect(Unit) { if (!granted) request() }

    if (granted) CameraScreen() else Box(
        Modifier.fillMaxSize().background(BrandBg),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EmonLogo(96.dp)
            Box(Modifier.size(18.dp))
            Text("EmonCamera", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.size(22.dp))
            Box(
                Modifier.liquidGlass(RoundedCornerShape(28.dp)).clickable { request() }
                    .padding(horizontal = 28.dp, vertical = 18.dp)
            ) { Text("Izinkan akses kamera", color = Color.White, fontWeight = FontWeight.SemiBold) }
        }
    }
}

// ======================================================================= layar utama
@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val density = LocalDensity.current
    val screenWpx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val scope = rememberCoroutineScope()
    val engine = remember { CameraEngine(context) }

    LaunchedEffect(Unit) { engine.bind(owner) }

    var focusPos by remember { mutableStateOf<Offset?>(null) }
    var focusTick by remember { mutableIntStateOf(0) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var showGallery by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var cameraKeyOnOpen by remember { mutableStateOf("") }

    LaunchedEffect(focusPos, focusTick) { if (focusPos != null) { delay(3000); focusPos = null } }
    LaunchedEffect(engine.message) { if (engine.message != null) { delay(2500); engine.message = null } }

    // tombol volume sebagai rana (hanya saat layar kamera aktif)
    val cameraActive = !showGallery && !showSettings
    DisposableEffect(cameraActive) {
        val h: () -> Boolean = {
            if (engine.settings.volumeShutter) { engine.onShutter(); true } else false
        }
        ShutterKeys.handler = if (cameraActive) h else null
        onDispose { ShutterKeys.handler = null }
    }

    // pra-rekam Live hanya berjalan saat layar kamera terlihat (hemat baterai)
    LaunchedEffect(cameraActive) { engine.setCameraVisible(cameraActive) }

    // getar pendek saat Live selesai direkam
    LaunchedEffect(engine.liveDoneTick) {
        if (engine.liveDoneTick > 0 && engine.settings.liveHaptic) {
            view.performHapticFeedback(
                if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.VIRTUAL_KEY
            )
        }
    }

    // kedip hitam saat jepret
    val blink = remember { Animatable(0f) }
    LaunchedEffect(engine.shutterTick) {
        if (engine.shutterTick > 0) { blink.snapTo(0.75f); blink.animateTo(0f, tween(260)) }
    }

    // animasi zoom di domain logaritmik: terasa rata dari 0.6 -> 1 -> 2 -> 5
    val zoomAnim = remember { Animatable(0f) }
    fun smoothZoom(target: Float) {
        scope.launch {
            val to = target.coerceIn(engine.minZoom, engine.maxZoom)
            zoomAnim.snapTo(ln(engine.zoomTarget.coerceAtLeast(0.1f)))
            zoomAnim.animateTo(ln(to), tween(450, easing = FastOutSlowInEasing)) {
                engine.setZoom(exp(value))
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { engine.previewView }, modifier = Modifier.fillMaxSize())

        // frame beku (agak blur) menutupi jeda saat pindah lensa 0.6x <-> 1x, lalu memudar
        val frozen = engine.transitionFrame
        var lastFrozen by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
        if (frozen != null) lastFrozen = frozen
        val frozenAlpha by animateFloatAsState(
            if (frozen != null) 1f else 0f,
            tween(if (frozen != null) 0 else 300), label = "tf"
        )
        if (frozenAlpha > 0.01f) lastFrozen?.let {
            Image(
                it.asImageBitmap(), null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = frozenAlpha }.blur(14.dp)
            )
        }

        // gestur: tap = fokus, dobel tap = balik kamera, cubit = zoom
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { o ->
                            focusPos = o
                            exposure = 0f
                            engine.setExposure(0f)
                            engine.focus(o.x, o.y)
                        },
                        onDoubleTap = { engine.flip() }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, z, _ -> engine.pinchZoom(z) }
                }
        )

        if (engine.settings.showGrid) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Color.White.copy(0.35f)
                for (i in 1..2) {
                    drawLine(c, Offset(size.width * i / 3f, 0f), Offset(size.width * i / 3f, size.height), 1.2f)
                    drawLine(c, Offset(0f, size.height * i / 3f), Offset(size.width, size.height * i / 3f), 1.2f)
                }
            }
        }

        if (engine.settings.showLevel) LevelIndicator()

        // scrim tipis agar kaca & teks terbaca
        Box(
            Modifier.fillMaxWidth().height(140.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(0.45f), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth().height(330.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.6f))))
        )

        // cincin fokus + slider exposure
        focusPos?.let { p ->
            val s by animateFloatAsState(1f, spring(Spring.DampingRatioMediumBouncy), label = "f")
            Box(
                Modifier
                    .offset { IntOffset((p.x - 36.dp.toPx()).toInt(), (p.y - 36.dp.toPx()).toInt()) }
                    .size(72.dp)
                    .scale(1.4f - 0.4f * s)
                    .liquidGlass(CircleShape, 0.6f)
            )
            val onRight = p.x < screenWpx * 0.7f
            Box(
                Modifier
                    .offset {
                        val dx = if (onRight) 50.dp.toPx() else -80.dp.toPx()
                        IntOffset((p.x + dx).toInt(), (p.y - 55.dp.toPx()).toInt())
                    }
                    .size(width = 30.dp, height = 110.dp)
                    .liquidGlass(RoundedCornerShape(50), 0.7f)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dy ->
                            change.consume()
                            exposure = (exposure - dy / 45.dp.toPx()).coerceIn(-1f, 1f)
                            engine.setExposure(exposure)
                            focusTick++
                        }
                    }
            ) {
                Box(
                    Modifier.align(Alignment.Center)
                        .offset(y = (-exposure * 38f).dp)
                        .size(18.dp).clip(CircleShape).background(Yellow)
                )
            }
        }

        // ---------------- top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val flashActive = if (engine.torchMode) engine.torchOn else engine.flashMode != ImageCapture.FLASH_MODE_OFF
            GlassButton(onClick = { engine.cycleFlash() }, active = flashActive) {
                Icon(
                    when {
                        engine.torchMode -> if (engine.torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff
                        engine.flashMode == ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                        engine.flashMode == ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                        else -> Icons.Rounded.FlashOff
                    },
                    null, tint = if (flashActive) Yellow else Color.White
                )
            }

            if (engine.isRecording) RecordTimer() else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassButton(onClick = { engine.cycleTimer() }, active = engine.timerSeconds > 0) {
                    if (engine.timerSeconds == 0) Icon(Icons.Rounded.Timer, null, tint = Color.White)
                    else Text("${engine.timerSeconds}s", color = Yellow, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                GlassButton(onClick = { cameraKeyOnOpen = engine.settings.cameraKey; showSettings = true }) {
                    Icon(Icons.Rounded.Settings, null, tint = Color.White)
                }
            }

            GlassButton(
                onClick = { engine.toggleLive() },
                active = engine.liveActive
            ) {
                val liveBusy = engine.isBusy && engine.liveActive
                LiveIcon(
                    when {
                        liveBusy -> Red
                        engine.liveActive -> Yellow
                        else -> Color.White
                    }
                )
            }
        }

        ModeOverlay(engine)

        // hitung mundur timer
        engine.countdown?.let { c ->
            val sc = remember(c) { Animatable(1.6f) }
            LaunchedEffect(c) { sc.animateTo(1f, spring(Spring.DampingRatioMediumBouncy)) }
            Text(
                "$c", color = Color.White, fontSize = 140.sp, fontWeight = FontWeight.Thin,
                modifier = Modifier.align(Alignment.Center).graphicsLayer { scaleX = sc.value; scaleY = sc.value }
            )
        }

        // ---------------- bottom
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = !engine.isRecording,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val clarity = engine.settings.clarity
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChipAnim(engine.stabSupported && (engine.videoMode || engine.mode == CamMode.GANDA || engine.liveActive)) {
                            GlassChip("STAB", engine.settings.stabilizer) { engine.toggleStabilizer() }
                        }
                        ChipAnim(engine.mode == CamMode.FOTO || engine.mode == CamMode.POTRET || engine.mode == CamMode.PRO || engine.mode == CamMode.VIDEO) {
                            GlassChip(if (clarity > 0) "JERNIH $clarity" else "JERNIH", clarity > 0) { engine.cycleClarity() }
                        }
                        ChipAnim(engine.liveActive) {
                            GlassChip("LIVE ${engine.settings.liveSeconds}s", true) { engine.cycleLiveSeconds() }
                        }
                        ChipAnim(engine.mode == CamMode.SELANG) {
                            GlassChip("TIAP ${engine.settings.tlInterval} DTK", true) { engine.cycleTlInterval() }
                        }
                    }
                    Box(Modifier.size(10.dp))
                }
            }
            AnimatedVisibility(
                visible = engine.mode == CamMode.POTRET && !engine.isBusy,
                enter = fadeIn(tween(200)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(200))
            ) {
                Column {
                    BlurPanel(engine)
                    Box(Modifier.size(10.dp))
                }
            }
            AnimatedVisibility(
                visible = engine.mode == CamMode.PRO && !engine.isBusy,
                enter = fadeIn(tween(200)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(200))
            ) {
                Column {
                    ProPanel(engine)
                    Box(Modifier.size(10.dp))
                }
            }
            ZoomSelector(engine) { p -> engine.selectPreset(p) { z -> smoothZoom(z) } }
            Box(Modifier.size(14.dp))
            ModeSwitcher(engine)
            Box(Modifier.size(18.dp))

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // thumbnail terakhir -> galeri
                val pop = remember { Animatable(1f) }
                LaunchedEffect(engine.lastUri) {
                    if (engine.lastUri != null) {
                        pop.snapTo(0.72f)
                        pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                    }
                }
                Box(
                    Modifier.size(54.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                        .liquidGlass(RoundedCornerShape(16.dp))
                        .clickable { showGallery = true },
                    contentAlignment = Alignment.Center
                ) {
                    val t = engine.lastThumb
                    if (t != null) {
                        Image(
                            t.asImageBitmap(), null, contentScale = ContentScale.Crop,
                            modifier = Modifier.padding(3.dp).fillMaxSize().clip(RoundedCornerShape(13.dp))
                        )
                    } else Icon(Icons.Rounded.PhotoLibrary, null, tint = Color.White.copy(0.8f))
                }

                Shutter(engine) {
                    if (engine.settings.haptic) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    engine.onShutter()
                }

                GlassButton(size = 54.dp, onClick = { engine.flip() }) {
                    Icon(Icons.Rounded.Cameraswitch, null, tint = Color.White)
                }
            }
        }

        // toast: muncul/hilang halus, teks terakhir tetap tampil selama memudar
        var lastMsg by remember { mutableStateOf("") }
        engine.message?.let { lastMsg = it }
        AnimatedVisibility(
            visible = engine.message != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { -it / 2 },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 128.dp, start = 24.dp, end = 24.dp)
        ) {
            Box(
                Modifier.liquidGlass(RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) { Text(lastMsg, color = Color.White, fontSize = 14.sp) }
        }

        // kedip rana
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = blink.value }.background(Color.Black))

        if (showGallery) GalleryScreen(engine) { showGallery = false; engine.refreshLast() }
        if (showSettings) SettingsScreen(engine.settings, engine.stabInfo) {
            showSettings = false
            if (engine.settings.cameraKey != cameraKeyOnOpen) engine.bind(owner)
            else engine.applyStabilizer()
        }

        EmonSplash()
    }
}

// ======================================================================= komponen
@Composable
private fun RecordTimer() {
    var sec by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); sec++ } }
    Row(
        Modifier.liquidGlass().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val blinkA by rememberInfiniteTransition(label = "rec").animateFloat(
            1f, 0.25f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse), label = "rec-a"
        )
        Box(Modifier.size(9.dp).graphicsLayer { alpha = blinkA }.clip(CircleShape).background(Red))
        Box(Modifier.size(8.dp))
        Text("%02d:%02d".format(sec / 60, sec % 60), color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

/** Chip kaca kecil: titik kuning = aktif. Dipakai untuk Stabilizer, Penjernih, dan durasi Live. */
@Composable
internal fun GlassChip(label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.liquidGlass(RoundedCornerShape(50), 0.8f)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(if (on) Yellow else Color.White.copy(0.4f)))
        Text(
            label,
            color = if (on) Yellow else Color.White.copy(0.8f),
            fontSize = 11.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LiveIcon(color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val c = center
        drawCircle(color, radius = size.minDimension * 0.12f, center = c)
        drawCircle(color, radius = size.minDimension * 0.28f, center = c, style = Stroke(2.2f * density))
        drawCircle(
            color, radius = size.minDimension * 0.46f, center = c,
            style = Stroke(1.8f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * density, 4f * density)))
        )
    }
}

/** Garis horizon dari sensor akselerometer: kuning saat HP rata. */
@Composable
private fun LevelIndicator() {
    val context = LocalContext.current
    var tilt by remember { mutableFloatStateOf(0f) }
    var upright by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var fx = 0f
        var fy = 9.8f
        var fz = 0f
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                fx += 0.15f * (e.values[0] - fx)
                fy += 0.15f * (e.values[1] - fy)
                fz += 0.15f * (e.values[2] - fz)
                tilt = Math.toDegrees(atan2(fx.toDouble(), fy.toDouble())).toFloat()
                upright = abs(fz) < 6f
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }

    if (!upright) return
    val level = abs(tilt) < 1.2f
    Canvas(Modifier.fillMaxSize()) {
        val half = 60.dp.toPx()
        val col = if (level) Yellow else Color.White.copy(0.8f)
        // tanda tetap kiri-kanan
        drawLine(Color.White.copy(0.5f), Offset(center.x - half - 34.dp.toPx(), center.y), Offset(center.x - half - 14.dp.toPx(), center.y), 2f * density)
        drawLine(Color.White.copy(0.5f), Offset(center.x + half + 14.dp.toPx(), center.y), Offset(center.x + half + 34.dp.toPx(), center.y), 2f * density)
        if (abs(tilt) < 45f) {
            rotate(degrees = tilt, pivot = center) {
                drawLine(col, Offset(center.x - half, center.y), Offset(center.x + half, center.y), 2.5f * density)
            }
        }
    }
}

@Composable
private fun ZoomSelector(engine: CameraEngine, onSelect: (Float) -> Unit) {
    val back = engine.lensFacing == CameraSelector.LENS_FACING_BACK
    // zoom maksimum yang bisa dicapai lensa utama (tetap benar walau sedang di ultra-wide)
    val topZoom = if (engine.usingUltra) engine.mainMaxZoom else engine.maxZoom
    val presets = buildList {
        if (back) add(0.6f)          // tombol 0.6x selalu ada di kamera belakang
        add(1f)
        if (topZoom >= 1.95f) add(2f)
        if (topZoom >= 4.95f) add(5f)
    }
    val shown = engine.displayZoom
    val active = presets.minByOrNull { abs(it - shown) }!!

    fun fmt(v: Float) = if (abs(v - v.toInt()) < 0.05f) "${v.toInt()}" else String.format(Locale.US, "%.1f", v)

    Row(
        Modifier.liquidGlass().padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { p ->
            val isActive = p == active
            val s by animateFloatAsState(if (isActive) 44f else 34f, label = "z")
            Box(
                Modifier.size(s.dp).clip(CircleShape)
                    .background(if (isActive) Color.Black.copy(0.45f) else Color.Transparent)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(p) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isActive) fmt(shown) + "x" else fmt(p),
                    color = if (isActive) Yellow else Color.White,
                    fontSize = if (isActive) 13.sp else 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Tombol rana: cincin kaca + inti "cairan" yang bergoyang saat Live aktif. */
@Composable
private fun Shutter(engine: CameraEngine, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.88f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "p"
    )
    val phase by rememberInfiniteTransition(label = "w").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "ph"
    )
    val wobble = if (engine.liveActive) 0.035f else 0f
    // cincin progres selama Live Photo direkam ("tahan HP diam sampai penuh")
    val liveBusy = engine.isBusy && engine.liveActive
    val progress = remember { Animatable(0f) }
    LaunchedEffect(liveBusy) {
        if (liveBusy) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(engine.settings.liveSeconds * 1000, easing = LinearEasing))
        } else progress.snapTo(0f)
    }
    val recordingShrink by animateFloatAsState(
        if (engine.isRecording) 0.55f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "r"
    )
    val tintAnim by animateColorAsState(
        if (engine.mode == CamMode.VIDEO || engine.mode == CamMode.SELANG || engine.mode == CamMode.GANDA) Red else Color.White,
        tween(260), label = "shutter-tint"
    )

    Box(
        Modifier.size(86.dp).scale(press).liquidGlass(CircleShape, 1.2f)
            .clickable(
                interactionSource = src, indication = null,
                enabled = !engine.isBusy || engine.isRecording, onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (progress.value > 0f) {
            Canvas(Modifier.size(86.dp)) {
                val inset = 4.dp.toPx()
                drawArc(
                    Yellow, -90f, 360f * progress.value, false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(3.5f * density, cap = StrokeCap.Round)
                )
            }
        }
        Canvas(Modifier.size(66.dp)) {
            val base = size.minDimension / 2f * recordingShrink
            val path = Path()
            val n = 72
            for (i in 0..n) {
                val t = (i * 2 * PI / n).toFloat()
                val r = base * (1f + wobble * (sin(3 * t + phase) + 0.6f * sin(5 * t - phase * 1.3f)))
                val x = center.x + r * cos(t)
                val y = center.y + r * sin(t)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val tint = tintAnim
            drawPath(
                path,
                Brush.radialGradient(
                    listOf(tint, tint.copy(0.82f)),
                    center = Offset(center.x - base * 0.3f, center.y - base * 0.4f),
                    radius = base * 1.6f
                )
            )
        }
    }
}
