package com.mayaai.assistant.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.mayaai.assistant.ui.theme.MayaColors
import com.mayaai.assistant.voice.VoiceState
import kotlin.math.PI
import kotlin.math.sin

fun stateColor(state: VoiceState): Color = when (state) {
    VoiceState.IDLE -> MayaColors.Blue
    VoiceState.LISTENING -> MayaColors.Cyan
    VoiceState.PROCESSING -> MayaColors.Purple
    VoiceState.THINKING -> MayaColors.Purple
    VoiceState.SPEAKING -> MayaColors.Ok
    VoiceState.ERROR -> MayaColors.Danger
}

/** Circular AI core with neon rings. Its colour, ring speed and pulse are driven by the real [VoiceState]. */
@Composable
fun AiCore(state: VoiceState, level: Float, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "core")
    val fast = state == VoiceState.THINKING || state == VoiceState.PROCESSING
    val ringMs = if (fast) 3500 else 12000
    val rotation1 by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(ringMs, easing = LinearEasing)), label = "ring1"
    )
    val rotation2 by transition.animateFloat(
        initialValue = 360f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(ringMs * 2 / 3, easing = LinearEasing)), label = "ring2"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse"
    )
    val color by animateColorAsState(stateColor(state), tween(400), label = "coreColor")
    val levelAnimated by animateFloatAsState(level, tween(120), label = "level")

    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val stroke = 4.dp.toPx()

        drawCircle(
            brush = Brush.radialGradient(listOf(color.copy(alpha = 0.40f), Color.Transparent), center = c, radius = r),
            radius = r
        )
        val coreScale = when (state) {
            VoiceState.LISTENING -> 1f + levelAnimated * 0.18f
            VoiceState.SPEAKING, VoiceState.THINKING, VoiceState.PROCESSING -> pulse
            else -> 1f
        }
        val coreRadius = r * 0.42f * coreScale
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), color, Color.Transparent), center = c, radius = coreRadius),
            radius = coreRadius
        )
        drawCircle(color = color.copy(alpha = 0.35f), radius = r * 0.95f, style = Stroke(width = 1.dp.toPx()))

        rotate(rotation1, c) {
            val d = r * 1.6f
            val topLeft = Offset(c.x - d / 2f, c.y - d / 2f)
            drawArc(color, 0f, 100f, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color, 180f, 100f, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        }
        rotate(rotation2, c) {
            val d = r * 1.25f
            val topLeft = Offset(c.x - d / 2f, c.y - d / 2f)
            drawArc(MayaColors.Purple, 30f, 70f, false, topLeft, Size(d, d), style = Stroke(stroke * 0.7f, cap = StrokeCap.Round))
            drawArc(MayaColors.Purple, 210f, 70f, false, topLeft, Size(d, d), style = Stroke(stroke * 0.7f, cap = StrokeCap.Round))
        }
    }
}

/**
 * Bar waveform. While LISTENING the amplitude follows the real microphone level from the recognizer. While SPEAKING it
 * is a generic animation (Android gives no amplitude for MediaPlayer output without extra permissions).
 */
@Composable
fun Waveform(state: VoiceState, level: Float, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "phase"
    )
    val target = when (state) {
        VoiceState.LISTENING -> 0.10f + level * 0.90f
        VoiceState.SPEAKING -> 0.55f
        VoiceState.THINKING, VoiceState.PROCESSING -> 0.25f
        VoiceState.IDLE -> 0.04f
        VoiceState.ERROR -> 0.02f
    }
    val amplitude by animateFloatAsState(target, tween(150), label = "amp")
    val color = stateColor(state)

    Canvas(modifier) {
        val bars = 32
        val gap = size.width / bars
        val barWidth = gap * 0.5f
        for (i in 0 until bars) {
            val wave = (sin(phase + i * 0.45f) + 1f) / 2f
            val h = size.height * (0.06f + amplitude * (0.2f + 0.8f * wave)).coerceIn(0.04f, 1f)
            val x = i * gap + gap / 2f
            drawLine(
                color = color.copy(alpha = 0.55f + 0.45f * wave),
                start = Offset(x, center.y - h / 2f),
                end = Offset(x, center.y + h / 2f),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
