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
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.model.CanvasBackgroundMode
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.VideoProject
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.VioletPulse
import kotlin.math.atan2
import kotlin.math.hypot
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
    onTransformOverlay: (overlayId: String, centerX: Float, centerY: Float, scale: Float, rotation: Float, commit: Boolean) -> Unit,
    onToggleOverlayFlipH: (String) -> Unit,
    onToggleOverlayFlipV: (String) -> Unit,
    onDeleteOverlay: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var showFullscreen by remember { mutableStateOf(false) }

    val stageBgBrush = when (project.canvasBgMode) {
        CanvasBackgroundMode.BLACK -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
        CanvasBackgroundMode.SOLID -> Brush.verticalGradient(listOf(Color(project.canvasBgColorArgb), Color(project.canvasBgColorArgb)))
        CanvasBackgroundMode.GRADIENT -> Brush.verticalGradient(listOf(Color(project.canvasBgColorArgb), Color(project.canvasBgSecondaryArgb)))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.background)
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
                    .background(stageBgBrush)
                    .border(1.dp, cs.outline, RoundedCornerShape(14.dp))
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
                                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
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
                            OverlayInteractiveBox(
                                overlay = overlay,
                                isSelected = isSelected,
                                stageSize = stageSize,
                                onSelect = { onSelectOverlay(overlay.id) },
                                onTransform = { nx, ny, nScale, nRot, commit ->
                                    onTransformOverlay(overlay.id, nx, ny, nScale, nRot, commit)
                                },
                                onFlipH = { onToggleOverlayFlipH(overlay.id) },
                                onFlipV = { onToggleOverlayFlipV(overlay.id) },
                                onDelete = { onDeleteOverlay(overlay.id) }
                            )
                        }
                    }
                }
            }
        }

        // Studio Transport Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surface)
                .border(0.5.dp, cs.outline)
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
                    color = cs.onSurfaceVariant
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
                        .background(if (project.clips.isNotEmpty()) NeonEmerald else cs.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "বিরতি" else "চালান",
                        tint = if (project.clips.isNotEmpty()) Color(0xFF04140B) else cs.onSurfaceVariant,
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
                        tint = if (canUndo) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f),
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
                        tint = if (canRedo) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f),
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
                        tint = if (project.clips.isNotEmpty()) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f),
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
            color = Color(0xFFA7B3AC)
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
            Text("ভিডিও / ছবি বেছে নিন", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
    }
}

