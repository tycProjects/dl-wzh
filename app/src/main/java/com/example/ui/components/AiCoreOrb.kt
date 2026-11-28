package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiCoreStatus
import com.example.ui.theme.LocalJarvisColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AiCoreOrb(
    status: AiCoreStatus,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 224.dp,
) {
    val jarvisColors = LocalJarvisColors.current

    val targetCoreColor = when (status) {
        AiCoreStatus.IDLE -> jarvisColors.electricAccent
        AiCoreStatus.LISTENING -> jarvisColors.onlineGreen
        AiCoreStatus.THINKING -> jarvisColors.orbitalAmber
        AiCoreStatus.EXECUTING -> jarvisColors.secondaryGlow
        AiCoreStatus.STOPPED -> jarvisColors.emergencyRed
    }
    val coreColor by animateColorAsState(
        targetValue = targetCoreColor,
        animationSpec = tween(durationMillis = 300),
        label = "coreColor",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvisOrbTransition")
    val spinDuration = when (status) {
        AiCoreStatus.IDLE -> 16000
        AiCoreStatus.LISTENING -> 9000
        AiCoreStatus.THINKING -> 4200
        AiCoreStatus.EXECUTING -> 2800
        AiCoreStatus.STOPPED -> 24000
    }

    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = spinDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbRotation",
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (status == AiCoreStatus.LISTENING || status == AiCoreStatus.EXECUTING) 750 else 1800,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbPulse",
    )

    val effectiveRotation = if (animationsEnabled && status != AiCoreStatus.STOPPED) rotation else 0f
    val effectivePulse = if (animationsEnabled && status != AiCoreStatus.STOPPED) pulse else 1f
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = coreColor),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "JARVIS AI Core Orb, status ${status.label}. Tap to trigger voice command."
            }
            .testTag("ai_core_orb"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.47f

            // Outer ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.34f * effectivePulse),
                        coreColor.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxR * 1.05f,
                ),
                radius = maxR * 1.05f,
                center = center,
            )

            // Outer HUD dashed calibration ring
            rotate(degrees = effectiveRotation, pivot = center) {
                val rOuter = maxR * 0.94f
                for (i in 0 until 12) {
                    val startAngle = i * 30f + 4f
                    drawArc(
                        color = coreColor.copy(alpha = if (i % 3 == 0) 0.9f else 0.38f),
                        startAngle = startAngle,
                        sweepAngle = 20f,
                        useCenter = false,
                        topLeft = Offset(center.x - rOuter, center.y - rOuter),
                        size = Size(rOuter * 2f, rOuter * 2f),
                        style = Stroke(width = if (i % 3 == 0) 3.dp.toPx() else 1.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }

            // Counter-rotating amber/cyan orbital arcs
            rotate(degrees = -effectiveRotation * 1.4f, pivot = center) {
                val rMid = maxR * 0.80f
                drawArc(
                    color = jarvisColors.orbitalAmber.copy(alpha = if (status == AiCoreStatus.STOPPED) 0.25f else 0.78f),
                    startAngle = 15f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(center.x - rMid, center.y - rMid),
                    size = Size(rMid * 2f, rMid * 2f),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = coreColor.copy(alpha = 0.85f),
                    startAngle = 195f,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(center.x - rMid, center.y - rMid),
                    size = Size(rMid * 2f, rMid * 2f),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )

                // Orbital satellite nodes
                val nodeAngleRad = (15.0 * PI / 180.0)
                val nx = center.x + (rMid * cos(nodeAngleRad)).toFloat()
                val ny = center.y + (rMid * sin(nodeAngleRad)).toFloat()
                drawCircle(
                    color = jarvisColors.orbitalAmber,
                    radius = 3.5.dp.toPx(),
                    center = Offset(nx, ny),
                )
            }

            // Inner glowing plasma sphere
            val rInner = maxR * 0.64f * (0.96f + (effectivePulse - 1f) * 0.25f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.42f),
                        jarvisColors.glassSurfaceElevated,
                        jarvisColors.backgroundStart.copy(alpha = 0.92f),
                    ),
                    center = center,
                    radius = rInner,
                ),
                radius = rInner,
                center = center,
            )

            drawCircle(
                color = coreColor.copy(alpha = 0.92f),
                radius = rInner,
                center = center,
                style = Stroke(width = 2.2.dp.toPx()),
            )

            // Reactive waveform ticks around inner ring when LISTENING / EXECUTING
            if (status == AiCoreStatus.LISTENING || status == AiCoreStatus.EXECUTING) {
                val barCount = 24
                for (i in 0 until barCount) {
                    val angleDeg = i * (360f / barCount) + effectiveRotation * 0.5f
                    val angleRad = angleDeg * (PI / 180.0)
                    val wave = ((sin((i * 1.3) + (effectivePulse * 8.0)) + 1.0) * 0.5).toFloat()
                    val len = (4f + wave * 9f).dp.toPx()
                    val startR = rInner + 2.dp.toPx()
                    val endR = startR + len
                    drawLine(
                        color = coreColor.copy(alpha = 0.85f),
                        start = Offset(
                            center.x + (startR * cos(angleRad)).toFloat(),
                            center.y + (startR * sin(angleRad)).toFloat(),
                        ),
                        end = Offset(
                            center.x + (endR * cos(angleRad)).toFloat(),
                            center.y + (endR * sin(angleRad)).toFloat(),
                        ),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "JARVIS",
                style = MaterialTheme.typography.headlineSmall,
                color = jarvisColors.textPrimary,
            )
            Text(
                text = "AI CORE",
                style = MaterialTheme.typography.labelMedium,
                color = coreColor,
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = jarvisColors.textSecondary,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("ai_core_orb_status_text"),
            )
        }
    }
}
