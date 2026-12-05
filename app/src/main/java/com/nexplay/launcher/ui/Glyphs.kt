package com.nexplay.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Identidades gráficas originales dibujadas con Canvas (sin logos de terceros).
private val Ink = Color(0xFF1E1B4B)

@Composable
fun AndroidGlyph(s: Dp = 88.dp) = Canvas(Modifier.size(s)) {
    val w = size.width
    drawArc(Color.White, 180f, 180f, true, Offset(w * .2f, w * .12f), Size(w * .6f, w * .5f))
    drawRoundRect(Color.White, Offset(w * .2f, w * .34f), Size(w * .6f, w * .5f), CornerRadius(w * .08f))
    drawCircle(Ink, w * .04f, Offset(w * .38f, w * .3f))
    drawCircle(Ink, w * .04f, Offset(w * .62f, w * .3f))
}

@Composable
fun PlayGlyph(s: Dp = 88.dp) = Canvas(Modifier.size(s)) {
    val w = size.width
    val p = Path().apply {
        moveTo(w * .3f, w * .2f); lineTo(w * .8f, w * .5f); lineTo(w * .3f, w * .8f); close()
    }
    drawPath(p, Color.White)
}

@Composable
fun HandheldGlyph(s: Dp = 88.dp) = Canvas(Modifier.size(s)) {
    val w = size.width
    drawRoundRect(Color.White, Offset(w * .04f, w * .25f), Size(w * .92f, w * .5f), CornerRadius(w * .12f))
    drawRoundRect(Ink, Offset(w * .26f, w * .32f), Size(w * .48f, w * .36f), CornerRadius(w * .04f))
    drawCircle(Ink, w * .035f, Offset(w * .14f, w * .5f))
    drawCircle(Ink, w * .035f, Offset(w * .86f, w * .5f))
}

@Composable
fun GearGlyph(s: Dp = 44.dp, color: Color = Color.White) = Canvas(Modifier.size(s)) {
    val w = size.width
    drawCircle(color, w * .26f, center, style = Stroke(w * .1f))
    for (k in 0 until 8) rotate(k * 45f) {
        drawRoundRect(color, Offset(w * .46f, w * .06f), Size(w * .08f, w * .14f), CornerRadius(w * .02f))
    }
}

@Composable
fun GridGlyph(s: Dp = 32.dp, color: Color = Color.White) = Canvas(Modifier.size(s)) {
    val w = size.width
    for (i in 0..2) for (j in 0..2) drawCircle(color, w * .09f, Offset(w * (.2f + .3f * i), w * (.2f + .3f * j)))
}

// ---------- Glifos originales para los modos Play y Portátil ----------

@Composable
fun SearchGlyph(s: Dp = 24.dp, color: Color = Color.White) = Canvas(Modifier.size(s)) {
    val w = size.width
    drawCircle(color, w * .28f, Offset(w * .42f, w * .42f), style = Stroke(w * .1f))
    drawLine(color, Offset(w * .63f, w * .63f), Offset(w * .88f, w * .88f), strokeWidth = w * .1f, cap = StrokeCap.Round)
}

@Composable
fun WifiGlyph(s: Dp, color: Color) = Canvas(Modifier.size(s)) {
    val w = size.width
    for (r in listOf(.42f, .30f, .18f)) {
        drawArc(color, 225f, 90f, false, Offset(w * (.5f - r), w * (.8f - r)), Size(2 * r * w, 2 * r * w),
            style = Stroke(w * .07f, cap = StrokeCap.Round))
    }
    drawCircle(color, w * .05f, Offset(w * .5f, w * .8f))
}

@Composable
fun BatteryGlyph(level: Int, charging: Boolean, w: Dp, color: Color) = Canvas(Modifier.size(w, w * 0.5f)) {
    val bw = size.width; val bh = size.height
    drawRoundRect(color, Offset(0f, 0f), Size(bw * .9f, bh), CornerRadius(bh * .2f), style = Stroke(bh * .09f))
    drawRoundRect(color, Offset(bw * .92f, bh * .32f), Size(bw * .07f, bh * .36f), CornerRadius(bh * .1f))
    val f = (level.coerceIn(0, 100) / 100f)
    drawRoundRect(if (level > 20) Color(0xFF2DB84C) else Color(0xFFE5443B), Offset(bh * .14f, bh * .14f),
        Size((bw * .9f - bh * .28f) * f, bh * .72f), CornerRadius(bh * .1f))
    if (charging) {
        val p = Path().apply {
            moveTo(bw * .5f, bh * .12f); lineTo(bw * .36f, bh * .55f); lineTo(bw * .47f, bh * .55f)
            lineTo(bw * .42f, bh * .9f); lineTo(bw * .58f, bh * .42f); lineTo(bw * .47f, bh * .42f); close()
        }
        drawPath(p, Color.White)
    }
}

