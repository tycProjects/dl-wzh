package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CrosshairConfig
import com.example.model.CrosshairStyle
import com.example.overlay.CrosshairRenderer
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CrimsonPulse
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NeonCyan
import java.io.File

@Composable
fun TacticalPreviewStage(
    config: CrosshairConfig,
    customBitmap: Bitmap?,
    onTogglePreview: () -> Unit,
    onCycleNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val pulseTransition = rememberInfiniteTransition(label = "reticle_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val effectivePulse = if (config.pulseAnimation) pulseScale else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_tactical_arena_1797164447637),
            contentDescription = stringResource(id = R.string.cd_tactical_arena),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle vignette so reticle pops clearly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x88090C12)),
                        radius = 520f
                    )
                )
        )

        // Center Crosshair Canvas
        if (config.isCrosshairVisible) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                CrosshairRenderer.drawCrosshair(
                    canvas = drawContext.canvas.nativeCanvas,
                    centerX = size.width / 2f + config.offsetX,
                    centerY = size.height / 2f + config.offsetY,
                    density = density,
                    config = config,
                    customBitmap = customBitmap,
                    pulseScale = effectivePulse
                )
            }
        }

        // Top-left live HUD status badge
        Surface(
            color = Color(0xCC0D121D),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .border(1.dp, BorderSubtle, RoundedCornerShape(999.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (config.isServiceRunning) NeonCyan else CrimsonPulse)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (config.isServiceRunning) "กำลังลอยทับหน้าจอ" else "โหมดจำลองในแอป",
                    style = MaterialTheme.typography.labelSmall,
                    color = IceWhite
                )
            }
        }

        // Simulated In-Game Floating Toggle Pill (interactive right in preview!)
        val accentColor = Color(config.colorArgb)
        Surface(
            color = Color(0xE60F1521),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .border(
                    width = 1.5.dp,
                    color = if (config.isCrosshairVisible) accentColor else CrimsonPulse,
                    shape = RoundedCornerShape(999.dp)
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .testTag("preview_toggle_button")
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onTogglePreview() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GpsFixed,
                        contentDescription = stringResource(id = R.string.notification_action_toggle),
                        tint = if (config.isCrosshairVisible) accentColor else MutedSteel,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (config.isCrosshairVisible) {
                            if (config.sequence.size > 1) "${config.sequenceIndex + 1}/${config.sequence.size}" else "ON"
                        } else "OFF",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (config.isCrosshairVisible) accentColor else CrimsonPulse
                    )
                }

                if (config.sequence.size > 1) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .testTag("preview_next_button")
                            .clip(CircleShape)
                            .background(ElevatedSurface)
                            .clickable { onCycleNext() }
                            .padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(id = R.string.notification_action_next),
                            tint = IceWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Bottom-right active style label
        Surface(
            color = Color(0xCC0D121D),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        ) {
            val activeLabel = if (config.activeStyle == CrosshairStyle.CUSTOM_IMAGE) {
                config.customItems.find { it.id == config.activeCustomId }?.name ?: config.activeStyle.displayName
            } else {
                config.activeStyle.displayName
            }
            Text(
                text = activeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = IceWhite,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun MiniCrosshairCanvas(
    style: CrosshairStyle,
    colorArgb: Long,
    customItemPath: String? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val customBitmap = remember(customItemPath) {
        if (customItemPath != null && File(customItemPath).exists()) {
            BitmapFactory.decodeFile(customItemPath)
        } else null
    }
    val miniConfig = remember(style, colorArgb) {
        CrosshairConfig(
            activeStyle = style,
            colorArgb = colorArgb,
            sizeDp = 28f,
            thicknessDp = 2.2f,
            gapDp = 4.5f,
            showGlow = true,
            showOutline = true,
            showCenterDot = true
        )
    }

    Canvas(modifier = modifier) {
        CrosshairRenderer.drawCrosshair(
            canvas = drawContext.canvas.nativeCanvas,
            centerX = size.width / 2f,
            centerY = size.height / 2f,
            density = density,
            config = miniConfig,
            customBitmap = customBitmap,
            pulseScale = 1f
        )
    }
}

@Composable
fun CheckerboardBackground(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.background(CarbonSurface)) {
        val cell = 12.dp.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        val dark = Color(0xFF1A202C)
        val light = Color(0xFF283142)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) dark else light,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell)
                )
            }
        }
    }
}
