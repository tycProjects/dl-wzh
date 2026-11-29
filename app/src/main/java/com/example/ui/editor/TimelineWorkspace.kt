package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AudioClip
import com.example.model.StickerOverlay
import com.example.model.TextOverlay
import com.example.model.TimelineDocument
import com.example.model.TransitionType
import com.example.model.VideoClip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.StudioCoral
import com.example.viewmodel.formatTimecode
import java.io.File

@Composable
fun TimelineWorkspace(
    document: TimelineDocument,
    playheadMs: Long,
    timelineZoom: Float,
    selectedVideoClipId: String?,
    selectedAudioClipId: String?,
    selectedTextId: String?,
    selectedStickerId: String?,
    onSeek: (Long) -> Unit,
    onZoomChange: (Float) -> Unit,
    onSelectVideoClip: (String) -> Unit,
    onSelectAudioClip: (String) -> Unit,
    onSelectText: (String) -> Unit,
    onSelectSticker: (String) -> Unit,
    onAddMediaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalMs = document.totalDurationMs.coerceAtLeast(1000L)
    val dpPerSecond = 48f * timelineZoom
    val totalWidthDp = ((totalMs / 1000f) * dpPerSecond).coerceAtLeast(240f).dp
    val playheadOffsetDp = ((playheadMs / 1000f) * dpPerSecond).dp
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Scrubber Bar + Zoom Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = formatTimecode(playheadMs),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
            Slider(
                value = playheadMs.toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..totalMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = ElectricCyan,
                    activeTrackColor = ElectricCyan
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .testTag("timeline_scrubber")
            )
            Text(
                text = formatTimecode(totalMs).substringBefore("."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(
                onClick = { onZoomChange(timelineZoom - 0.3f) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out timeline", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { onZoomChange(timelineZoom + 0.3f) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in timeline", modifier = Modifier.size(18.dp))
            }
        }

        // Scrollable Multi-Track Deck
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier.width(totalWidthDp + 72.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Ruler
                TimecodeRuler(totalMs = totalMs, dpPerSecond = dpPerSecond, widthDp = totalWidthDp)

                // Track 1: Main Video / Photo Track + Append "+" Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    document.videoClips.forEachIndexed { idx, clip ->
                        val clipWidth = ((clip.effectiveDurationMs / 1000f) * dpPerSecond).coerceAtLeast(46f).dp
                        if (idx > 0 && clip.transitionIn != TransitionType.CUT) {
                            Surface(
                                color = ElectricCyan,
                                shape = CircleShape,
                                modifier = Modifier.size(16.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "T",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF0A0D12),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        VideoTrackClipBlock(
                            clip = clip,
                            widthDp = clipWidth,
                            isSelected = clip.id == selectedVideoClipId,
                            onClick = { onSelectVideoClip(clip.id) }
                        )
                    }

                    // Append Clip "+" Button
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onAddMediaClick)
                            .testTag("timeline_add_media_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add clip", tint = ElectricCyan)
                        }
                    }
                }

                // Track 2: Text / Subtitle Track
                if (document.textOverlays.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(totalWidthDp)
                            .height(26.dp)
                    ) {
                        document.textOverlays.forEach { textLayer ->
                            val startDp = ((textLayer.timelineStartMs / 1000f) * dpPerSecond).dp
                            val wDp = ((textLayer.durationMs / 1000f) * dpPerSecond).coerceAtLeast(52f).dp
                            TextTrackBlock(
                                overlay = textLayer,
                                isSelected = textLayer.id == selectedTextId,
                                modifier = Modifier
                                    .offset(x = startDp)
                                    .width(wDp)
                                    .fillMaxHeight(),
                                onClick = { onSelectText(textLayer.id) }
                            )
                        }
                    }
                }

                // Track 3: Sticker Track
                if (document.stickerOverlays.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(totalWidthDp)
                            .height(24.dp)
                    ) {
                        document.stickerOverlays.forEach { sticker ->
                            val startDp = ((sticker.timelineStartMs / 1000f) * dpPerSecond).dp
                            val wDp = ((sticker.durationMs / 1000f) * dpPerSecond).coerceAtLeast(44f).dp
                            Surface(
                                color = StudioCoral.copy(alpha = if (sticker.id == selectedStickerId) 0.45f else 0.25f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .offset(x = startDp)
                                    .width(wDp)
                                    .fillMaxHeight()
                                    .border(
                                        width = if (sticker.id == selectedStickerId) 1.5.dp else 0.5.dp,
                                        color = StudioCoral,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onSelectSticker(sticker.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(sticker.symbol)
                                    Text(
                                        text = sticker.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Track 4: Audio & Voiceover Track with Waveform Bars
                if (document.audioClips.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(totalWidthDp)
                            .height(34.dp)
                    ) {
                        document.audioClips.forEach { audio ->
                            val startDp = ((audio.timelineStartMs / 1000f) * dpPerSecond).dp
                            val wDp = ((audio.effectiveDurationMs / 1000f) * dpPerSecond).coerceAtLeast(64f).dp
                            AudioTrackBlock(
                                clip = audio,
                                isSelected = audio.id == selectedAudioClipId,
                                modifier = Modifier
                                    .offset(x = startDp)
                                    .width(wDp)
                                    .fillMaxHeight(),
                                onClick = { onSelectAudioClip(audio.id) }
                            )
                        }
                    }
                }
            }

            // Glowing Cyan Playhead Needle across all tracks
            Box(
                modifier = Modifier
                    .offset(x = playheadOffsetDp)
                    .width(2.5.dp)
                    .height(
                        72.dp +
                            (if (document.textOverlays.isNotEmpty()) 31.dp else 0.dp) +
                            (if (document.stickerOverlays.isNotEmpty()) 29.dp else 0.dp) +
                            (if (document.audioClips.isNotEmpty()) 39.dp else 0.dp)
                    )
                    .background(ElectricCyan)
            )
        }
    }
}

@Composable
private fun TimecodeRuler(totalMs: Long, dpPerSecond: Float, widthDp: Dp) {
    val totalSecs = (totalMs / 1000L).toInt().coerceAtLeast(1)
    Box(
        modifier = Modifier
            .width(widthDp)
            .height(18.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pxPerSec = dpPerSecond.dp.toPx()
            for (s in 0..totalSecs) {
                val x = s * pxPerSec
                if (x <= size.width) {
                    drawLine(
                        color = Color(0xFF6B788E),
                        start = Offset(x, size.height * 0.45f),
                        end = Offset(x, size.height),
                        strokeWidth = 2f
                    )
                }
                val halfX = x + pxPerSec / 2f
                if (halfX <= size.width) {
                    drawLine(
                        color = Color(0xFF3A465C),
                        start = Offset(halfX, size.height * 0.72f),
                        end = Offset(halfX, size.height),
                        strokeWidth = 1.5f
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoTrackClipBlock(
    clip: VideoClip,
    widthDp: Dp,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val drawableId = remember(clip.drawableResName) {
        clip.drawableResName?.let { context.resources.getIdentifier(it, "drawable", context.packageName) } ?: 0
    }

    Box(
        modifier = Modifier
            .width(widthDp)
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1A212E))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) ElectricCyan else Color(0xFF2B364A),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag("timeline_clip_${clip.id}")
    ) {
        // Filmstrip thumbnails
        Row(modifier = Modifier.fillMaxSize()) {
            if (clip.thumbnailPaths.isNotEmpty()) {
                clip.thumbnailPaths.forEach { path ->
                    AsyncImage(
                        model = File(path),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else if (drawableId != 0) {
                Image(
                    painter = painterResource(id = drawableId),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (clip.uri.isNotBlank()) {
                AsyncImage(
                    model = clip.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Clip overlay label & speed badge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x550A0D12))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text(
                text = clip.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.TopStart)
            )
            val badges = buildList {
                if (clip.speed != 1f) add("${String.format("%.1f", clip.speed)}x")
                if (clip.isFrozen) add("FREEZE")
                if (clip.keyframes.isNotEmpty()) add("◆${clip.keyframes.size}")
            }.joinToString(" ")
            if (badges.isNotBlank()) {
                Text(
                    text = badges,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }
        }
    }
}

@Composable
private fun TextTrackBlock(
    overlay: TextOverlay,
    isSelected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = AmberGold.copy(alpha = if (isSelected) 0.42f else 0.24f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
            .border(
                width = if (isSelected) 1.5.dp else 0.5.dp,
                color = AmberGold,
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.TextFields,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = overlay.text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AudioTrackBlock(
    clip: AudioClip,
    isSelected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(EmeraldMint.copy(alpha = if (isSelected) 0.34f else 0.18f))
            .border(
                width = if (isSelected) 1.5.dp else 0.8.dp,
                color = EmeraldMint,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
    ) {
        // Real waveform bar visualization
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            val peaks = clip.waveformPeaks.ifEmpty { listOf(0.4f, 0.7f, 0.5f, 0.8f, 0.3f) }
            val step = size.width / peaks.size.coerceAtLeast(1)
            peaks.forEachIndexed { idx, amp ->
                val h = size.height * amp.coerceIn(0.15f, 1f)
                val x = idx * step + step / 2f
                drawLine(
                    color = EmeraldMint.copy(alpha = 0.75f),
                    start = Offset(x, (size.height - h) / 2f),
                    end = Offset(x, (size.height + h) / 2f),
                    strokeWidth = (step * 0.45f).coerceIn(2f, 5f)
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (clip.isVoiceover) Icons.Outlined.Mic else Icons.Outlined.Audiotrack,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = clip.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
