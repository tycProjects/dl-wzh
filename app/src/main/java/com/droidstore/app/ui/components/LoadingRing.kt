package com.droidstore.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Загрузка: вращающееся кольцо с градиентом и три пульсирующие точки в центре. */
@Composable
fun LoadingRing(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "ringSpin")
    val angle by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "ringAngle",
    )
    val pulse by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ringPulse",
    )
    val primary = MaterialTheme.colorScheme.primary
    val pink = MaterialTheme.colorScheme.secondary
    Box(modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(96.dp).graphicsLayer { rotationZ = angle }) {
            val stroke = size.minDimension * 0.07f
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, primary, pink, Color.Transparent)),
                startAngle = 0f,
                sweepAngle = 280f,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(0f, 0.33f, 0.66f).forEach { delay ->
                val k = ((pulse + delay) % 1f)
                Box(
                    Modifier
                        .size((6 + 3 * (1 - (k - 0.5f).let { if (it < 0) -it else it } * 2)).dp)
                        .graphicsLayer { alpha = 0.4f + 0.6f * (1 - (k - 0.5f).let { if (it < 0) -it else it } * 2) }
                        .background(primary, androidx.compose.foundation.shape.CircleShape),
                )
            }
        }
    }
}
