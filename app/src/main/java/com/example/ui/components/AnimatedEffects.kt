package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenGlow
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletAccent
import com.example.ui.theme.WarningAmber

/**
 * Drifting multi-color aurora radial glow behind dark obsidian / light surfaces,
 * giving the interface a living modern AI web-app atmosphere without sacrificing legibility.
 */
@Composable
fun AuroraAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val extra = LocalIqEditColors.current
    val transition = rememberInfiniteTransition(label = "aurora_ambient")

    val driftA by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftA"
    )
    val driftB by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftB"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auroraPulse"
    )

    val emeraldAlpha = if (extra.isDark) 0.14f else 0.08f
    val cyanAlpha = if (extra.isDark) 0.10f else 0.06f
    val violetAlpha = if (extra.isDark) 0.08f else 0.05f

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val orb1Center = Offset(
                x = w * (0.18f + 0.18f * driftA),
                y = h * (0.12f + 0.10f * driftB)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(PrimaryGreen.copy(alpha = emeraldAlpha), Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.65f * pulse
                ),
                center = orb1Center,
                radius = w * 0.65f * pulse
            )

            val orb2Center = Offset(
                x = w * (0.85f - 0.20f * driftB),
                y = h * (0.42f + 0.15f * driftA)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(CyanGlow.copy(alpha = cyanAlpha), Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.58f
                ),
                center = orb2Center,
                radius = w * 0.58f
            )

            val orb3Center = Offset(
                x = w * (0.30f + 0.25f * driftB),
                y = h * (0.86f - 0.12f * driftA)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(VioletAccent.copy(alpha = violetAlpha), Color.Transparent),
                    center = orb3Center,
                    radius = w * 0.60f
                ),
                center = orb3Center,
                radius = w * 0.60f
            )
        }
        content()
    }
}

/**
 * Container with a smoothly rotating colorful neon gradient border (Emerald -> Cyan -> Violet -> Mint).
 */
@Composable
fun AnimatedGradientBorderBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderWidth: Dp = 1.6.dp,
    containerColor: Color? = null,
    colors: List<Color> = listOf(
        PrimaryGreen,
        CyanGlow,
        VioletAccent,
        PrimaryGreenGlow,
        PrimaryGreen
    ),
    durationMillis: Int = 4600,
    content: @Composable BoxScope.() -> Unit
) {
    val extra = LocalIqEditColors.current
    val transition = rememberInfiniteTransition(label = "gradient_border")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "border_rotation"
    )
    val bgColor = containerColor ?: extra.cardElevated

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .drawBehind {
                val strokePx = borderWidth.toPx()
                val radiusPx = cornerRadius.toPx()
                rotate(degrees = angle, pivot = center) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(colors = colors, center = center),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .padding(borderWidth),
        content = content
    )
}

/**
 * Breathing, glowing status orb ("জ্বলে নিভে" beacon) for live AI connection or active generation.
 */
@Composable
fun PulsingStatusOrb(
    color: Color = PrimaryGreen,
    size: Dp = 9.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "status_orb")
    val haloScale by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val haloAlpha by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )

    Box(
        modifier = modifier.size(size * 2.1f),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(haloScale)
                .clip(CircleShape)
                .background(color.copy(alpha = haloAlpha))
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Colorful dancing neural waveform equalizer shown while IQ Edit is thinking or streaming.
 */
@Composable
fun NeuralWaveformIndicator(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "neural_wave")
    val barColors = remember {
        listOf(PrimaryGreen, CyanGlow, VioletAccent, WarningAmber, PrimaryGreenGlow)
    }
    val phases = List(5) { idx ->
        val phase by transition.animateFloat(
            initialValue = 0.28f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 480 + idx * 90,
                    delayMillis = idx * 70,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_$idx"
        )
        phase
    }

    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        phases.forEachIndexed { idx, fraction ->
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height((5f + 13f * fraction).dp)
                    .clip(CircleShape)
                    .background(barColors[idx])
            )
        }
    }
}

/**
 * Swirling multi-color orbital energy spinner for Image Studio & AI processing.
 */
@Composable
fun OrbitalEnergySpinner(
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "orbital_spinner")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_angle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_angle"
    )
    val coreScale by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_scale"
    )

    Canvas(modifier = modifier.size(size)) {
        val strokeOuter = Stroke(width = this.size.width * 0.08f)
        val strokeInner = Stroke(width = this.size.width * 0.06f)

        rotate(outerAngle) {
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(PrimaryGreen, CyanGlow, VioletAccent, Color.Transparent)
                ),
                startAngle = 0f,
                sweepAngle = 290f,
                useCenter = false,
                style = strokeOuter
            )
        }

        val inset = this.size.width * 0.18f
        rotate(innerAngle) {
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(RoseAccent, WarningAmber, PrimaryGreenGlow, Color.Transparent)
                ),
                startAngle = 45f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(
                    this.size.width - inset * 2,
                    this.size.height - inset * 2
                ),
                style = strokeInner
            )
        }

        drawCircle(
            brush = Brush.radialGradient(
                listOf(PrimaryGreenGlow, PrimaryGreen.copy(alpha = 0.25f), Color.Transparent)
            ),
            radius = (this.size.width * 0.22f) * coreScale,
            center = center
        )
    }
}

/**
 * Helper spring scale animation for tactile interactive cards.
 */
@Composable
fun rememberSpringPressScale(interactionSource: MutableInteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "spring_press"
    )
    return scale
}

val ColorfulToolGradients: List<List<Color>> = listOf(
    listOf(PrimaryGreen, TealAccent),
    listOf(CyanGlow, IndigoAccent),
    listOf(VioletAccent, RoseAccent),
    listOf(WarningAmber, RoseAccent),
    listOf(TealAccent, PrimaryGreenGlow),
    listOf(IndigoAccent, CyanGlow),
    listOf(PrimaryGreenGlow, WarningAmber),
    listOf(RoseAccent, VioletAccent)
)
