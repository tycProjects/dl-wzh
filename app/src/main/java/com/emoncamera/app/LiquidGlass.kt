package com.emoncamera.app

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Efek "liquid glass": lapisan kaca tembus pandang + kilau specular di atas,
 * pantulan cahaya biru di bawah, dan tepi (rim light) bergradasi seperti kaca cair.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(50),
    strength: Float = 1f
): Modifier = this
    .shadow(
        14.dp, shape, clip = false,
        ambientColor = Color.Black.copy(0.35f), spotColor = Color.Black.copy(0.35f)
    )
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(0.30f * strength),
                Color.White.copy(0.07f * strength),
                Color.White.copy(0.16f * strength)
            )
        )
    )
    .drawBehind {
        // kilau specular kiri-atas
        drawRect(
            Brush.radialGradient(
                listOf(Color.White.copy(0.38f * strength), Color.Transparent),
                center = Offset(size.width * 0.22f, 0f),
                radius = size.maxDimension * 0.7f
            )
        )
        // pantulan cahaya kanan-bawah
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFF9FD8FF).copy(0.22f * strength), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height),
                radius = size.maxDimension * 0.6f
            )
        )
    }
    .border(
        1.1.dp,
        Brush.linearGradient(
            listOf(
                Color.White.copy(0.9f), Color.White.copy(0.08f),
                Color.White.copy(0.35f), Color.White.copy(0.75f)
            )
        ),
        shape
    )

@Composable
fun GlassButton(
    size: Dp = 46.dp,
    active: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(size)
            .liquidGlass(CircleShape, if (active) 1.9f else 1f)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}
