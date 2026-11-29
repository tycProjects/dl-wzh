package com.liquidcam.app

import android.Manifest
import android.content.pm.PackageManager
import android.view.HapticFeedbackConstants
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import kotlin.math.cos
import kotlin.math.sin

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
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.liquidGlass(RoundedCornerShape(28.dp)).clickable { request() }
                .padding(horizontal = 28.dp, vertical = 18.dp)
        ) { Text("Izinkan akses kamera", color = Color.White, fontWeight = FontWeight.SemiBold) }
    }
}

// ======================================================================= layar utama
@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val engine = remember { CameraEngine(context) }

    LaunchedEffect(Unit) { engine.bind(owner) }

    var focusPos by remember { mutableStateOf<Offset?>(null) }
    var showViewer by remember { mutableStateOf(false) }
    LaunchedEffect(focusPos) { if (focusPos != null) { delay(900); focusPos = null } }
    LaunchedEffect(engine.message) { if (engine.message != null) { delay(2500); engine.message = null } }

    val zoomAnim = remember { Animatable(1f) }
    fun smoothZoom(target: Float) {
        scope.launch {
            zoomAnim.snapTo(engine.zoomRatio)
            zoomAnim.animateTo(target, tween(350)) { engine.setZoom(value) }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { engine.previewView }, modifier = Modifier.fillMaxSize())

        // gestur: tap = fokus, dobel tap = balik kamera, cubit = zoom
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { o -> focusPos = o; engine.focus(o.x, o.y) },
                        onDoubleTap = { engine.flip() }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, z, _ -> engine.setZoom(engine.zoomRatio * z) }
                }
        )

        // scrim tipis agar kaca & teks terbaca
        Box(
            Modifier.fillMaxWidth().height(140.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(0.45f), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth().height(330.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.6f))))
        )

        // cincin fokus
        focusPos?.let { p ->
            val s by animateFloatAsState(1f, spring(Spring.DampingRatioMediumBouncy), label = "f")
            Box(
                Modifier
                    .offset { IntOffset((p.x - 36.dp.toPx()).toInt(), (p.y - 36.dp.toPx()).toInt()) }
                    .size(72.dp)
                    .scale(1.4f - 0.4f * s)
                    .liquidGlass(CircleShape, 0.6f)
            )
        }

        // ---------------- top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(onClick = { engine.cycleFlash() }, active = engine.flashMode != ImageCapture.FLASH_MODE_OFF) {
                Icon(
                    when (engine.flashMode) {
                        ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                        ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                        else -> Icons.Rounded.FlashOff
                    },
                    null, tint = if (engine.flashMode == ImageCapture.FLASH_MODE_OFF) Color.White else Yellow
                )
            }

            if (engine.isRecording) RecordTimer()

            GlassButton(
                onClick = { engine.liveEnabled = !engine.liveEnabled },
                active = engine.liveEnabled && !engine.videoMode
            ) { LiveIcon(if (engine.liveEnabled && !engine.videoMode) Yellow else Color.White) }
        }

        // ---------------- bottom
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ZoomSelector(engine) { smoothZoom(it) }
            Box(Modifier.size(14.dp))
            ModeSwitcher(engine)
            Box(Modifier.size(18.dp))

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // thumbnail terakhir
                Box(
                    Modifier.size(54.dp).liquidGlass(RoundedCornerShape(16.dp))
                        .clickable(enabled = engine.lastThumb != null) { showViewer = true },
                    contentAlignment = Alignment.Center
                ) {
                    engine.lastThumb?.let {
                        Image(
                            it.asImageBitmap(), null, contentScale = ContentScale.Crop,
                            modifier = Modifier.padding(3.dp).fillMaxSize().clip(RoundedCornerShape(13.dp))
                        )
                    }
                }

                Shutter(engine) {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    engine.onShutter()
                }

                GlassButton(size = 54.dp, onClick = { engine.flip() }) {
                    Icon(Icons.Rounded.Cameraswitch, null, tint = Color.White)
                }
            }
        }

        // toast
        engine.message?.let {
            Box(
                Modifier.align(Alignment.Center).liquidGlass(RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) { Text(it, color = Color.White, fontSize = 14.sp) }
        }

        if (showViewer) Viewer(engine) { showViewer = false }
    }
}

