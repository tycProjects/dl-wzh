package com.example.ui.editor

import android.media.MediaPlayer
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.engine.ColorGradingHelper
import com.example.model.EffectType
import com.example.model.KeyframePoint
import com.example.model.MaskType
import com.example.model.StickerOverlay
import com.example.model.TextAnimationType
import com.example.model.TextFontOption
import com.example.model.TextOverlay
import com.example.model.TimelineDocument
import com.example.model.TransitionType
import com.example.model.VideoClip
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PacificoFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioCoral
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun VideoPreviewCanvas(
    document: TimelineDocument,
    playheadMs: Long,
    isPlaying: Boolean,
    selectedTextId: String?,
    selectedStickerId: String?,
    onSelectText: (String) -> Unit,
    onMoveText: (String, Float, Float) -> Unit,
    onSelectSticker: (String) -> Unit,
    onMoveSticker: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activePair = remember(document.videoClips, playheadMs) {
        document.activeVideoClipAt(playheadMs)
    }
    val activeClip = activePair?.first
    val clipOffsetMs = activePair?.second ?: 0L

    // Real Media3 ExoPlayer for active video clips
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_OFF
        }
    }
    var loadedVideoUri by remember { mutableStateOf<String?>(null) }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    // Sync active video clip with ExoPlayer
    LaunchedEffect(activeClip?.id, activeClip?.uri, activeClip?.isImage) {
        if (activeClip != null && !activeClip.isImage && activeClip.uri.isNotBlank()) {
            if (loadedVideoUri != activeClip.uri) {
                exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(activeClip.uri)))
                exoPlayer.prepare()
                loadedVideoUri = activeClip.uri
            }
            val sourcePos = activeClip.trimStartMs + (clipOffsetMs * activeClip.speed).toLong()
            exoPlayer.seekTo(sourcePos.coerceIn(activeClip.trimStartMs, activeClip.trimEndMs))
        } else {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(isPlaying, activeClip?.speed, activeClip?.volume, activeClip?.isMuted, activeClip?.isFrozen) {
        if (activeClip != null && !activeClip.isImage && !activeClip.isFrozen) {
            exoPlayer.playbackParameters = PlaybackParameters(activeClip.speed.coerceIn(0.25f, 4f))
            exoPlayer.volume = if (activeClip.isMuted) 0f else activeClip.volume.coerceIn(0f, 1f)
            if (isPlaying) exoPlayer.play() else exoPlayer.pause()
        } else {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(playheadMs, isPlaying) {
        if (!isPlaying && activeClip != null && !activeClip.isImage && activeClip.uri.isNotBlank()) {
            val targetPos = activeClip.trimStartMs + (clipOffsetMs * activeClip.speed).toLong()
            if (abs(exoPlayer.currentPosition - targetPos) > 120L) {
                exoPlayer.seekTo(targetPos.coerceIn(activeClip.trimStartMs, activeClip.trimEndMs))
            }
        }
    }

    // Synchronized Audio Track playback (music & voiceovers)
    val activeAudio = remember(document.audioClips, playheadMs) {
        document.audioClips.firstOrNull {
            playheadMs in it.timelineStartMs until (it.timelineStartMs + it.effectiveDurationMs)
        }
    }
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var currentAudioId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { audioPlayer?.release() }
        }
    }

    LaunchedEffect(isPlaying, activeAudio?.id, activeAudio?.volume) {
        if (!isPlaying || activeAudio == null || activeAudio.uri.isBlank()) {
            runCatching { audioPlayer?.pause() }
            return@LaunchedEffect
        }
        try {
            if (currentAudioId != activeAudio.id || audioPlayer == null) {
                runCatching { audioPlayer?.release() }
                val mp = MediaPlayer().apply {
                    setDataSource(context, Uri.parse(activeAudio.uri))
                    prepare()
                }
                audioPlayer = mp
                currentAudioId = activeAudio.id
            }
            val mp = audioPlayer ?: return@LaunchedEffect
            val offset = (playheadMs - activeAudio.timelineStartMs + activeAudio.trimStartMs).toInt()
            if (abs(mp.currentPosition - offset) > 350) {
                mp.seekTo(offset.coerceAtLeast(0))
            }
            val vol = activeAudio.volume.coerceIn(0f, 1f)
            mp.setVolume(vol, vol)
            if (!mp.isPlaying) mp.start()
        } catch (_: Exception) {
            // Gracefully ignore unreadable audio URI during preview
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF06080C))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(document.aspectRatio.ratio, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .border(1.dp, Color(0xFF263042), RoundedCornerShape(12.dp))
                .testTag("video_preview_canvas")
        ) {
            val canvasWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val canvasHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

            if (activeClip == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap + on the timeline to import video or photo clips",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFA0AEC0)
                    )
                }
            } else {
                // Compute keyframe & transition interpolated transform
                val interpolated = interpolateClipTransform(activeClip, clipOffsetMs)
                val transitionProgress = if (activeClip.transitionIn != TransitionType.CUT && activeClip.transitionDurationMs > 0) {
                    (clipOffsetMs.toFloat() / activeClip.transitionDurationMs.toFloat()).coerceIn(0f, 1f)
                } else 1f

                val transAlpha = when (activeClip.transitionIn) {
                    TransitionType.DISSOLVE, TransitionType.DIP_BLACK -> transitionProgress
                    TransitionType.GLITCH_CUT -> if (transitionProgress < 0.5f) 0.65f else 1f
                    else -> 1f
                }
                val transScale = when (activeClip.transitionIn) {
                    TransitionType.ZOOM_IN -> 1.35f - (0.35f * transitionProgress)
                    else -> 1f
                }
                val transOffsetX = when (activeClip.transitionIn) {
                    TransitionType.SLIDE_LEFT -> (1f - transitionProgress) * canvasWidthPx * 0.45f
                    else -> 0f
                }

                val colorFilter = remember(activeClip.colorGrading) {
                    ColorFilter.colorMatrix(ColorGradingHelper.buildColorMatrix(activeClip.colorGrading))
                }

                val maskShape = when (activeClip.maskType) {
                    MaskType.CIRCLE -> CircleShape
                    MaskType.RECTANGLE -> RoundedCornerShape(24.dp)
                    else -> RectangleShape
                }

                val blurRadius = if (activeClip.effectType == EffectType.BLUR) {
                    (activeClip.effectIntensity * 14f).dp
                } else 0.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(maskShape)
                        .graphicsLayer {
                            scaleX = interpolated.scale * transScale * if (activeClip.flipHorizontal) -1f else 1f
                            scaleY = interpolated.scale * transScale * if (activeClip.flipVertical) -1f else 1f
                            rotationZ = interpolated.rotation
                            translationX = interpolated.posX * canvasWidthPx * 0.3f + transOffsetX
                            translationY = interpolated.posY * canvasHeightPx * 0.3f
                            alpha = (interpolated.opacity * transAlpha).coerceIn(0f, 1f)
                        }
                        .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
                ) {
                    if (activeClip.isImage) {
                        val drawableId = remember(activeClip.drawableResName) {
                            activeClip.drawableResName?.let {
                                context.resources.getIdentifier(it, "drawable", context.packageName)
                            } ?: 0
                        }
                        if (activeClip.uri.isNotBlank()) {
                            AsyncImage(
                                model = Uri.parse(activeClip.uri),
                                contentDescription = activeClip.displayName,
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (drawableId != 0) {
                            Image(
                                painter = painterResource(id = drawableId),
                                contentDescription = activeClip.displayName,
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    player = exoPlayer
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            update = { view ->
                                if (view.player != exoPlayer) view.player = exoPlayer
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Real-time color grading tint veil over Surface/Texture video preview
                        ColorGradePreviewTintOverlay(activeClip)
                    }
                }

                // Live Visual Effects Layer (Vignette, Glitch, Grain, Light Leak, Chromatic, Linear Split Mask)
                LiveVisualEffectsLayer(
                    clip = activeClip,
                    playheadMs = playheadMs
                )

                // Chroma Key status pill if active
                if (activeClip.chromaKey.enabled) {
                    Surface(
                        color = EmeraldMint.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "CHROMA KEY ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF0A0D12),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Active Text & Subtitle Overlays (Interactive Drag + Animations)
            val visibleTexts = document.textOverlays.filter {
                playheadMs in it.timelineStartMs until (it.timelineStartMs + it.durationMs)
            }
            visibleTexts.forEach { layer ->
                DraggableTextLayer(
                    layer = layer,
                    elapsedMs = playheadMs - layer.timelineStartMs,
                    canvasWidthPx = canvasWidthPx,
                    canvasHeightPx = canvasHeightPx,
                    isSelected = layer.id == selectedTextId,
                    onSelect = { onSelectText(layer.id) },
                    onMove = { nx, ny -> onMoveText(layer.id, nx, ny) }
                )
            }

            // Active Sticker Overlays
            val visibleStickers = document.stickerOverlays.filter {
                playheadMs in it.timelineStartMs until (it.timelineStartMs + it.durationMs)
            }
            visibleStickers.forEach { sticker ->
                DraggableStickerLayer(
                    sticker = sticker,
                    elapsedMs = playheadMs - sticker.timelineStartMs,
                    canvasWidthPx = canvasWidthPx,
                    canvasHeightPx = canvasHeightPx,
                    isSelected = sticker.id == selectedStickerId,
                    onSelect = { onSelectSticker(sticker.id) },
                    onMove = { nx, ny -> onMoveSticker(sticker.id, nx, ny) }
                )
            }

            // Optional Watermark preview
            if (document.watermarkEnabled) {
                Text(
                    text = document.watermarkText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun ColorGradePreviewTintOverlay(clip: VideoClip) {
    val g = clip.colorGrading
    val tintColor = when (g.filterPreset) {
        com.example.model.FilterPreset.TEAL_ORANGE -> Color(0x3300A8B5)
        com.example.model.FilterPreset.VINTAGE -> Color(0x38D4A359)
        com.example.model.FilterPreset.NOIR_BW -> Color(0x55121418)
        com.example.model.FilterPreset.WARM_GOLDEN -> Color(0x38FFB84D)
        com.example.model.FilterPreset.CYBER_NEON -> Color(0x359D4EDD)
        com.example.model.FilterPreset.PORTRAIT -> Color(0x22FFD6BA)
        com.example.model.FilterPreset.FADE_FILM -> Color(0x286C757D)
        com.example.model.FilterPreset.NONE -> Color.Transparent
    }
    if (tintColor != Color.Transparent) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tintColor.copy(alpha = tintColor.alpha * g.filterIntensity))
        )
    }
}

@Composable
private fun LiveVisualEffectsLayer(clip: VideoClip, playheadMs: Long) {
    val intensity = clip.effectIntensity.coerceIn(0f, 1f)
    Canvas(modifier = Modifier.fillMaxSize()) {
        when (clip.effectType) {
            EffectType.VIGNETTE -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.85f * intensity)),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = maxOf(size.width, size.height) * 0.72f
                    )
                )
            }
            EffectType.GLITCH -> {
                val bandY = ((playheadMs / 70L) % 9) * (size.height / 9f)
                drawRect(
                    color = ElectricCyan.copy(alpha = 0.25f * intensity),
                    topLeft = Offset(0f, bandY),
                    size = androidx.compose.ui.geometry.Size(size.width, 10f)
                )
                drawRect(
                    color = StudioCoral.copy(alpha = 0.25f * intensity),
                    topLeft = Offset(0f, (bandY + 26f) % size.height),
                    size = androidx.compose.ui.geometry.Size(size.width, 8f)
                )
            }
            EffectType.LIGHT_LEAK -> {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFF6B35).copy(alpha = 0.48f * intensity),
                            Color(0xFFFFD166).copy(alpha = 0.22f * intensity),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.75f, size.height * 0.65f)
                    )
                )
            }
            EffectType.CHROMATIC -> {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            ElectricCyan.copy(alpha = 0.28f * intensity),
                            Color.Transparent,
                            Color.Transparent,
                            StudioCoral.copy(alpha = 0.28f * intensity)
                        )
                    )
                )
            }
            EffectType.GRAIN -> {
                val seed = (playheadMs / 40L).toInt()
                for (i in 0 until 45) {
                    val x = ((i * 73 + seed * 31) % 100) / 100f * size.width
                    val y = ((i * 41 + seed * 17) % 100) / 100f * size.height
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f * intensity),
                        radius = 1.6f,
                        center = Offset(x, y)
                    )
                }
            }
            else -> Unit
        }

        if (clip.maskType == MaskType.LINEAR_SPLIT) {
            drawRect(
                color = Color.Black.copy(alpha = 0.92f),
                topLeft = Offset(0f, size.height * 0.72f),
                size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.28f)
            )
            drawRect(
                color = Color.Black.copy(alpha = 0.92f),
                topLeft = Offset(0f, 0f),
                size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.14f)
            )
        }
    }
}

