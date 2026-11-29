package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VioletAccent

@Composable
fun IqEditBadgeLogo(
    size: Dp = 40.dp,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val cornerRadius = size * 0.28f
    val transition = rememberInfiniteTransition(label = "iq_logo_anim")

    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_ring_spin"
    )
    val sparkScale by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_spark_pulse"
    )
    val nodeAlpha by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_node_glow"
    )

    val effectiveAngle = if (animated) sweepAngle else 0f
    val effectiveSparkScale = if (animated) sparkScale else 1f
    val effectiveNodeAlpha = if (animated) nodeAlpha else 1f

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0E1B14), PureBlack)
                )
            )
            .drawBehind {
                val strokePx = 1.4.dp.toPx()
                val radiusPx = cornerRadius.toPx()
                rotate(degrees = effectiveAngle, pivot = center) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                PrimaryGreen,
                                CyanGlow,
                                VioletAccent,
                                PrimaryGreenGlow,
                                PrimaryGreen
                            ),
                            center = center
                        ),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .semantics { contentDescription = "IQ Edit logo" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(width = w * 0.115f, cap = StrokeCap.Round, join = StrokeJoin.Round)

            // Stylized 'I' vertical pillar on left
            val iX = w * 0.22f
            drawLine(
                color = PureWhite,
                start = Offset(iX, h * 0.24f),
                end = Offset(iX, h * 0.78f),
                strokeWidth = w * 0.125f,
                cap = StrokeCap.Round
            )
            // Breathing emerald-cyan neural node atop 'I'
            drawCircle(
                color = PrimaryGreen.copy(alpha = effectiveNodeAlpha * 0.45f),
                radius = w * 0.12f * effectiveSparkScale,
                center = Offset(iX, h * 0.11f)
            )
            drawCircle(
                color = CyanGlow.copy(alpha = effectiveNodeAlpha),
                radius = w * 0.075f,
                center = Offset(iX, h * 0.11f)
            )

            // Stylized 'Q' geometric ring on right
            val qRadius = w * 0.24f
            val qCenter = Offset(w * 0.63f, h * 0.51f)
            drawCircle(
                color = PureWhite,
                radius = qRadius,
                center = qCenter,
                style = stroke
            )
            // Q diagonal tail fused into glowing emerald spark vector
            drawLine(
                brush = Brush.linearGradient(listOf(PrimaryGreen, CyanGlow)),
                start = Offset(qCenter.x + qRadius * 0.35f, qCenter.y + qRadius * 0.35f),
                end = Offset(w * 0.93f, h * 0.86f),
                strokeWidth = w * 0.12f,
                cap = StrokeCap.Round
            )

            // Twinkling four-point AI spark diamond inside upper right
            val sparkCenter = Offset(w * 0.87f, h * 0.18f)
            val sR = w * 0.13f * effectiveSparkScale
            val sparkPath = Path().apply {
                moveTo(sparkCenter.x, sparkCenter.y - sR)
                quadraticTo(sparkCenter.x, sparkCenter.y, sparkCenter.x + sR, sparkCenter.y)
                quadraticTo(sparkCenter.x, sparkCenter.y, sparkCenter.x, sparkCenter.y + sR)
                quadraticTo(sparkCenter.x, sparkCenter.y, sparkCenter.x - sR, sparkCenter.y)
                quadraticTo(sparkCenter.x, sparkCenter.y, sparkCenter.x, sparkCenter.y - sR)
                close()
            }
            drawPath(path = sparkPath, color = PrimaryGreenGlow.copy(alpha = effectiveNodeAlpha))
        }
    }
}

@Composable
fun IqEditBrandHeader(
    modifier: Modifier = Modifier,
    showTagline: Boolean = true
) {
    val extra = LocalIqEditColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        IqEditBadgeLogo(size = 42.dp, animated = true)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "IQ ",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = PrimaryGreen,
                        letterSpacing = 0.2.sp
                    )
                )
                Text(
                    text = "Edit",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(PrimaryGreen.copy(alpha = 0.22f), CyanGlow.copy(alpha = 0.20f))
                            )
                        )
                        .border(0.8.dp, PrimaryGreen.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "AI",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = PrimaryGreen,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            if (showTagline) {
                Text(
                    text = "Think Smarter. Create Better.",
                    style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                )
            }
        }
    }
}