// ======================================================================= komponen
@Composable
private fun RecordTimer() {
    var sec by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); sec++ } }
    Row(
        Modifier.liquidGlass().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(Red))
        Box(Modifier.size(8.dp))
        Text("%02d:%02d".format(sec / 60, sec % 60), color = Color.White, fontWeight = FontWeight.SemiBold)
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
            style = Stroke(1.8f * density, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f * density, 4f * density)))
        )
    }
}

@Composable
private fun ZoomSelector(engine: CameraEngine, onSelect: (Float) -> Unit) {
    val base = listOf(0.6f, 1f, 2f, 5f).filter { it >= engine.minZoom - 0.01f && it <= engine.maxZoom + 0.01f }
    val presets = if (engine.minZoom < 0.99f && base.none { it < 1f }) listOf(engine.minZoom) + base else base
    if (presets.isEmpty()) return
    val active = presets.minByOrNull { abs(it - engine.zoomRatio) }!!

    fun fmt(v: Float) = if (abs(v - v.toInt()) < 0.05f) "${v.toInt()}" else "%.1f".format(v)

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
                    if (isActive) fmt(engine.zoomRatio) + "x" else fmt(p),
                    color = if (isActive) Yellow else Color.White,
                    fontSize = if (isActive) 13.sp else 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ModeSwitcher(engine: CameraEngine) {
    Row(
        Modifier.liquidGlass().padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf("FOTO" to false, "VIDEO" to true).forEach { (label, isVideo) ->
            val sel = engine.videoMode == isVideo
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (sel) Color.White.copy(0.28f) else Color.Transparent)
                    .clickable(enabled = !engine.isRecording) { engine.videoMode = isVideo }
                    .padding(horizontal = 18.dp, vertical = 7.dp)
            ) {
                Text(
                    label, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    color = if (sel) Yellow else Color.White.copy(0.85f)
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
    val wobble = if (engine.liveEnabled && !engine.videoMode) 0.035f else 0f
    val recordingShrink by animateFloatAsState(if (engine.isRecording) 0.55f else 1f, label = "r")

    Box(
        Modifier.size(86.dp).scale(press).liquidGlass(CircleShape, 1.2f)
            .clickable(interactionSource = src, indication = null, enabled = !engine.isBusy || engine.isRecording, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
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
            val tint = if (engine.videoMode) Red else Color.White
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

// ======================================================================= viewer + hold untuk Live
@Composable
private fun Viewer(engine: CameraEngine, onClose: () -> Unit) {
    val photo = engine.lastPhotoUri
    val video = engine.lastVideoUri
    var big by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var playing by remember { mutableStateOf(photo == null) }

    LaunchedEffect(photo) {
        if (photo != null) big = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { engine.decode(photo, 2) }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(photo, video) {
                detectTapGestures(
                    onPress = {
                        if (photo != null && video != null) {
                            playing = true
                            tryAwaitRelease()
                            playing = false
                        }
                    },
                    onTap = { if (photo == null && video != null) playing = !playing }
                )
            }
    ) {
        big?.let {
            Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
        if (playing && video != null) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(video)
                        setOnPreparedListener { it.isLooping = photo == null; start() }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(onClick = onClose) { Text("✕", color = Color.White, fontSize = 18.sp) }
            if (engine.lastIsLive && video != null) {
                Row(
                    Modifier.liquidGlass().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiveIcon(Yellow)
                    Box(Modifier.size(6.dp))
                    Text("LIVE • tahan layar untuk memutar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
