package com.faris.island.island

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/*
 * Gaya Baru: gradien pemutar, gelombang, dan piringan. Semua memakai clock bersama
 * (rememberWavePhase) yang hanya berjalan saat musik diputar dan kartu terbuka.
 * Tidak ada animasi terpisah, tidak ada bitmap baru yang dibuat per frame.
 */

/**
 * Gradien pemutar: warna sampul dari atas gelap ke bawah, dengan cahaya lembut yang berpindah
 * pelan (siklus ±8 detik). Saat dijeda, fase berhenti dan cahaya diam di tempatnya.
 */
internal fun Modifier.newStyleGradient(accent: Color, phase: () -> Float): Modifier = drawWithCache {
    val base = lerp(accent, Color.Black, 0.45f)
    val glow = lerp(accent, Color.White, 0.25f)
    val vertical = Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.10f),
        0.5f to base.copy(alpha = 0.55f),
        1f to base.copy(alpha = 0.85f),
    )
    val radius = maxOf(1f, size.width * 0.70f, size.height * 0.65f)
    val halo = Brush.radialGradient(
        0f to glow.copy(alpha = 0.55f),
        0.55f to glow.copy(alpha = 0.22f),
        1f to glow.copy(alpha = 0f),
        center = Offset.Zero,
        radius = radius,
    )
    onDrawBehind {
        drawRect(vertical)
        // Fase bersama naik 3,5 rad/detik; 0,224 kali itu ≈ 0,78 rad/detik, siklus sekitar 8 detik.
        val t = phase() * 0.224f
        val cx = size.width * (0.60f + 0.23f * cos(t))
        val cy = size.height * (0.78f + 0.17f * sin(t))
        translate(cx, cy) { drawCircle(halo, radius = radius, center = Offset.Zero) }
    }
}

/** Gelombang: artwork diredupkan sebagai latar kartu. Dipakai menggantikan backdrop biasa. */
internal fun Modifier.newStyleWavesArtwork(art: Bitmap?): Modifier {
    if (art == null || art.isRecycled) return this
    return drawWithCache {
        val image = art.asImageBitmap()
        val shade = Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.44f),
            0.45f to Color.Black.copy(alpha = 0.69f),
            1f to Color.Black.copy(alpha = 0.90f),
        )
        onDrawBehind {
            drawCoverCrop(image, 0f, 0f, size.width, size.height, alpha = 0.82f)
            drawRect(shade)
        }
    }
}

/**
 * Sampul piringan: piringan hitam dengan alur tipis dan label berisi artwork. Berputar
 * mengikuti fase bersama; satu putaran sekitar 6 detik saat memutar, diam saat dijeda.
 */
@Composable
internal fun NewStyleVinylArt(art: Bitmap?, spinning: Boolean, phase: () -> Float, modifier: Modifier) {
    val image: ImageBitmap? = remember(art) { art?.takeUnless { it.isRecycled }?.asImageBitmap() }
    // Satu Path dipakai ulang di setiap frame; sebelumnya dibuat baru 30-60 kali per detik.
    val labelPath = remember { Path() }
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = center
        // 17,14 derajat per rad fase: 60 derajat per detik, satu putaran per 6 detik.
        val angle = if (spinning) phase() * 17.14f else 0f
        rotate(angle, pivot = c) {
            drawCircle(Color(0xFF0B0B0F), radius = r, center = c)
            val groove = 1.dp.toPx()
            for (i in 1..4) {
                drawCircle(Color.White.copy(alpha = 0.06f), radius = r * (0.92f - i * 0.12f), center = c,
                    style = Stroke(groove))
            }
            val label = r * 0.46f
            if (image != null) {
                labelPath.reset()
                labelPath.addOval(Rect(c.x - label, c.y - label, c.x + label, c.y + label))
                clipPath(labelPath) {
                    drawCoverCrop(image, c.x - label, c.y - label, label * 2f, label * 2f, alpha = 1f)
                }
            } else {
                drawCircle(Color(0xFF2A2A33), radius = label, center = c)
            }
            drawCircle(Color.Black, radius = r * 0.05f, center = c)
        }
    }
}

/** Potong bagian tengah artwork sampai mengisi tujuan (seperti ContentScale.Crop). */
private fun DrawScope.drawCoverCrop(
    image: ImageBitmap,
    dstLeft: Float,
    dstTop: Float,
    dstW: Float,
    dstH: Float,
    alpha: Float,
) {
    if (dstW < 1f || dstH < 1f) return
    val scale = maxOf(dstW / image.width, dstH / image.height)
    val sw = (dstW / scale).roundToInt().coerceIn(1, image.width)
    val sh = (dstH / scale).roundToInt().coerceIn(1, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - sw) / 2, (image.height - sh) / 2),
        srcSize = IntSize(sw, sh),
        dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
        dstSize = IntSize(dstW.roundToInt(), dstH.roundToInt()),
        alpha = alpha,
    )
}

/**
 * Garis tepi kartu: satu garis halus di dalam batas kaca, dengan sudut yang sama seperti panel.
 * Digambar sekali per ukuran; tidak ada animasi dan tidak ada bitmap baru.
 */
internal fun Modifier.newStyleOutline(cornerPx: Float, widthDp: Int, opacityPct: Int, color: Color): Modifier {
    if (widthDp <= 0 || opacityPct <= 0) return this
    return drawWithCache {
        val stroke = widthDp.dp.toPx()
        val inset = stroke / 2f
        val radius = (cornerPx - inset).coerceAtLeast(0f)
        val lineColor = color.copy(alpha = opacityPct.coerceIn(0, 100) / 100f)
        onDrawBehind {
            drawRoundRect(
                color = lineColor,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(stroke),
            )
        }
    }
}
