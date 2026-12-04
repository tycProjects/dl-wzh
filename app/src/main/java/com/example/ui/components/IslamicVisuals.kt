package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Compose Canvas Islamic 8-point geometric star (Rub el Hizb) pattern
 * with optional slow ambient rotation respecting reduced-motion settings.
 */
@Composable
fun IslamicGeometricPattern(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    animateRotation: Boolean = true
) {
    val reducedMotion = LocalReducedMotion.current
    val infiniteTransition = rememberInfiniteTransition(label = "geo_pattern")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 48_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "geo_angle"
    )
    val rotationDeg = if (animateRotation && !reducedMotion) angle else 0f

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(size.width, size.height) * 0.44f

        rotate(rotationDeg, pivot = Offset(cx, cy)) {
            listOf(1f, 0.72f, 0.44f).forEachIndexed { idx, scale ->
                val r = maxR * scale
                val half = r * 0.707f
                // First square
                drawRect(
                    color = tint.copy(alpha = tint.alpha * (1f - idx * 0.2f)),
                    topLeft = Offset(cx - half, cy - half),
                    size = androidx.compose.ui.geometry.Size(half * 2f, half * 2f),
                    style = Stroke(width = 1.6f)
                )
                // Rotated 45° square forming Rub el Hizb
                rotate(45f, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = tint.copy(alpha = tint.alpha * (1f - idx * 0.2f)),
                        topLeft = Offset(cx - half, cy - half),
                        size = androidx.compose.ui.geometry.Size(half * 2f, half * 2f),
                        style = Stroke(width = 1.6f)
                    )
                }
            }
            // Outer octagonal star ring
            val points = 16
            val path = Path()
            for (i in 0 until points) {
                val rad = (2.0 * PI * i / points)
                val radius = if (i % 2 == 0) maxR * 1.06f else maxR * 0.85f
                val px = cx + (radius * cos(rad)).toFloat()
                val py = cy + (radius * sin(rad)).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color = tint, style = Stroke(width = 1.4f))
        }
    }
}

/**
 * Animated Analog Clock built with Jetpack Compose Canvas for the Custom Time Picker
 * and the Custom Azan Ringing Screen.
 */
@Composable
fun AnimatedAnalogClock(
    hour: Int,
    minute: Int,
    second: Int = 0,
    modifier: Modifier = Modifier,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    dialColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    handColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = minOf(size.width, size.height) / 2f - 6f

            drawCircle(color = dialColor, radius = radius, center = Offset(cx, cy))
            drawCircle(color = ringColor.copy(alpha = 0.65f), radius = radius, center = Offset(cx, cy), style = Stroke(width = 3f))

            // Hour tick marks
            for (i in 0 until 12) {
                val angle = Math.toRadians((i * 30.0) - 90.0)
                val inner = if (i % 3 == 0) radius * 0.78f else radius * 0.85f
                val outer = radius * 0.93f
                drawLine(
                    color = if (i % 3 == 0) ringColor else handColor.copy(alpha = 0.45f),
                    start = Offset(cx + (inner * cos(angle)).toFloat(), cy + (inner * sin(angle)).toFloat()),
                    end = Offset(cx + (outer * cos(angle)).toFloat(), cy + (outer * sin(angle)).toFloat()),
                    strokeWidth = if (i % 3 == 0) 3.5f else 1.8f,
                    cap = StrokeCap.Round
                )
            }

            // Hour hand
            val hourAngle = Math.toRadians(((hour % 12) + minute / 60.0) * 30.0 - 90.0)
            drawLine(
                color = handColor,
                start = Offset(cx, cy),
                end = Offset(cx + (radius * 0.50f * cos(hourAngle)).toFloat(), cy + (radius * 0.50f * sin(hourAngle)).toFloat()),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )

            // Minute hand
            val minAngle = Math.toRadians((minute + second / 60.0) * 6.0 - 90.0)
            drawLine(
                color = ringColor,
                start = Offset(cx, cy),
                end = Offset(cx + (radius * 0.72f * cos(minAngle)).toFloat(), cy + (radius * 0.72f * sin(minAngle)).toFloat()),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round
            )

            // Second hand
            val secAngle = Math.toRadians(second * 6.0 - 90.0)
            drawLine(
                color = ringColor.copy(alpha = 0.8f),
                start = Offset(cx, cy),
                end = Offset(cx + (radius * 0.80f * cos(secAngle)).toFloat(), cy + (radius * 0.80f * sin(secAngle)).toFloat()),
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )

            drawCircle(color = ringColor, radius = 6f, center = Offset(cx, cy))
        }
    }
}