@Composable
private fun DraggableTextLayer(
    layer: TextOverlay,
    elapsedMs: Long,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMove: (Float, Float) -> Unit
) {
    val progress = (elapsedMs.toFloat() / 450f).coerceIn(0f, 1f)
    val animAlpha = when (layer.animation) {
        TextAnimationType.FADE -> progress
        else -> 1f
    }
    val animScale = when (layer.animation) {
        TextAnimationType.POP -> 0.55f + (0.45f * progress)
        TextAnimationType.BOUNCE -> 1f + (0.12f * sin(elapsedMs / 180.0).toFloat())
        else -> 1f
    }
    val animSlideY = when (layer.animation) {
        TextAnimationType.SLIDE_UP -> (1f - progress) * 40f
        else -> 0f
    }
    val displayedText = if (layer.animation == TextAnimationType.TYPEWRITER) {
        val chars = ((elapsedMs / 65L).toInt()).coerceIn(1, layer.text.length.coerceAtLeast(1))
        layer.text.take(chars)
    } else layer.text

    var dragX by remember(layer.id, layer.posX) { mutableStateOf(layer.posX) }
    var dragY by remember(layer.id, layer.posY) { mutableStateOf(layer.posY) }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = ((dragX - 0.5f) * canvasWidthPx).roundToInt(),
                    y = ((dragY - 0.5f) * canvasHeightPx + animSlideY).roundToInt()
                )
            }
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(layer.backgroundColorArgb.toInt()),
            shape = RoundedCornerShape(10.dp),
            border = if (isSelected) BorderStroke(1.5.dp, ElectricCyan) else null,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = layer.scale * animScale
                    scaleY = layer.scale * animScale
                    rotationZ = layer.rotation
                }
                .alpha(animAlpha)
                .clickable(onClick = onSelect)
                .pointerInput(layer.id) {
                    detectDragGestures(
                        onDragEnd = { onMove(dragX, dragY) }
                    ) { change, dragAmount ->
                        change.consume()
                        dragX = (dragX + dragAmount.x / canvasWidthPx.coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                        dragY = (dragY + dragAmount.y / canvasHeightPx.coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                    }
                }
        ) {
            Text(
                text = displayedText,
                fontFamily = resolveComposeFont(layer.font),
                fontSize = layer.fontSizeSp.sp,
                fontWeight = FontWeight.Bold,
                color = Color(layer.colorArgb.toInt()),
                style = MaterialTheme.typography.titleLarge.copy(
                    shadow = if (layer.hasStroke) Shadow(
                        color = Color.Black,
                        offset = Offset(2f, 2f),
                        blurRadius = 4f
                    ) else null
                ),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun DraggableStickerLayer(
    sticker: StickerOverlay,
    elapsedMs: Long,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMove: (Float, Float) -> Unit
) {
    val progress = (elapsedMs.toFloat() / 350f).coerceIn(0f, 1f)
    val animScale = when (sticker.animation) {
        TextAnimationType.POP -> 0.4f + 0.6f * progress
        TextAnimationType.BOUNCE -> 1f + 0.14f * sin(elapsedMs / 160.0).toFloat()
        else -> 1f
    }
    var dragX by remember(sticker.id, sticker.posX) { mutableStateOf(sticker.posX) }
    var dragY by remember(sticker.id, sticker.posY) { mutableStateOf(sticker.posY) }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = ((dragX - 0.5f) * canvasWidthPx).roundToInt(),
                    y = ((dragY - 0.5f) * canvasHeightPx).roundToInt()
                )
            }
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = sticker.scale * animScale
                    scaleY = sticker.scale * animScale
                    rotationZ = sticker.rotation
                }
                .then(
                    if (isSelected) Modifier.border(1.5.dp, StudioCoral, RoundedCornerShape(10.dp))
                    else Modifier
                )
                .clickable(onClick = onSelect)
                .pointerInput(sticker.id) {
                    detectDragGestures(
                        onDragEnd = { onMove(dragX, dragY) }
                    ) { change, dragAmount ->
                        change.consume()
                        dragX = (dragX + dragAmount.x / canvasWidthPx.coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                        dragY = (dragY + dragAmount.y / canvasHeightPx.coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                    }
                }
                .padding(6.dp)
        ) {
            Text(text = sticker.symbol, fontSize = 40.sp)
        }
    }
}

