package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AudioTrackItem
import com.example.model.ClipAnimation
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.VideoClip
import com.example.model.VideoEffectPreset
import com.example.model.VideoProject
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.VioletPulse
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

@Composable
fun MultiTrackTimeline(
    project: VideoProject,
    currentPositionMs: Long,
    selectedClipId: String?,
    selectedAudioId: String?,
    selectedOverlayId: String?,
    onSeek: (Long) -> Unit,
    onToggleMuteAll: () -> Unit,
    onSelectClip: (String) -> Unit,
    onDragClipTrim: (clipId: String, trimStartMs: Long, trimEndMs: Long, commit: Boolean) -> Unit,
    onSelectAudio: (String) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onAddClipClick: () -> Unit,
    onAddAudioClick: () -> Unit,
    onAddOverlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val totalMs = project.totalDurationMs.coerceAtLeast(1000L)
    val pxPerSecDp = 38f
    val timelineScroll = rememberScrollState()
    val allMuted = project.clips.isNotEmpty() && project.clips.all { it.isMuted }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.background)
            .padding(top = 2.dp, bottom = 4.dp)
    ) {
        // Precise Scrubbing Slider synchronized with Playhead
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "টাইমলাইন",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.width(56.dp)
            )
            Slider(
                value = currentPositionMs.toFloat().coerceIn(0f, totalMs.toFloat()),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..totalMs.toFloat(),
                enabled = project.clips.isNotEmpty(),
                colors = SliderDefaults.colors(
                    thumbColor = cs.onBackground,
                    activeTrackColor = NeonEmerald,
                    inactiveTrackColor = cs.surfaceVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
                    .testTag("timeline_scrub_slider")
            )
        }

        // Left Mute control + Scrollable 3-Track Canvas with Time Ruler & Playhead Needle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .padding(top = 18.dp, end = 8.dp)
                    .width(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.surface)
                    .border(
                        1.dp,
                        if (allMuted) ErrorRed.copy(alpha = 0.7f) else cs.outline,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable(enabled = project.clips.isNotEmpty(), onClick = onToggleMuteAll)
                    .padding(vertical = 8.dp)
                    .testTag("timeline_mute_all_button"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (allMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "মিউট",
                    tint = if (allMuted) ErrorRed else cs.onSurface,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (allMuted) "আনমিউট" else "মিউট",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (allMuted) ErrorRed else cs.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(timelineScroll)
            ) {
                val totalWidthDp: Dp = ((totalMs / 1000f) * pxPerSecDp).dp.coerceAtLeast(240.dp)
                val playheadOffsetDp: Dp = ((currentPositionMs / 1000f) * pxPerSecDp).dp

                Box {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        // SECONDS TIME RULER (00:00, 00:02, 00:04...)
                        TimelineSecondsRuler(
                            totalMs = totalMs,
                            pxPerSecDp = pxPerSecDp,
                            totalWidthDp = totalWidthDp + 44.dp
                        )

                        // TRACK 1: VIDEO / IMAGE CLIPS + Add button (no 320.dp cap; proportional width)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (project.clips.isEmpty()) {
                                EmptyTrackSlot(
                                    label = "+ ভিডিও বা ছবি যোগ করুন",
                                    accent = NeonEmerald,
                                    onClick = onAddClipClick
                                )
                            } else {
                                project.clips.forEach { clip ->
                                    val clipWidthDp = ((clip.effectiveDurationMs / 1000f) * pxPerSecDp).dp
                                        .coerceAtLeast(56.dp)
                                    VideoClipTimelineBlock(
                                        clip = clip,
                                        widthDp = clipWidthDp,
                                        pxPerSecDp = pxPerSecDp,
                                        isSelected = clip.id == selectedClipId,
                                        onClick = { onSelectClip(clip.id) },
                                        onDragTrim = { newStart, newEnd, commit ->
                                            onDragClipTrim(clip.id, newStart, newEnd, commit)
                                        }
                                    )
                                }
                                AddMiniButton(tint = cs.onSurface, onClick = onAddClipClick, tag = "timeline_add_video")
                            }
                        }

                        // TRACK 2: OVERLAYS
                        if (project.overlays.isEmpty()) {
                            EmptyTrackSlot(
                                label = "+ টেক্সট / স্টিকার / PIP ওভারলে",
                                accent = VioletPulse,
                                onClick = onAddOverlayClick
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(totalWidthDp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cs.surface)
                            ) {
                                project.overlays.forEach { overlay ->
                                    val startDp = ((overlay.startTimeMs / 1000f) * pxPerSecDp).dp
                                    val durMs = (overlay.endTimeMs - overlay.startTimeMs).coerceAtLeast(400L)
                                    val widthDp = ((durMs / 1000f) * pxPerSecDp).dp.coerceAtLeast(56.dp)
                                    OverlayTimelineBlock(
                                        overlay = overlay,
                                        isSelected = overlay.id == selectedOverlayId,
                                        modifier = Modifier
                                            .offset(x = startDp)
                                            .width(widthDp)
                                            .fillMaxHeight(),
                                        onClick = { onSelectOverlay(overlay.id) }
                                    )
                                }
                            }
                        }

                        // TRACK 3: AUDIO
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (project.audioTracks.isEmpty()) {
                                EmptyTrackSlot(
                                    label = "+ অডিও / ভয়েস ওভার যোগ করুন",
                                    accent = ElectricCyan,
                                    onClick = onAddAudioClick
                                )
                            } else {
                                project.audioTracks.forEach { audio ->
                                    val trackDurMs = if (audio.loopToFill && project.totalDurationMs > 0) {
                                        project.totalDurationMs
                                    } else {
                                        audio.effectiveDurationMs
                                    }
                                    val widthDp = ((trackDurMs / 1000f) * pxPerSecDp).dp.coerceIn(96.dp, max(220f, totalWidthDp.value).dp)
                                    AudioTimelineBlock(
                                        track = audio,
                                        widthDp = widthDp,
                                        isSelected = audio.id == selectedAudioId,
                                        onClick = { onSelectAudio(audio.id) }
                                    )
                                }
                                AddMiniButton(tint = ElectricCyan, onClick = onAddAudioClick, tag = "timeline_add_audio")
                            }
                        }
                    }

                    // Playhead Needle
                    if (project.clips.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .offset(x = playheadOffsetDp)
                                .width(2.dp)
                                .height(126.dp)
                                .background(cs.onBackground)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineSecondsRuler(
    totalMs: Long,
    pxPerSecDp: Float,
    totalWidthDp: Dp
) {
    val cs = MaterialTheme.colorScheme
    val maxSec = ((totalMs / 1000f).toInt() + 1).coerceAtLeast(5)
    val tickStepSec = if (maxSec > 40) 5 else 2

    Box(
        modifier = Modifier
            .width(totalWidthDp)
            .height(16.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pxPerSec = (pxPerSecDp.dp).toPx()
            for (sec in 0..maxSec) {
                val x = sec * pxPerSec
                if (x > size.width) break
                val isMajor = sec % tickStepSec == 0
                drawLine(
                    color = if (isMajor) cs.onSurfaceVariant else cs.outline,
                    start = Offset(x, if (isMajor) 6f else 10f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isMajor) 2f else 1f
                )
            }
        }
        for (sec in 0..maxSec step tickStepSec) {
            val mins = sec / 60
            val remSec = sec % 60
            Text(
                text = String.format(Locale.US, "%02d:%02d", mins, remSec),
                fontSize = 9.sp,
                color = cs.onSurfaceVariant,
                modifier = Modifier.offset(x = (sec * pxPerSecDp + 2f).dp, y = (-1).dp)
            )
        }
    }
}

@Composable
private fun EmptyTrackSlot(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = cs.surface,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
private fun AddMiniButton(tint: Color, onClick: () -> Unit, tag: String) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(cs.surfaceVariant)
            .border(1.dp, cs.outline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Add, contentDescription = "যোগ করুন", tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun VideoClipTimelineBlock(
    clip: VideoClip,
    widthDp: Dp,
    pxPerSecDp: Float,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDragTrim: (trimStartMs: Long, trimEndMs: Long, commit: Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val pxPerMs = with(density) { (pxPerSecDp.dp / 1000f).toPx() }
    var dragStartMs by remember(clip.id, clip.trimStartMs) { mutableLongStateOf(clip.trimStartMs) }
    var dragEndMs by remember(clip.id, clip.trimEndMs) { mutableLongStateOf(clip.trimEndMs) }

    Box(
        modifier = Modifier
            .width(widthDp)
            .height(44.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(cs.surfaceVariant)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) NeonEmerald else cs.outline,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .testTag("video_clip_block_${clip.id}")
    ) {
        val thumbs = clip.thumbnailPaths
        if (thumbs.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxSize()) {
                thumbs.take(5).forEach { path ->
                    val file = File(path)
                    if (file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = null,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x45000000))
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "${String.format(Locale.US, "%.1f", clip.effectiveDurationMs / 1000f)}s",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            if (clip.animation != ClipAnimation.NONE) {
                Icon(Icons.Default.Animation, contentDescription = null, tint = Color(0xFFFFC857), modifier = Modifier.size(11.dp))
            }
            if (clip.effect != VideoEffectPreset.NONE) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(11.dp))
            }
        }

        if (isSelected) {
            if (!clip.isImage) {
                // Left Trim Handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(12.dp)
                        .fillMaxHeight()
                        .background(NeonEmerald)
                        .pointerInput(clip.id, pxPerMs) {
                            detectHorizontalDragGestures(
                                onDragEnd = { onDragTrim(dragStartMs, dragEndMs, true) },
                                onDragCancel = { onDragTrim(dragStartMs, dragEndMs, true) }
                            ) { change, dragAmount ->
                                change.consume()
                                val deltaMs = (dragAmount / pxPerMs).roundToLong()
                                dragStartMs = (dragStartMs + deltaMs).coerceIn(0L, dragEndMs - 400L)
                                onDragTrim(dragStartMs, dragEndMs, false)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.width(2.dp).height(16.dp).background(Color(0xFF04140B)))
                }
            }

            // Right Trim / Image-Extend Handle (stretches image clip duration up to 300s!)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(NeonEmerald)
                    .pointerInput(clip.id, clip.isImage, pxPerMs) {
                        detectHorizontalDragGestures(
                            onDragEnd = { onDragTrim(dragStartMs, dragEndMs, true) },
                            onDragCancel = { onDragTrim(dragStartMs, dragEndMs, true) }
                        ) { change, dragAmount ->
                            change.consume()
                            val deltaMs = (dragAmount / pxPerMs).roundToLong()
                            val maxLimit = if (clip.isImage) 300_000L else clip.sourceDurationMs
                            dragEndMs = (dragEndMs + deltaMs).coerceIn(dragStartMs + 500L, maxLimit)
                            onDragTrim(dragStartMs, dragEndMs, false)
                        }
                    }
                    .testTag("clip_right_extend_handle_${clip.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.width(2.dp).height(16.dp).background(Color(0xFF04140B)))
            }
        }
    }
}

@Composable
private fun OverlayTimelineBlock(
    overlay: OverlayItem,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val label = when (overlay.type) {
        OverlayType.TEXT -> overlay.text.ifBlank { "টেক্সট" }
        OverlayType.IMAGE -> "PIP ছবি"
        OverlayType.STICKER -> overlay.stickerKind?.labelBn ?: "স্টিকার"
    }
    val icon = when (overlay.type) {
        OverlayType.TEXT -> Icons.Default.TextFields
        OverlayType.IMAGE -> Icons.Default.Image
        OverlayType.STICKER -> Icons.Default.Layers
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (isSelected) VioletPulse.copy(alpha = 0.85f) else VioletPulse.copy(alpha = 0.58f))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Color.White else VioletPulse,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AudioTimelineBlock(
    track: AudioTrackItem,
    widthDp: Dp,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(widthDp)
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) ElectricCyan.copy(alpha = 0.35f) else ElectricCyan.copy(alpha = 0.2f))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Color.White else ElectricCyan,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag("audio_track_block_${track.id}")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp)
        ) {
            val samples = track.waveformSamples.ifEmpty { List(28) { 0.45f } }
            val barCount = samples.size
            val stepX = size.width / barCount.coerceAtLeast(1)
            val midY = size.height / 2f
            val color = if (track.isMuted) Color(0xFF667085) else ElectricCyan.copy(alpha = 0.82f)
            samples.forEachIndexed { idx, amp ->
                val h = (amp.coerceIn(0.12f, 1f) * size.height * 0.85f)
                val x = idx * stepX + stepX / 2f
                drawLine(
                    color = color,
                    start = Offset(x, midY - h / 2f),
                    end = Offset(x, midY + h / 2f),
                    strokeWidth = (stepX * 0.55f).coerceIn(2f, 5f)
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 6.dp)
                .background(Color(0xA6070A08), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(Icons.Default.AudioFile, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(11.dp))
            Text(
                text = track.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
