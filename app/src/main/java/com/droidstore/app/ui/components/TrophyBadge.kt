package com.droidstore.app.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Кубок: золотая чаша с ручками и ножкой, на чаше знак DroidStore. Рисуется векторно, без картинок. */
@Composable
fun TrophyBadge(title: String, modifier: Modifier = Modifier) {
    val spin by androidx.compose.animation.core.rememberInfiniteTransition(label = "trophySpin").animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(2400),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "trophyAngle",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier
                .size(64.dp)
                .graphicsLayer {
                    rotationY = spin
                    cameraDistance = 12f * density
                },
        ) {
            val w = size.width
            val h = size.height
            val gold = Brush.verticalGradient(listOf(Color(0xFFFFE58A), Color(0xFFD4A017)))
            val goldDark = Color(0xFF9C7410)
            val stroke = w * 0.05f
            // ручки
            drawArc(goldDark, startAngle = 90f, sweepAngle = 180f, useCenter = false,
                topLeft = Offset(w * 0.08f, h * 0.18f), size = Size(w * 0.26f, h * 0.30f), style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(goldDark, startAngle = -90f, sweepAngle = 180f, useCenter = false,
                topLeft = Offset(w * 0.66f, h * 0.18f), size = Size(w * 0.26f, h * 0.30f), style = Stroke(stroke, cap = StrokeCap.Round))
            // чаша
            val cup = Path().apply {
                moveTo(w * 0.22f, h * 0.10f)
                lineTo(w * 0.78f, h * 0.10f)
                lineTo(w * 0.74f, h * 0.44f)
                quadraticBezierTo(w * 0.70f, h * 0.62f, w * 0.50f, h * 0.62f)
                quadraticBezierTo(w * 0.30f, h * 0.62f, w * 0.26f, h * 0.44f)
                close()
            }
            drawPath(cup, gold)
            // знак DroidStore на чаше: фиолетовый треугольник
            val mark = Path().apply {
                moveTo(w * 0.50f, h * 0.22f)
                lineTo(w * 0.62f, h * 0.44f)
                lineTo(w * 0.38f, h * 0.44f)
                close()
            }
            drawPath(mark, Color(0xFF7A3FB0))
            // ножка и основание
            drawRoundRect(goldDark, topLeft = Offset(w * 0.44f, h * 0.60f), size = Size(w * 0.12f, h * 0.20f), cornerRadius = CornerRadius(w * 0.02f))
            drawRoundRect(Color(0xFF7A3FB0), topLeft = Offset(w * 0.28f, h * 0.78f), size = Size(w * 0.44f, h * 0.12f), cornerRadius = CornerRadius(w * 0.04f))
        }
        Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}
