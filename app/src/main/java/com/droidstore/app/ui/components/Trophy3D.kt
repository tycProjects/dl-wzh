package com.droidstore.app.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/** Палитра кубка. Вид выбирается автоматически по названию, поэтому кубки разные. */
private data class TrophyPalette(
    val light: Color,
    val mid: Color,
    val dark: Color,
    val ring: Color,
    val accent: Color,
)

private val TROPHY_PALETTES = listOf(
    // золотой
    TrophyPalette(Color(0xFFFFF3B0), Color(0xFFD4A017), Color(0xFF6B4A06), Color(0xFF9C7410), Color(0xFF7A3FB0)),
    // серебряный
    TrophyPalette(Color(0xFFF5F7FA), Color(0xFF9CA3AF), Color(0xFF374151), Color(0xFF6B7280), Color(0xFF7A3FB0)),
    // бронзовый
    TrophyPalette(Color(0xFFF5C9A0), Color(0xFFB86A3A), Color(0xFF5A2E14), Color(0xFF7A3F1F), Color(0xFF7A3FB0)),
    // фиолетовый
    TrophyPalette(Color(0xFFE9D8FF), Color(0xFF8B5CF6), Color(0xFF2E1550), Color(0xFF4A2370), Color(0xFFFFD166)),
    // розовый
    TrophyPalette(Color(0xFFFFE0F0), Color(0xFFD9467A), Color(0xFF5A1830), Color(0xFF8A2A55), Color(0xFFFFD166)),
)

/**
 * Кубок с объёмным затенением: блики и тени пересчитываются при повороте.
 * Вид (золото, серебро, бронза, фиолет, розовый) выбирается по названию.
 * Вращается сам и пальцем (проведите по кубку влево или вправо).
 */
@Composable
fun Trophy3D(title: String) {
    val palette = TROPHY_PALETTES[(title.hashCode().let { if (it < 0) -it else it }) % TROPHY_PALETTES.size]
    var drag by remember { mutableFloatStateOf(0f) }
    val auto by rememberInfiniteTransition(label = "trophyAuto").animateFloat(
        initialValue = -20f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        label = "trophyAutoAngle",
    )
    val angle = drag + auto
    val rad = Math.toRadians(angle.toDouble()).toFloat()

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier
                .size(120.dp)
                .graphicsLayer {
                    rotationY = angle
                    cameraDistance = 14f * density
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, delta -> drag += delta * 0.6f }
                },
        ) {
            val w = size.width
            val h = size.height
            val hi = (0.5f + 0.28f * sin(rad)).coerceIn(0.12f, 0.88f)
            val metal = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to palette.dark,
                    (hi - 0.18f).coerceAtLeast(0.05f) to palette.mid,
                    hi to palette.light,
                    (hi + 0.2f).coerceAtMost(0.95f) to palette.mid,
                    1f to palette.dark,
                ),
            )
            val accentBrush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to palette.accent.copy(alpha = 0.6f),
                    hi to palette.light,
                    1f to palette.accent.copy(alpha = 0.6f),
                ),
            )

            // ручки
            val handleW = w * 0.075f
            drawArc(palette.ring, startAngle = 90f, sweepAngle = 180f, useCenter = false,
                topLeft = Offset(w * 0.08f, h * 0.18f), size = Size(w * 0.26f, h * 0.30f),
                style = Stroke(handleW, cap = StrokeCap.Round))
            drawArc(palette.ring, startAngle = -90f, sweepAngle = 180f, useCenter = false,
                topLeft = Offset(w * 0.66f, h * 0.18f), size = Size(w * 0.26f, h * 0.30f),
                style = Stroke(handleW, cap = StrokeCap.Round))

            // чаша
            val cup = Path().apply {
                moveTo(w * 0.22f, h * 0.10f)
                lineTo(w * 0.78f, h * 0.10f)
                lineTo(w * 0.74f, h * 0.44f)
                quadraticBezierTo(w * 0.70f, h * 0.62f, w * 0.50f, h * 0.62f)
                quadraticBezierTo(w * 0.30f, h * 0.62f, w * 0.26f, h * 0.44f)
                close()
            }
            drawPath(cup, metal)
            // светлая кромка
            drawRoundRect(
                palette.light.copy(alpha = 0.7f),
                topLeft = Offset(w * 0.22f, h * 0.085f),
                size = Size(w * 0.56f, h * 0.03f),
                cornerRadius = CornerRadius(h * 0.015f),
            )

            // знак DroidStore на чаше
            val mark = Path().apply {
                moveTo(w * 0.50f, h * 0.20f)
                lineTo(w * 0.63f, h * 0.44f)
                lineTo(w * 0.37f, h * 0.44f)
                close()
            }
            drawPath(mark, accentBrush)
            drawPath(mark, Color.White.copy(alpha = 0.25f), style = Stroke(w * 0.006f))

            // ножка и основание
            drawRoundRect(palette.ring, topLeft = Offset(w * 0.44f, h * 0.60f), size = Size(w * 0.12f, h * 0.20f), cornerRadius = CornerRadius(w * 0.02f))
            drawRoundRect(
                Brush.verticalGradient(listOf(palette.mid, palette.dark)),
                topLeft = Offset(w * 0.28f, h * 0.78f),
                size = Size(w * 0.44f, h * 0.12f),
                cornerRadius = CornerRadius(w * 0.04f),
            )
        }
        Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}