private fun resolveComposeFont(font: TextFontOption): FontFamily = when (font) {
    TextFontOption.SPACE_GROTESK -> SpaceGroteskFontFamily
    TextFontOption.BEBAS_NEUE -> BebasNeueFontFamily
    TextFontOption.PLAYFAIR -> PlayfairDisplayFontFamily
    TextFontOption.PACIFICO -> PacificoFontFamily
    TextFontOption.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    TextFontOption.JAKARTA -> PlusJakartaSansFontFamily
}

private data class InterpolatedTransform(
    val posX: Float,
    val posY: Float,
    val scale: Float,
    val rotation: Float,
    val opacity: Float
)

private fun interpolateClipTransform(clip: VideoClip, offsetMs: Long): InterpolatedTransform {
    val kfs = clip.keyframes
    if (kfs.size < 2) {
        return InterpolatedTransform(clip.offsetX, clip.offsetY, clip.scale, clip.rotationDegrees, clip.opacity)
    }
    val before: KeyframePoint = kfs.lastOrNull { it.timeOffsetMs <= offsetMs } ?: kfs.first()
    val after: KeyframePoint = kfs.firstOrNull { it.timeOffsetMs >= offsetMs } ?: kfs.last()
    if (before.id == after.id || after.timeOffsetMs <= before.timeOffsetMs) {
        return InterpolatedTransform(before.posX, before.posY, before.scale, before.rotation, before.opacity)
    }
    val t = ((offsetMs - before.timeOffsetMs).toFloat() / (after.timeOffsetMs - before.timeOffsetMs).toFloat()).coerceIn(0f, 1f)
    // Smooth cubic ease-in-out
    val eased = t * t * (3f - 2f * t)
    return InterpolatedTransform(
        posX = before.posX + (after.posX - before.posX) * eased,
        posY = before.posY + (after.posY - before.posY) * eased,
        scale = before.scale + (after.scale - before.scale) * eased,
        rotation = before.rotation + (after.rotation - before.rotation) * eased,
        opacity = before.opacity + (after.opacity - before.opacity) * eased
    )
}
