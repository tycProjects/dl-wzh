package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.VideoFilterPreset
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.HabeshaCrimson
import kotlinx.coroutines.delay

/**
 * Memory-efficient Media3 ExoPlayer tuned for 2GB RAM Android devices:
 * - Capped buffer allocator via DefaultLoadControl
 * - Lifecycle-aware pause/resume and deterministic release on disposal
 * - Supports HLS (.m3u8), MP4, and local content:// or file:// recorded URIs
 * - Tap to pause/play, double-tap to like with animated heart burst, playback error recovery
 */
@OptIn(UnstableApi::class)
@Composable
fun EthioVideoPlayer(
    videoUrl: String,
    filterName: String,
    isActivePage: Boolean,
    onDoubleTapLike: () -> Unit,
    onWatchProgress: (watchedMs: Long, totalMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isPausedByUser by remember(videoUrl) { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var isBuffering by remember(videoUrl) { mutableStateOf(true) }
    var errorMessage by remember(videoUrl) { mutableStateOf<String?>(null) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var progressFraction by remember(videoUrl) { mutableFloatStateOf(0f) }
    var accumulatedWatchMs by remember(videoUrl) { mutableLongStateOf(0L) }
    var totalDurationMs by remember(videoUrl) { mutableLongStateOf(15_000L) }

    val filterPreset = remember(filterName) {
        VideoFilterPreset.entries.firstOrNull { it.displayName.equals(filterName, ignoreCase = true) }
            ?: VideoFilterPreset.ORIGINAL
    }

    val exoPlayer = remember(videoUrl) {
        val lowRamLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                2_000,   // minBufferMs
                10_000,  // maxBufferMs (conservative for 2GB RAM devices)
                1_000,   // bufferForPlaybackMs
                1_500,   // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        ExoPlayer.Builder(context)
            .setLoadControl(lowRamLoadControl)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                if (videoUrl.isNotBlank()) {
                    setMediaItem(MediaItem.fromUri(Uri.parse(videoUrl)))
                    prepare()
                }
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorMessage = null
                    if (exoPlayer.duration > 0) {
                        totalDurationMs = exoPlayer.duration
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = error.errorCodeName.replace('_', ' ')
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            if (accumulatedWatchMs >= 1_500L) {
                onWatchProgress(accumulatedWatchMs, totalDurationMs)
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.playWhenReady = false
                Lifecycle.Event.ON_RESUME -> exoPlayer.playWhenReady = isActivePage && !isPausedByUser
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isActivePage, isPausedByUser, isMuted, playbackSpeed) {
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.playWhenReady = isActivePage && !isPausedByUser
    }

    // Track progress and watch telemetry smoothly without heavy recompositions
    LaunchedEffect(isActivePage, exoPlayer) {
        while (isActivePage) {
            val dur = exoPlayer.duration.takeIf { it > 0 } ?: totalDurationMs
            totalDurationMs = dur
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            progressFraction = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            if (exoPlayer.isPlaying) {
                accumulatedWatchMs += 400L
            }
            delay(400L)
        }
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650L)
            showHeartBurst = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(videoUrl) {
                detectTapGestures(
                    onTap = { isPausedByUser = !isPausedByUser },
                    onDoubleTap = {
                        showHeartBurst = true
                        onDoubleTapLike()
                    },
                )
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Filter color grade overlay
        if (filterPreset != VideoFilterPreset.ORIGINAL) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(filterPreset.tintArgb).copy(alpha = filterPreset.overlayAlpha)),
            )
        }

        // Buffering spinner
        if (isBuffering && errorMessage == null && isActivePage) {
            CircularProgressIndicator(
                color = EthioEmerald,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp),
            )
        }

        // Pause indicator
        AnimatedVisibility(
            visible = isPausedByUser && errorMessage == null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = "Liked",
                tint = HabeshaCrimson,
                modifier = Modifier.size(104.dp),
            )
        }

        // Playback error recovery UI
        if (errorMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Playback Interrupted",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = errorMessage ?: "Unable to stream media URL on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = {
                            errorMessage = null
                            isBuffering = true
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        },
                        modifier = Modifier.testTag("retry_video_playback_button"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Retry Stream")
                    }
                }
            }
        }

        // Compact audio mute & speed pills (top-right below header)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 104.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = {
                    playbackSpeed = when (playbackSpeed) {
                        1f -> 1.5f
                        1.5f -> 2f
                        2f -> 0.5f
                        else -> 1f
                    }
                },
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.45f),
            ) {
                Text(
                    text = "${playbackSpeed}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            IconButton(
                onClick = { isMuted = !isMuted },
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Slim playback progress bar at bottom edge
        LinearProgressIndicator(
            progress = { progressFraction },
            color = EthioEmerald,
            trackColor = Color.White.copy(alpha = 0.22f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.5.dp),
        )
    }
}
