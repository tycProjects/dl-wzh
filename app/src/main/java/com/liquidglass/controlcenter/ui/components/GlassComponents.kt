package com.liquidglass.controlcenter.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.controlcenter.data.GlassSettings
import com.liquidglass.controlcenter.data.ShadeStyle
import com.liquidglass.controlcenter.ui.theme.liquidGlass

object M3EColors {
    val SurfaceContainer = Color(0xFF1B2130)
    val SurfaceContainerHigh = Color(0xFF252D40)
    val SurfaceOutline = Color(0xFF39445C)
    val OnSurface = Color(0xFFE6ECFA)
    val OnSurfaceVariant = Color(0xFFB3C0DC)
    val PrimaryContainer = Color(0xFF1D4ED8)
}

fun Modifier.shadeSurface(
    shape: Shape,
    settings: GlassSettings,
    activeGlow: Color? = null
): Modifier {
    return if (settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE) {
        val bg = activeGlow ?: M3EColors.SurfaceContainer
        this
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, M3EColors.SurfaceOutline.copy(alpha = 0.6f), shape)
    } else {
        this.liquidGlass(
            shape = shape,
            opacity = settings.glassOpacity,
            specularHighlight = settings.specularHighlight,
            activeGlow = activeGlow,
            refractionStrength = settings.refractionStrength
        )
    }
}

@Composable
fun GlassTileButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    settings: GlassSettings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subLabel: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tile_scale"
    )
    val isM3E = settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE
    val m3eCorner by animateDpAsState(
        targetValue = if (isActive) 16.dp else 29.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "m3e_morph"
    )
    val tileShape: Shape = if (isM3E) RoundedCornerShape(m3eCorner) else CircleShape
    val m3eBg by animateColorAsState(
        targetValue = if (isActive) activeColor else M3EColors.SurfaceContainerHigh,
        label = "m3e_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) Color.White else Color.White.copy(alpha = 0.88f),
        label = "tile_tint"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.scale(scale)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(58.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(tileShape)
                            .background(m3eBg, tileShape)
                    } else {
                        Modifier.liquidGlass(
                            shape = tileShape,
                            opacity = settings.glassOpacity,
                            specularHighlight = settings.specularHighlight,
                            activeGlow = if (isActive) activeColor else null,
                            refractionStrength = settings.refractionStrength
                        )
                    }
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    if (settings.hapticFeedback) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onClick()
                }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(25.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = if (isM3E) M3EColors.OnSurface else Color.White.copy(alpha = 0.90f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subLabel.isNullOrBlank()) {
            Text(
                text = subLabel,
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    icon: ImageVector,
    label: String,
    settings: GlassSettings,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White,
    onIconClick: (() -> Unit)? = null
) {
    val isM3E = settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE
    val animatedFraction by animateFloatAsState(
        targetValue = value.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "slider_fill"
    )
    var heightPx by remember { mutableStateOf(1f) }
    val shape = RoundedCornerShape(if (isM3E) 32.dp else 26.dp)

    Box(
        modifier = modifier
            .height(148.dp)
            .shadeSurface(shape = shape, settings = settings)
            .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = 1f - (offset.y / heightPx).coerceIn(0f, 1f)
                    onValueChange(fraction)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val fraction = 1f - (change.position.y / heightPx).coerceIn(0f, 1f)
                    onValueChange(fraction)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(animatedFraction)
                .background(
                    color = accentColor.copy(alpha = if (isM3E) 0.95f else 0.88f)
                )
        ) {
            if (isM3E) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .width(24.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0F172A).copy(alpha = 0.45f))
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${(animatedFraction * 100).toInt()}%",
                color = if (animatedFraction > 0.78f) Color(0xFF111827) else Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .then(
                        if (onIconClick != null) Modifier.clickable { onIconClick() } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (animatedFraction > 0.22f) Color(0xFF111827) else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun GlassModeSwitcher(
    isControlCenter: Boolean,
    onSelectControlCenter: () -> Unit,
    onSelectNotifications: () -> Unit,
    settings: GlassSettings,
    modifier: Modifier = Modifier
) {
    val isM3E = settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE
    Row(
        modifier = modifier
            .shadeSurface(shape = CircleShape, settings = settings)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ModePillItem(
            text = "Control",
            selected = isControlCenter,
            isM3E = isM3E,
            onClick = onSelectControlCenter
        )
        ModePillItem(
            text = "Notifications",
            selected = !isControlCenter,
            isM3E = isM3E,
            onClick = onSelectNotifications
        )
    }
}

@Composable
private fun ModePillItem(
    text: String,
    selected: Boolean,
    isM3E: Boolean,
    onClick: () -> Unit
) {
    val selectedBg = if (isM3E) M3EColors.PrimaryContainer else Color.White.copy(alpha = 0.28f)
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = if (selected) 1f else 0.72f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
