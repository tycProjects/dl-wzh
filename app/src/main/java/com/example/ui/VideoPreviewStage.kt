package com.example.ui

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.model.OverlayItem
import com.example.model.VideoProject
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletPulse
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewStage(
    project: VideoProject,
    player: Player?,
    isPlaying: Boolean,
    currentPositionMs: Long,
    canUndo: Boolean,
    canRedo: Boolean,
    selectedOverlayId: String?,
    onTogglePlayPause: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddVideoClick: () -> Unit,
    onSelectOverlay: (String) -> Unit,
    onDragOverlay: (overlayId: String, centerX: Float, centerY: Float, commit: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFullscreen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
            val targetRatio = project.aspectRatio.aspectFloat
            val frameModifier = if (targetRatio > containerRatio) {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(targetRatio)
            } else {
                Modifier
                    .height(maxHeight)
                    .aspectRatio(targetRatio)
            }

            var stageSize by remember { mutableStateOf(IntSize.Zero) }

            Box(
                modifier = frameModifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                    .onSizeChanged { stageSize = it }
            ) {
                if (project.clips.isEmpty()) {
                    EmptyVideoCanvas(onAddVideoClick = onAddVideoClick)
                } else {
                    if (player != null && !showFullscreen) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    this.player = player
                                }
                            },
                            update = { view ->
                                if (view.player !== player) {
                                    view.player = player
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    val visibleOverlays = project.overlays.filter {
                        currentPositionMs in it.startTimeMs..it.endTimeMs
                    }
                    visibleOverlays.forEach { overlay ->
                        val isSelected = overlay.id == selectedOverlayId
                        if (stageSize.width > 0 && stageSize.height > 0) {
                            OverlayDragHandle(
                                overlay = overlay,
                                isSelected = isSelected,
                                stageSize = stageSize,
                                onSelect = { onSelectOverlay(overlay.id) },
                                onDrag = { nx, ny, commit ->
                                    onDragOverlay(overlay.id, nx, ny, commit)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Studio Transport Bar matching mockup: Timecode | Play/Pause | Undo, Redo, Fullscreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSurface)
                .border(0.5.dp, ObsidianBorder)
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatTimecode(currentPositionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonEmerald
                )
                Text(
                    text = " / ${formatTimecode(project.totalDurationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                enabled = project.clips.isNotEmpty(),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("preview_play_pause_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (project.clips.isNotEmpty()) NeonEmerald else ObsidianSurfaceHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "বিরতি" else "চালান",
                        tint = if (project.clips.isNotEmpty()) Color(0xFF04140B) else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) Color.White else TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) Color.White else TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = { showFullscreen = true },
                    enabled = project.clips.isNotEmpty(),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("fullscreen_preview_button")
                ) {
                    Icon(
                        Icons.Default.Fullscreen,
                        contentDescription = "ফুলস্ক্রিন",
                        tint = if (project.clips.isNotEmpty()) Color.White else TextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    if (showFullscreen && player != null) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            this.player = player
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                IconButton(
                    onClick = { showFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = Color.White)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(24.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xB3070A08))
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "${formatTimecode(currentPositionMs)} / ${formatTimecode(project.totalDurationMs)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                    IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(48.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(NeonEmerald),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "বিরতি" else "চালান",
                                tint = Color(0xFF04140B)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVideoCanvas(onAddVideoClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.AddPhotoAlternate,
            contentDescription = null,
            tint = NeonEmerald,
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "প্রজেক্টে ভিডিও বা ছবি যোগ করুন",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "একাধিক ভিডিও, ছবি, অডিও ও ওভারলে একসাথে এডিট করুন",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onAddVideoClick,
            modifier = Modifier
                .height(48.dp)
                .testTag("canvas_add_video_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B))
        ) {
            Text("ভিডিও / ছবি বেছে নিন")
        }
    }
}

@Composable
private fun OverlayDragHandle(
    overlay: OverlayItem,
    isSelected: Boolean,
    stageSize: IntSize,
    onSelect: () -> Unit,
    onDrag: (Float, Float, Boolean) -> Unit
) {
    val touchSizeDp = 48.dp
    val halfSizePx = with(LocalDensity.current) { (touchSizeDp / 2).toPx() }
    var localX by remember(overlay.id, overlay.centerX) { mutableStateOf(overlay.centerX) }
    var localY by remember(overlay.id, overlay.centerY) { mutableStateOf(overlay.centerY) }

    val px = (localX * stageSize.width - halfSizePx).roundToInt()
    val py = (localY * stageSize.height - halfSizePx).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset(px, py) }
            .size(touchSizeDp)
            .clickable { onSelect() }
            .pointerInput(overlay.id, stageSize) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDragEnd = { onDrag(localX, localY, true) },
                    onDragCancel = { onDrag(localX, localY, true) }
                ) { change, dragAmount ->
                    change.consume()
                    localX = (localX + dragAmount.x / stageSize.width.toFloat()).coerceIn(0.05f, 0.95f)
                    localY = (localY + dragAmount.y / stageSize.height.toFloat()).coerceIn(0.05f, 0.95f)
                    onDrag(localX, localY, false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (isSelected) VioletPulse.copy(alpha = 0.85f)
                    else Color.Black.copy(alpha = 0.45f)
                )
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) Color.White else VioletPulse.copy(alpha = 0.75f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.OpenWith,
                contentDescription = "ওভারলে সরান",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
