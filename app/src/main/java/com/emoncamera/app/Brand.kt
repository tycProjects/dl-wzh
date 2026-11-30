package com.emoncamera.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val BrandBg = Brush.linearGradient(listOf(Color(0xFF0B1026), Color(0xFF2A1670), Color(0xFF06222E)))

/** Logo "EC" di dalam lensa kaca. Sama dengan icon aplikasi. */
@Composable
fun EmonLogo(logoSize: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(logoSize).liquidGlass(CircleShape, 1.5f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.minDimension
            val sw = s * 0.09f
            val e = Brush.linearGradient(
                listOf(Color.White, Color(0xFFFFE27A)),
                start = Offset(s * 0.2f, s * 0.3f), end = Offset(s * 0.5f, s * 0.7f)
            )
            val c = Brush.linearGradient(
                listOf(Color(0xFFFFF1B8), Color(0xFFFFB300)),
                start = Offset(s * 0.5f, s * 0.3f), end = Offset(s * 0.8f, s * 0.7f)
            )
            val top = s * 0.33f
            val bot = s * 0.67f
            val mid = s * 0.5f
            val ex = s * 0.25f
            val ew = s * 0.16f
            val path = Path().apply {
                moveTo(ex + ew, top); lineTo(ex, top); lineTo(ex, bot); lineTo(ex + ew, bot)
                moveTo(ex, mid); lineTo(ex + ew * 0.85f, mid)
            }
            drawPath(path, e, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val r = s * 0.17f
            val cx = s * 0.65f
            drawArc(
                c, 45f, 270f, false,
                topLeft = Offset(cx - r, mid - r), size = Size(r * 2, r * 2),
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
    }
}

/** Layar pembuka singkat dengan logo EC. */
@Composable
fun EmonSplash() {
    var visible by remember { mutableStateOf(true) }
    val fade = remember { Animatable(1f) }
    val pop = remember { Animatable(0.55f) }

    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        delay(1000)
        fade.animateTo(0f, tween(380))
        visible = false
    }

    if (visible) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { this.alpha = fade.value }.background(BrandBg),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EmonLogo(
                    120.dp,
                    Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                )
                Box(Modifier.height(22.dp))
                Text("EmonCamera", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Box(Modifier.height(4.dp))
                Text("Abadikan momen hidup", color = Color.White.copy(0.65f), fontSize = 13.sp)
            }
        }
    }
}
