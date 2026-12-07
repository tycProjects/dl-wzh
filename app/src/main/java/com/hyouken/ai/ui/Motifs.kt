package com.hyouken.ai.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Ubin motion graphics berlapis datar yang bergerak terus (loop). Dipakai sebagai banner dan template. */
@Composable
fun MotifTile(kind: Int, modifier: Modifier = Modifier, label: String? = null) {
    val pal = listOf(
        HC.Accent to HC.Cream, HC.Teal to HC.Cream, HC.Sand to HC.Ink,
        HC.Moss to HC.Cream, HC.Cream to HC.Accent, HC.Ink to HC.Sand,
    )
    val (bg, fg) = pal[kind.mod(pal.size)]
    val t by rememberInfiniteTransition(label = "motif").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart),
        label = "t"
    )
    val tau = (2 * PI).toFloat()
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val u = minOf(w, h)
            val c = Offset(w / 2, h / 2)
            when (kind.mod(6)) {
                0 -> {
                    for (i in 0 until 3) {
                        val a = (t + i / 3f) * tau
                        drawCircle(fg, u * 0.09f, c + Offset(cos(a) * u * 0.28f, sin(a) * u * 0.28f))
                    }
                    drawCircle(fg, u * 0.28f, c, style = Stroke(u * 0.012f))
                }
                1 -> {
                    rotate(t * 360f, c) {
                        drawRect(fg, c - Offset(u * 0.18f, u * 0.18f), Size(u * 0.36f, u * 0.36f), style = Stroke(u * 0.03f))
                    }
                    rotate(-t * 360f, c) {
                        drawRect(fg, c - Offset(u * 0.1f, u * 0.1f), Size(u * 0.2f, u * 0.2f))
                    }
                }
                2 -> for (r in 0..4) {
                    val path = Path()
                    for (x in 0..40) {
                        val px = w * x / 40f
                        val py = h * (0.25f + 0.12f * r) + sin(x / 40f * tau + t * tau + r) * u * 0.05f
                        if (x == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(path, fg, style = Stroke(u * 0.02f, cap = StrokeCap.Round))
                }
                3 -> for (i in 0 until 7) {
                    val bh = u * (0.12f + 0.28f * abs(sin(t * tau + i * 0.7f)))
                    drawRoundRect(
                        fg, Offset(w * 0.18f + i * w * 0.095f, h * 0.5f - bh / 2),
                        Size(w * 0.05f, bh), CornerRadius(w * 0.025f)
                    )
                }
                4 -> for (i in 0 until 5) for (j in 0 until 5) {
                    val ph = t * tau + (i + j) * 0.6f
                    drawCircle(fg, u * (0.015f + 0.02f * (0.5f + 0.5f * sin(ph))), Offset(w * (0.2f + i * 0.15f), h * (0.2f + j * 0.15f)))
                }
                else -> for (i in 0 until 3) {
                    val p = (t + i / 3f) % 1f
                    drawCircle(fg.copy(alpha = 1f - p), u * (0.05f + 0.35f * p), c, style = Stroke(u * 0.02f))
                }
            }
        }
        if (label != null) {
            Text(label, color = fg, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp))
        }
    }
}
