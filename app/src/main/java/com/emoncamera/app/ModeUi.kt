package com.emoncamera.app

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

private val Yellow = Color(0xFFFFD60A)

private fun fmtShutter(ns: Long): String =
    if (ns >= 500_000_000L) "%.1f dtk".format(ns / 1e9) else "1/${(1e9 / ns).roundToInt()}"

/** Chip yang muncul / hilang dengan animasi halus. */
@Composable
fun ChipAnim(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandHorizontally(tween(220, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.8f),
        exit = fadeOut(tween(120)) + shrinkHorizontally(tween(180)) + scaleOut(targetScale = 0.8f)
    ) { content() }
}

/** Panel kontrol manual untuk mode Pro: eksposur (ISO + kecepatan rana), fokus, white balance. */
@Composable
fun ProPanel(engine: CameraEngine) {
    var tab by remember { mutableIntStateOf(0) }
    val sliderColors = SliderDefaults.colors(
        thumbColor = Yellow, activeTrackColor = Yellow, inactiveTrackColor = Color.White.copy(0.25f)
    )
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .liquidGlass(RoundedCornerShape(24.dp), 0.8f).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip("EKSPOSUR", tab == 0) { tab = 0 }
            GlassChip("FOKUS", tab == 1) { tab = 1 }
            GlassChip("WB", tab == 2) { tab = 2 }
            GlassChip("RESET", false) { engine.resetPro() }
        }
        Box(Modifier.size(8.dp))
        Crossfade(targetState = tab, animationSpec = tween(160), label = "pro-tab") { t ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when (t) {
                    0 -> {
                        if (!engine.proSupported) {
                            Text("HP ini tidak mendukung eksposur manual penuh", color = Color.White.copy(0.7f), fontSize = 12.sp)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassChip("AUTO", !engine.proAeManual) { engine.updateProAe(false) }
                                GlassChip("MANUAL", engine.proAeManual) { engine.updateProAe(true) }
                            }
                            if (engine.proAeManual) {
                                val lr = ln(engine.isoMax.toFloat() / engine.isoMin)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("ISO ${engine.proIso}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(72.dp))
                                    Slider(
                                        value = (ln(engine.proIso.toFloat() / engine.isoMin) / lr).coerceIn(0f, 1f),
                                        onValueChange = { v -> engine.updateProIso((engine.isoMin * exp(v * lr)).roundToInt()) },
                                        colors = sliderColors, modifier = Modifier.weight(1f)
                                    )
                                }
                                val sr = ln(engine.shutMaxNs.toFloat() / engine.shutMinNs)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(fmtShutter(engine.proShutterNs), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(72.dp))
                                    Slider(
                                        value = (ln(engine.proShutterNs.toFloat() / engine.shutMinNs) / sr).coerceIn(0f, 1f),
                                        onValueChange = { v -> engine.updateProShutter((engine.shutMinNs * exp(v * sr)).toLong()) },
                                        colors = sliderColors, modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Text("Eksposur otomatis. Pilih MANUAL untuk atur ISO dan kecepatan rana", color = Color.White.copy(0.7f), fontSize = 12.sp)
                            }
                        }
                    }
                    1 -> {
                        if (engine.focusMaxDiopter <= 0f) {
                            Text("Kamera ini berfokus tetap", color = Color.White.copy(0.7f), fontSize = 12.sp)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassChip("AUTO", !engine.proAfManual) { engine.updateProAf(false) }
                                GlassChip("MANUAL", engine.proAfManual) { engine.updateProAf(true) }
                            }
                            if (engine.proAfManual) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (engine.proFocus < 0.05f) "Jauh" else "${(100f / engine.proFocus).roundToInt()} cm",
                                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(72.dp)
                                    )
                                    Slider(
                                        value = (engine.proFocus / engine.focusMaxDiopter).coerceIn(0f, 1f),
                                        onValueChange = { v -> engine.updateProFocus(v * engine.focusMaxDiopter) },
                                        colors = sliderColors, modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("AUTO", "SIANG", "MENDUNG", "PIJAR", "NEON").forEachIndexed { i, label ->
                                GlassChip(label, engine.proWb == i) { engine.updateProWb(i) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pengatur kekuatan blur latar untuk mode Potret. */
@Composable
fun BlurPanel(engine: CameraEngine) {
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .liquidGlass(RoundedCornerShape(24.dp), 0.8f).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "BLUR ${engine.settings.blur}%", color = Color.White, fontSize = 12.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.width(84.dp)
            )
            Slider(
                value = engine.settings.blur / 100f,
                onValueChange = { v -> engine.settings.setBlur((v * 100f).roundToInt()) },
                colors = SliderDefaults.colors(
                    thumbColor = Yellow, activeTrackColor = Yellow, inactiveTrackColor = Color.White.copy(0.25f)
                ),
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            "Blur diterapkan saat foto diambil. Bisa diubah lagi di galeri (tombol blur)",
            color = Color.White.copy(0.65f), fontSize = 11.sp
        )
    }
}

/** Pemilih mode: bisa digeser, item terpilih otomatis bergulir ke tengah, warna beralih halus, ada getar tick. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ModeSwitcher(engine: CameraEngine) {
    val view = LocalView.current
    val scroll = rememberScrollState()
    val requesters = remember { CamMode.values().associateWith { BringIntoViewRequester() } }
    LaunchedEffect(engine.mode) { requesters[engine.mode]?.bringIntoView() }

    Row(
        Modifier.padding(horizontal = 20.dp).liquidGlass().padding(4.dp).horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CamMode.values().forEach { m ->
            val sel = engine.mode == m
            val bg by animateColorAsState(
                if (sel) Color.White.copy(0.28f) else Color.Transparent, tween(220), label = "mode-bg"
            )
            val fg by animateColorAsState(
                if (sel) Yellow else Color.White.copy(0.85f), tween(220), label = "mode-fg"
            )
            Box(
                Modifier.bringIntoViewRequester(requesters.getValue(m))
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable(enabled = !engine.isRecording && !engine.isBusy) {
                        if (!sel) {
                            if (engine.settings.haptic) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            engine.selectMode(m)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(m.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = fg)
            }
        }
    }
}

/** Petunjuk & indikator khusus tiap mode (selang waktu, panorama, video ganda) + status proses. */
@Composable
fun BoxScope.ModeOverlay(engine: CameraEngine) {
    // teks petunjuk (berganti dengan crossfade)
    val hint: String? = when (engine.mode) {
        CamMode.SELANG ->
            if (engine.isRecording) "SELANG WAKTU • ${engine.tlFrames} bingkai • klip ${"%.1f".format(engine.tlFrames / 30f)} dtk"
            else if (!engine.isBusy) "Foto tiap ${engine.settings.tlInterval} dtk jadi video 30 fps. Taruh HP di tempat yang stabil"
            else null
        CamMode.PANORAMA ->
            if (engine.panoActive) {
                val a = when (engine.panoDir) { 1 -> "→"; -1 -> "←"; else -> "" }
                "$a Geser pelan ke satu arah • tekan rana untuk selesai $a".trim()
            } else if (!engine.isBusy) "Tekan rana, lalu geser kamera pelan ke satu arah"
            else null
        else -> null
    }
    Crossfade(
        targetState = hint, animationSpec = tween(200), label = "hint",
        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 70.dp, start = 24.dp, end = 24.dp)
    ) { t -> if (t != null) Hint(t) }

    // panorama: garis pemandu + progres
    AnimatedVisibility(
        visible = engine.mode == CamMode.PANORAMA && engine.panoActive,
        enter = fadeIn(tween(200)), exit = fadeOut(tween(200)),
        modifier = Modifier.fillMaxSize()
    ) { PanoGuide(engine) }

    // video ganda: jendela kecil yang bisa diseret, tap untuk menukar kamera
    PipWindow(engine)

    // spinner proses latar belakang
    AnimatedVisibility(
        visible = engine.isBusy && engine.busyLabel != null,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
        exit = fadeOut(tween(220)),
        modifier = Modifier.align(Alignment.Center)
    ) {
        Row(
            Modifier.liquidGlass(RoundedCornerShape(50), 0.9f).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(color = Yellow, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
            Text(engine.busyLabel ?: "", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BoxScope.PipWindow(engine: CameraEngine) {
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    AnimatedVisibility(
        visible = engine.mode == CamMode.GANDA && engine.dualActive,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.7f, animationSpec = tween(260, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.7f),
        modifier = Modifier.align(Alignment.TopEnd)
    ) {
        Box(
            Modifier.statusBarsPadding().padding(top = 70.dp, end = 16.dp)
                .offset { IntOffset(dx.roundToInt(), dy.roundToInt()) }
                .size(width = 108.dp, height = 144.dp)
                .liquidGlass(RoundedCornerShape(18.dp), 0.9f).padding(2.dp)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(Unit) { detectTapGestures(onTap = { if (!engine.isRecording) engine.swapDual() }) }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        dx += drag.x
                        dy += drag.y
                    }
                }
        ) {
            AndroidView(factory = { engine.previewView2 }, modifier = Modifier.size(width = 104.dp, height = 140.dp))
        }
    }
}

/** Garis pemandu horizontal di tengah layar + panah yang bergerak ke arah geser + bar progres. */
@Composable
private fun PanoGuide(engine: CameraEngine) {
    val t by rememberInfiniteTransition(label = "pano").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "pano-t"
    )
    val progress by animateFloatAsState(
        (engine.panoKeys / PanoramaStitcher.MAX_KEYS.toFloat()).coerceIn(0f, 1f),
        tween(250), label = "pano-progress"
    )
    val dir = if (engine.panoDir < 0) -1f else 1f
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2f
            drawLine(Yellow.copy(0.55f), Offset(24.dp.toPx(), y), Offset(size.width - 24.dp.toPx(), y), 2.dp.toPx(), StrokeCap.Round)
            // tiga panah menjalar searah geser
            for (i in 0..2) {
                val f = ((t + i / 3f) % 1f)
                val x = if (dir > 0) size.width * (0.2f + 0.6f * f) else size.width * (0.8f - 0.6f * f)
                val a = (1f - kotlin.math.abs(f - 0.5f) * 2f).coerceIn(0f, 1f)
                val s = 10.dp.toPx()
                drawLine(Yellow.copy(a), Offset(x - dir * s, y - s), Offset(x, y), 3.dp.toPx(), StrokeCap.Round)
                drawLine(Yellow.copy(a), Offset(x - dir * s, y + s), Offset(x, y), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 118.dp)
                .size(width = 220.dp, height = 6.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(0.25f))
        ) {
            Box(Modifier.fillMaxWidth(progress.coerceAtLeast(0.02f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Yellow))
        }
    }
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.liquidGlass(RoundedCornerShape(50), 0.8f).padding(horizontal = 14.dp, vertical = 7.dp)) {
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
