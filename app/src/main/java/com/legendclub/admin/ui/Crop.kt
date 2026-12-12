package com.legendclub.admin.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Full-screen cropper: drag to move, pinch to zoom, choose the shape. Returns a JPEG. No library needed. */
@Composable
fun ImageCropper(uri: Uri, aspects: List<Pair<String, Float>> = listOf("1:1" to 1f), circle: Boolean = false, outWidth: Int = 720, onDone: (ByteArray) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        bmp = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1; while (o.outWidth / s > 2200 || o.outHeight / s > 2200) s *= 2
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }
        }
    }
    var aspect by remember { mutableFloatStateOf(aspects.first().second) }
    var zoom by remember(uri, aspect) { mutableFloatStateOf(1f) }
    var off by remember(uri, aspect) { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(Size.Zero) }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val b = bmp
            if (b == null) androidx.compose.material3.CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            else {
                // crop window inside the available area
                val cw = box.width * 0.88f; val ch = (cw / aspect).coerceAtMost(box.height * 0.70f); val cwF = ch * aspect
                val base = maxOf(cwF / b.width, ch / b.height)          // smallest scale that covers the window
                fun clamp(o: Offset, z: Float): Offset { val e = base * z; val mx = (b.width * e - cwF) / 2; val my = (b.height * e - ch) / 2; return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my)) }
                Box(Modifier.fillMaxSize().onSizeChanged { box = Size(it.width.toFloat(), it.height.toFloat()) }.pointerInput(uri, aspect, base) {
                    detectTransformGestures { _, pan, z, _ -> zoom = (zoom * z).coerceIn(1f, 8f); off = clamp(off + pan, zoom) }
                }) {
                    Canvas(Modifier.fillMaxSize()) {
                        val e = base * zoom; val w = b.width * e; val h = b.height * e
                        val left = size.width / 2 + off.x - w / 2; val top = size.height / 2 + off.y - h / 2
                        drawImage(b.asImageBitmap(), dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()), dstSize = androidx.compose.ui.unit.IntSize(w.toInt(), h.toInt()))
                        val wl = (size.width - cwF) / 2; val wt = (size.height - ch) / 2
                        val hole = Path().apply { if (circle) addOval(androidx.compose.ui.geometry.Rect(wl, wt, wl + cwF, wt + ch)) else addRoundRect(androidx.compose.ui.geometry.RoundRect(wl, wt, wl + cwF, wt + ch, CornerRadius(18f, 18f))) }
                        clipPath(hole, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.65f)) }
                        drawPath(hole, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
                    }
                }
                Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Drag and pinch to crop", color = Color.White, fontWeight = FontWeight.Bold)
                    if (aspects.size > 1) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        aspects.forEach { (n, a) -> Text(n, color = if (aspect == a) Color.Black else Color.White, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (aspect == a) Color.White else Color(0x33FFFFFF)).clickable { aspect = a }.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    }
                }
                Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0x33FFFFFF)).clickable(onClick = onCancel).padding(16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text("Done", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0xFFE11D48)).clickable {
                        val e = base * zoom; val srcW = cwF / e; val srcH = ch / e
                        val cx = b.width / 2f - off.x / e; val cy = b.height / 2f - off.y / e
                        val x0 = (cx - srcW / 2).coerceIn(0f, b.width - srcW); val y0 = (cy - srcH / 2).coerceIn(0f, b.height - srcH)
                        val crop = Bitmap.createBitmap(b, x0.toInt(), y0.toInt(), srcW.toInt().coerceAtLeast(1).coerceAtMost(b.width - x0.toInt()), srcH.toInt().coerceAtLeast(1).coerceAtMost(b.height - y0.toInt()))
                        val ow = minOf(outWidth, crop.width); val oh = (ow / aspect).toInt().coerceAtLeast(1)
                        val out = Bitmap.createScaledBitmap(crop, ow, oh, true); val bos = ByteArrayOutputStream(); out.compress(Bitmap.CompressFormat.JPEG, 88, bos); onDone(bos.toByteArray())
                    }.padding(16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}