@Composable
private fun OverlayInteractiveBox(
    overlay: OverlayItem,
    isSelected: Boolean,
    stageSize: IntSize,
    onSelect: () -> Unit,
    onTransform: (centerX: Float, centerY: Float, scale: Float, rotation: Float, commit: Boolean) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onDelete: () -> Unit
) {
    val density = LocalDensity.current
    var localX by remember(overlay.id, overlay.centerX) { mutableFloatStateOf(overlay.centerX) }
    var localY by remember(overlay.id, overlay.centerY) { mutableFloatStateOf(overlay.centerY) }
    var localScale by remember(overlay.id, overlay.scale) { mutableFloatStateOf(overlay.scale) }
    var localRotation by remember(overlay.id, overlay.rotationDegrees) { mutableFloatStateOf(overlay.rotationDegrees) }

    if (!isSelected) {
        val touchSizeDp = 42.dp
        val halfPx = with(density) { (touchSizeDp / 2).toPx() }
        val px = (localX * stageSize.width - halfPx).roundToInt()
        val py = (localY * stageSize.height - halfPx).roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(px, py) }
                .size(touchSizeDp)
                .clickable { onSelect() }
                .pointerInput(overlay.id, stageSize) {
                    detectDragGestures(
                        onDragStart = { onSelect() },
                        onDragEnd = { onTransform(localX, localY, localScale, localRotation, true) },
                        onDragCancel = { onTransform(localX, localY, localScale, localRotation, true) }
                    ) { change, drag ->
                        change.consume()
                        localX = (localX + drag.x / stageSize.width.toFloat()).coerceIn(0.05f, 0.95f)
                        localY = (localY + drag.y / stageSize.height.toFloat()).coerceIn(0.05f, 0.95f)
                        onTransform(localX, localY, localScale, localRotation, false)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, VioletPulse.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.OpenWith, contentDescription = "ওভারলে নির্বাচন", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        return
    }

    // Selected CapCut-style bounding box with Corner Resize/Rotate Arrow, Flip H, Flip V, and Delete
    val baseW = when (overlay.type) {
        OverlayType.TEXT -> 128f
        OverlayType.IMAGE -> 108f
        OverlayType.STICKER -> 96f
    }
    val baseH = when (overlay.type) {
        OverlayType.TEXT -> 54f
        OverlayType.IMAGE -> 108f
        OverlayType.STICKER -> 96f
    }
    val boxW = (baseW * localScale).coerceIn(76f, 240f).dp
    val boxH = (baseH * localScale).coerceIn(48f, 240f).dp
    val boxWPx = with(density) { boxW.toPx() }
    val boxHPx = with(density) { boxH.toPx() }
    val leftPx = (localX * stageSize.width - boxWPx / 2f).roundToInt()
    val topPx = (localY * stageSize.height - boxHPx / 2f).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx, topPx) }
            .size(boxW, boxH)
            .border(1.5.dp, NeonEmerald, RoundedCornerShape(8.dp))
            .pointerInput(overlay.id, stageSize) {
                detectDragGestures(
                    onDragEnd = { onTransform(localX, localY, localScale, localRotation, true) },
                    onDragCancel = { onTransform(localX, localY, localScale, localRotation, true) }
                ) { change, drag ->
                    change.consume()
                    localX = (localX + drag.x / stageSize.width.toFloat()).coerceIn(0.05f, 0.95f)
                    localY = (localY + drag.y / stageSize.height.toFloat()).coerceIn(0.05f, 0.95f)
                    onTransform(localX, localY, localScale, localRotation, false)
                }
            }
    ) {
        // Top-Left: Delete (x)
        OverlayCornerIcon(
            icon = Icons.Default.Close,
            bgColor = ErrorRed,
            desc = "মুছুন",
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset((-10).dp, (-10).dp)
                .testTag("overlay_box_delete"),
            onClick = onDelete
        )

        // Top-Right: Flip Horizontal
        OverlayCornerIcon(
            icon = Icons.Default.Flip,
            bgColor = VioletPulse,
            desc = "ফ্লিপ H",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(10.dp, (-10).dp)
                .testTag("overlay_box_flip_h"),
            onClick = onFlipH
        )

        // Bottom-Left: Flip Vertical
        OverlayCornerIcon(
            icon = Icons.Default.SwapVert,
            bgColor = Color(0xFF0EA5E9),
            desc = "ফ্লিপ V",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset((-10).dp, 10.dp)
                .testTag("overlay_box_flip_v"),
            onClick = onFlipV
        )

        // Bottom-Right: Drag Arrow to Scale + Rotate smoothly
        var pointerRelX by remember { mutableFloatStateOf(boxWPx / 2f) }
        var pointerRelY by remember { mutableFloatStateOf(boxHPx / 2f) }
        var startDist by remember { mutableFloatStateOf(1f) }
        var startScale by remember { mutableFloatStateOf(localScale) }
        var startAngle by remember { mutableFloatStateOf(0f) }
        var startRot by remember { mutableFloatStateOf(localRotation) }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(10.dp, 10.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(NeonEmerald)
                .border(1.5.dp, Color.White, CircleShape)
                .pointerInput(overlay.id, stageSize) {
                    detectDragGestures(
                        onDragStart = {
                            pointerRelX = boxWPx / 2f
                            pointerRelY = boxHPx / 2f
                            startDist = hypot(pointerRelX, pointerRelY).coerceAtLeast(20f)
                            startScale = localScale
                            startAngle = Math.toDegrees(atan2(pointerRelY.toDouble(), pointerRelX.toDouble())).toFloat()
                            startRot = localRotation
                        },
                        onDragEnd = { onTransform(localX, localY, localScale, localRotation, true) },
                        onDragCancel = { onTransform(localX, localY, localScale, localRotation, true) }
                    ) { change, drag ->
                        change.consume()
                        pointerRelX += drag.x
                        pointerRelY += drag.y
                        val curDist = hypot(pointerRelX, pointerRelY).coerceAtLeast(16f)
                        val curAngle = Math.toDegrees(atan2(pointerRelY.toDouble(), pointerRelX.toDouble())).toFloat()
                        localScale = (startScale * (curDist / startDist)).coerceIn(0.3f, 2.8f)
                        localRotation = ((startRot + (curAngle - startAngle)) % 360f).coerceIn(-180f, 180f)
                        onTransform(localX, localY, localScale, localRotation, false)
                    }
                }
                .testTag("overlay_box_resize_rotate_arrow"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.OpenInFull,
                contentDescription = "ছোট-বড় ও ঘোরান",
                tint = Color(0xFF04140B),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun OverlayCornerIcon(
    icon: ImageVector,
    bgColor: Color,
    desc: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.5.dp, Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(14.dp))
    }
}
