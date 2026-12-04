package com.masrify.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF000000)
val Card = Color(0xFF101013)
val Dim = Color(0xFF8E8E93)
val Accent = Color(0xFF6FB4FF)

/**
 * "Liquid glass" ringan: gradasi tembus pandang + highlight tepi (specular).
 * Tanpa blur real-time sehingga tetap mulus di HP Android 8 sekalipun.
 */
fun Modifier.glass(shape: Shape, strong: Boolean = false): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(
        Color(0xFF7DB7FF).copy(alpha = if (strong) .34f else .22f),
        Color(0xFF0E1A2E).copy(alpha = if (strong) .88f else .80f))))
    .border(1.dp, Brush.verticalGradient(listOf(
        Color.White.copy(.55f), Color.White.copy(.06f), Color.White.copy(.22f))), shape)

@Composable
fun T(text: String, size: TextUnit = 16.sp, weight: FontWeight = FontWeight.Medium,
      color: Color = Color.White, mod: Modifier = Modifier, lines: Int = 1, track: TextUnit = (-0.4).sp) =
    BasicText(text, mod, TextStyle(color = color, fontSize = size, fontWeight = weight, letterSpacing = track),
        maxLines = lines, overflow = TextOverflow.Ellipsis)

enum class Ic { Home, Search, Music, Sliders, Play, Pause, Next, Prev, Heart, HeartFill, Down, Dots }

/** Ikon digambar manual (tanpa library icons) supaya APK kecil. */
@Composable
fun Icon(kind: Ic, tint: Color = Color.White, size: Dp = 24.dp, mod: Modifier = Modifier) {
    Canvas(mod.size(size)) {
        val w = this.size.width; val h = this.size.height
        val st = Stroke(width = w * .09f, cap = StrokeCap.Round)
        fun tri(x0: Float, flip: Boolean = false) = Path().apply {
            if (!flip) { moveTo(w * x0, h * .2f); lineTo(w * (x0 + .5f), h * .5f); lineTo(w * x0, h * .8f) }
            else { moveTo(w * x0, h * .2f); lineTo(w * (x0 - .5f), h * .5f); lineTo(w * x0, h * .8f) }
            close() }
        when (kind) {
            Ic.Play -> drawPath(tri(.28f), tint)
            Ic.Pause -> { drawRoundRect(tint, Offset(w * .25f, h * .2f), androidx.compose.ui.geometry.Size(w * .17f, h * .6f), androidx.compose.ui.geometry.CornerRadius(4f))
                drawRoundRect(tint, Offset(w * .58f, h * .2f), androidx.compose.ui.geometry.Size(w * .17f, h * .6f), androidx.compose.ui.geometry.CornerRadius(4f)) }
            Ic.Next -> { drawPath(tri(.15f), tint); drawPath(tri(.45f), tint)
                drawLine(tint, Offset(w * .88f, h * .2f), Offset(w * .88f, h * .8f), w * .08f, StrokeCap.Round) }
            Ic.Prev -> { drawPath(tri(.85f, true), tint); drawPath(tri(.55f, true), tint)
                drawLine(tint, Offset(w * .12f, h * .2f), Offset(w * .12f, h * .8f), w * .08f, StrokeCap.Round) }
            Ic.Home -> { val p = Path().apply { moveTo(w * .12f, h * .5f); lineTo(w * .5f, h * .15f); lineTo(w * .88f, h * .5f)
                lineTo(w * .78f, h * .5f); lineTo(w * .78f, h * .85f); lineTo(w * .22f, h * .85f); lineTo(w * .22f, h * .5f); close() }
                drawPath(p, tint) }
            Ic.Search -> { drawCircle(tint, w * .28f, Offset(w * .43f, h * .43f), style = Stroke(w * .11f))
                drawLine(tint, Offset(w * .63f, h * .63f), Offset(w * .88f, h * .88f), w * .12f, StrokeCap.Round) }
            Ic.Music -> { drawLine(tint, Offset(w * .62f, h * .2f), Offset(w * .62f, h * .68f), w * .09f, StrokeCap.Round)
                drawLine(tint, Offset(w * .62f, h * .2f), Offset(w * .85f, h * .3f), w * .09f, StrokeCap.Round)
                drawCircle(tint, w * .15f, Offset(w * .47f, h * .72f)) }
            Ic.Sliders -> { for ((i, x) in listOf(.28f, .55f, .75f).withIndex()) {
                val y = h * (.25f + i * .25f); drawLine(tint, Offset(w * .12f, y), Offset(w * .88f, y), w * .07f, StrokeCap.Round)
                drawCircle(tint, w * .1f, Offset(w * x, y)) } }
            Ic.Heart, Ic.HeartFill -> { val p = Path().apply { moveTo(w * .5f, h * .85f)
                cubicTo(w * .05f, h * .55f, w * .1f, h * .15f, w * .32f, h * .18f)
                cubicTo(w * .45f, h * .2f, w * .5f, h * .3f, w * .5f, h * .3f)
                cubicTo(w * .5f, h * .3f, w * .55f, h * .2f, w * .68f, h * .18f)
                cubicTo(w * .9f, h * .15f, w * .95f, h * .55f, w * .5f, h * .85f); close() }
                if (kind == Ic.HeartFill) drawPath(p, tint) else drawPath(p, tint, style = st) }
            Ic.Down -> { val p = Path().apply { moveTo(w * .22f, h * .38f); lineTo(w * .5f, h * .65f); lineTo(w * .78f, h * .38f) }
                drawPath(p, tint, style = st) }
            Ic.Dots -> for (x in listOf(.25f, .5f, .75f)) drawCircle(tint, w * .06f, Offset(w * x, h * .5f))
        }
    }
}

@Composable
fun CircleBtn(mod: Modifier = Modifier, content: @Composable () -> Unit) =
    Box(mod.clip(CircleShape).background(Color.White.copy(.16f)), contentAlignment = androidx.compose.ui.Alignment.Center) { content() }
