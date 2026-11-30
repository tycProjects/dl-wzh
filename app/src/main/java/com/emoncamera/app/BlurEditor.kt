package com.emoncamera.app

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val Yellow = Color(0xFFFFD60A)

/**
 * Editor blur latar belakang untuk foto yang sudah ada: orang dipisahkan sekali, lalu slider mengatur
 * kekuatan blur dengan pratinjau langsung. "Simpan salinan" membuat file baru (BLUR_...), foto asli tidak diubah.
 */
@Composable
fun BlurEditor(engine: CameraEngine, item: MediaItem, onClose: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var base by remember { mutableStateOf<Bitmap?>(null) }
    var mask by remember { mutableStateOf<BackgroundBlur.Mask?>(null) }
    var failed by remember { mutableStateOf(false) }
    var strength by remember { mutableFloatStateOf(engine.settings.blur / 100f) }
    var rendered by remember { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }

    BackHandler(enabled = !saving) { onClose() }

    // 1) muat pratinjau (maks 1280 px) dan hitung masker subjek sekali saja
    LaunchedEffect(item.uri) {
        val b = withContext(Dispatchers.IO) { BackgroundBlur.decodeUri(context, item.uri, 1280) }
        if (b == null) { failed = true; return@LaunchedEffect }
        base = b
        val m = withContext(Dispatchers.Default) { BackgroundBlur.computeMask(b) }
        if (m == null) failed = true else mask = m
    }

    // 2) render ulang pratinjau tiap slider bergeser (ditunda sebentar; yang lama otomatis dibatalkan)
    LaunchedEffect(strength, base, mask) {
        val b = base
        val m = mask
        if (b == null || m == null) return@LaunchedEffect
        delay(40)
        if (strength < 0.01f) { rendered = b; return@LaunchedEffect }
        val out = withContext(Dispatchers.Default) {
            try {
                val copy = b.copy(Bitmap.Config.ARGB_8888, true)
                if (copy == null) null else BackgroundBlur.compose(copy, m, strength)
            } catch (e: Throwable) { null }
        }
        if (out != null) rendered = out
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val shown = rendered ?: base
        if (shown != null) {
            Image(
                shown.asImageBitmap(), null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(top = 80.dp, bottom = 200.dp)
            )
        }

        // bar atas
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassButton(onClick = { if (!saving) onClose() }) { Text("✕", color = Color.White, fontSize = 20.sp) }
            Box(Modifier.liquidGlass().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text("Blur latar belakang", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(Modifier.size(46.dp))
        }

        // memuat / gagal
        if (shown == null && !failed) {
            Row(
                Modifier.align(Alignment.Center).liquidGlass(RoundedCornerShape(50), 0.9f).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(color = Yellow, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                Text("Menganalisis foto…", color = Color.White, fontSize = 13.sp)
            }
        } else if (mask == null && !failed) {
            // pratinjau sudah tampil, masker masih dihitung
            Row(
                Modifier.align(Alignment.Center).liquidGlass(RoundedCornerShape(50), 0.9f).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(color = Yellow, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                Text("Memisahkan orang dari latar…", color = Color.White, fontSize = 13.sp)
            }
        }
        if (failed) {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp).liquidGlass(RoundedCornerShape(24.dp), 1.2f).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Foto ini tidak bisa diproses.\nCoba foto lain atau ulangi nanti.",
                    color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center
                )
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(0.18f))
                        .clickable { onClose() }.padding(horizontal = 24.dp, vertical = 10.dp)
                ) { Text("Tutup", color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        }

        // panel bawah: slider + simpan
        AnimatedVisibility(
            visible = mask != null && !failed,
            enter = fadeIn(tween(220)), exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)
                    .liquidGlass(RoundedCornerShape(28.dp), 1f).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Kekuatan blur", color = Color.White.copy(0.8f), fontSize = 13.sp)
                    Text("${(strength * 100).roundToInt()}%", color = Yellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = strength, onValueChange = { strength = it },
                    colors = SliderDefaults.colors(
                        thumbColor = Yellow, activeTrackColor = Yellow, inactiveTrackColor = Color.White.copy(0.25f)
                    )
                )
                if (mask?.fallback == true) {
                    Text(
                        "Tidak ada orang terdeteksi: fokus diletakkan di tengah foto",
                        color = Color.White.copy(0.65f), fontSize = 11.sp
                    )
                }
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Yellow)
                        .clickable(enabled = !saving) {
                            val m = mask ?: return@clickable
                            val s = strength
                            scope.launch {
                                saving = true
                                val ok = withContext(Dispatchers.IO) {
                                    try {
                                        val full = BackgroundBlur.decodeUri(context, item.uri, 4096)
                                        if (full == null) false else {
                                            val out = if (s < 0.01f) full else BackgroundBlur.compose(full, m, s)
                                            val uri = engine.saveEditedPhoto(out, "BLUR", item.uri)
                                            if (out !== full) out.recycle()
                                            full.recycle()
                                            uri != null
                                        }
                                    } catch (e: Throwable) { false }
                                }
                                saving = false
                                if (ok) {
                                    engine.message = "Salinan dengan blur tersimpan"
                                    onSaved()
                                } else engine.message = "Gagal menyimpan, memori mungkin tidak cukup"
                            }
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Simpan salinan", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }

        // menyimpan
        if (saving) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(0.5f)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
                Row(
                    Modifier.liquidGlass(RoundedCornerShape(50), 0.9f).padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = Yellow, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                    Text("Menyimpan…", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