/** Iconos de la barra inferior del modo Portátil (dibujo propio, trazo de color). */
@Composable
fun BarGlyph(kind: String, s: Dp, c: Color) = Canvas(Modifier.size(s)) {
    val w = size.width; val sw = w * 0.09f
    val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (kind) {
        "home" -> {
            val p = Path().apply { moveTo(w * .3f, w * .72f); lineTo(w * .3f, w * .28f); lineTo(w * .7f, w * .72f); lineTo(w * .7f, w * .28f) }
            drawPath(p, c, style = Stroke(w * .11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "web" -> {
            drawCircle(c, w * .36f, style = st)
            drawOval(c, Offset(w * .34f, w * .14f), Size(w * .32f, w * .72f), style = st)
            drawLine(c, Offset(w * .14f, w * .5f), Offset(w * .86f, w * .5f), sw)
        }
        "news" -> {
            drawRoundRect(c, Offset(w * .2f, w * .14f), Size(w * .6f, w * .72f), CornerRadius(w * .08f), style = st)
            for (i in 0..2) drawLine(c, Offset(w * .32f, w * (.34f + .16f * i)), Offset(w * .68f, w * (.34f + .16f * i)), sw * .8f)
        }
        "store" -> {
            drawRoundRect(c, Offset(w * .2f, w * .32f), Size(w * .6f, w * .54f), CornerRadius(w * .08f), style = st)
            drawArc(c, 180f, 180f, false, Offset(w * .34f, w * .12f), Size(w * .32f, w * .4f), style = st)
        }
        "library" -> {
            for (i in 0..1) for (j in 0..1) {
                drawRoundRect(c, Offset(w * (.16f + .38f * i), w * (.16f + .38f * j)), Size(w * .30f, w * .30f), CornerRadius(w * .06f), style = st)
            }
        }
        "favs" -> {
            val p = Path()
            for (k in 0 until 10) {
                val r = if (k % 2 == 0) w * .38f else w * .17f
                val a = (-90.0 + k * 36.0) * Math.PI / 180.0
                val x = w * .5f + (r * Math.cos(a)).toFloat(); val y = w * .54f + (r * Math.sin(a)).toFloat()
                if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close(); drawPath(p, c, style = st)
        }
        "pads" -> {
            drawRoundRect(c, Offset(w * .1f, w * .3f), Size(w * .8f, w * .42f), CornerRadius(w * .2f), style = st)
            drawLine(c, Offset(w * .28f, w * .44f), Offset(w * .28f, w * .6f), sw)
            drawLine(c, Offset(w * .2f, w * .52f), Offset(w * .36f, w * .52f), sw)
            drawCircle(c, w * .05f, Offset(w * .66f, w * .46f)); drawCircle(c, w * .05f, Offset(w * .76f, w * .58f))
        }
        "sites" -> {
            drawRoundRect(c, Offset(w * .26f, w * .1f), Size(w * .48f, w * .8f), CornerRadius(w * .08f), style = st)
            drawLine(c, Offset(w * .44f, w * .78f), Offset(w * .56f, w * .78f), sw)
        }
        "settings" -> {
            drawCircle(c, w * .22f, center, style = st)
            for (k in 0 until 8) rotate(k * 45f) { drawLine(c, Offset(w * .5f, w * .1f), Offset(w * .5f, w * .2f), sw) }
        }
        "power" -> {
            drawArc(c, -60f, 300f, false, Offset(w * .18f, w * .2f), Size(w * .64f, w * .64f), style = st)
            drawLine(c, Offset(w * .5f, w * .1f), Offset(w * .5f, w * .5f), sw)
        }
    }
}

/** Glifos de línea fina para el menú principal minimalista. */
@Composable
fun ModeGlyph(kind: String, s: Dp, color: Color = Color.White) = Canvas(Modifier.size(s)) {
    val w = size.width
    val st = Stroke(w * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (kind) {
        "android" -> for (i in 0..1) for (j in 0..1) {
            drawRoundRect(color, Offset(w * (.14f + .38f * i), w * (.14f + .38f * j)), Size(w * .34f, w * .34f), CornerRadius(w * .07f), style = st)
        }
        "play" -> {
            drawCircle(color, w * .4f, center, style = st)
            val p = Path().apply { moveTo(w * .42f, w * .34f); lineTo(w * .68f, w * .5f); lineTo(w * .42f, w * .66f); close() }
            drawPath(p, color, style = st)
        }
        else -> {
            drawRoundRect(color, Offset(w * .26f, w * .2f), Size(w * .48f, w * .6f), CornerRadius(w * .06f), style = st)
            drawRoundRect(color, Offset(w * .08f, w * .2f), Size(w * .12f, w * .6f), CornerRadius(w * .05f), style = st)
            drawRoundRect(color, Offset(w * .80f, w * .2f), Size(w * .12f, w * .6f), CornerRadius(w * .05f), style = st)
        }
    }
}
