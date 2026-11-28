package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.media.MediaProcessor
import com.example.data.model.MediaFilter
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraStoryRingGradient
import java.io.File

val LocalOriginalMediaLoader = staticCompositionLocalOf<(suspend (String) -> File?)?> { null }

@Composable
fun AvatarView(
    displayName: String,
    avatarBase64: String,
    size: Dp = 44.dp,
    showStoryRing: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(avatarBase64) { MediaProcessor.decodeBase64Bitmap(avatarBase64) }
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"

    val outerMod = modifier
        .size(if (showStoryRing) size + 6.dp else size)
        .clip(CircleShape)
        .then(
            if (showStoryRing) Modifier.border(2.5.dp, MemoraStoryRingGradient, CircleShape).padding(3.dp)
            else Modifier
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Box(
        modifier = outerMod
            .clip(CircleShape)
            .background(MemoraBrandGradient),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

@Composable
fun Base64MediaImage(
    base64Data: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    filter: MediaFilter = MediaFilter.ORIGINAL,
    contentScale: ContentScale = ContentScale.Crop
) {
    val palette = LocalMemoraColors.current
    val bitmap = remember(base64Data) { MediaProcessor.decodeBase64Bitmap(base64Data) }
    val colorFilter = remember(filter) {
        MediaProcessor.composeColorMatrix(filter)?.let { ColorFilter.colorMatrix(it) }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            colorFilter = colorFilter,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(palette.glassSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = contentDescription,
                tint = palette.inkSecondary
            )
        }
    }
}

@Composable
fun OriginalOrThumbImage(
    base64Data: String,
    originalMediaId: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    filter: MediaFilter = MediaFilter.ORIGINAL,
    contentScale: ContentScale = ContentScale.Crop
) {
    val loader = LocalOriginalMediaLoader.current
    val originalFile by produceState<File?>(initialValue = null, key1 = originalMediaId, key2 = loader) {
        value = if (!originalMediaId.isNullOrBlank() && loader != null) {
            loader(originalMediaId)
        } else {
            null
        }
    }

    if (originalFile != null && originalFile?.exists() == true) {
        AsyncImage(
            model = originalFile,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Base64MediaImage(
            base64Data = base64Data,
            contentDescription = contentDescription,
            filter = filter,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
fun ZoomablePhotoBox(
    base64Data: String,
    originalMediaId: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    onZoomChanged: (Boolean) -> Unit = {},
    onSingleTap: (() -> Unit)? = null,
    onDoubleTapExtra: (() -> Unit)? = null
) {
    var scale by remember(base64Data, originalMediaId) { mutableFloatStateOf(1f) }
    var offset by remember(base64Data, originalMediaId) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val isZoomed = scale > 1.02f
    LaunchedEffect(isZoomed) {
        onZoomChanged(isZoomed)
    }

    fun clampOffset(raw: Offset, curScale: Float): Offset {
        if (curScale <= 1.01f || boxSize.width == 0 || boxSize.height == 0) return Offset.Zero
        val maxX = (boxSize.width * (curScale - 1f)) / 2f
        val maxY = (boxSize.height * (curScale - 1f)) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { boxSize = it }
            .pointerInput(base64Data, originalMediaId, onSingleTap, onDoubleTapExtra) {
                detectTapGestures(
                    onTap = { onSingleTap?.invoke() },
                    onDoubleTap = {
                        if (onDoubleTapExtra != null) {
                            if (scale > 1.02f) {
                                scale = 1f
                                offset = Offset.Zero
                            }
                            onDoubleTapExtra()
                        } else {
                            if (scale > 1.02f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                                offset = Offset.Zero
                            }
                        }
                    }
                )
            }
            .pointerInput(base64Data, originalMediaId) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1.01f) {
                                clampOffset(offset + panChange, newScale)
                            } else {
                                Offset.Zero
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pressedCount == 1 && scale > 1.02f) {
                            val panChange = event.calculatePan()
                            if (panChange != Offset.Zero) {
                                offset = clampOffset(offset + panChange, scale)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (scale < 1.05f) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        OriginalOrThumbImage(
            base64Data = base64Data,
            originalMediaId = originalMediaId,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
fun VideoMediaCard(
    thumbnailBase64: String,
    localUriString: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }

    val canPlayLocal = remember(localUriString) {
        if (localUriString.isBlank()) false
        else try {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(localUriString), "r")?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(18.dp))) {
        if (isPlaying && canPlayLocal) {
            val player = remember(localUriString) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.parse(localUriString)))
                    prepare()
                    playWhenReady = true
                }
            }
            DisposableEffect(player) {
                onDispose {
                    player.release()
                }
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        useController = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Base64MediaImage(
                base64Data = thumbnailBase64,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .clickable(enabled = canPlayLocal) { isPlaying = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Video",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
