package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.media.MediaProcessor
import com.example.data.media.MusicPlayerState
import com.example.data.model.AppLanguage
import com.example.data.model.MusicRepeatMode
import com.example.data.model.MusicTrack
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateGlassCard
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.GlassModal
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraOcean
import java.util.Locale

@Composable
fun MusicLibraryScreen(
    isAdmin: Boolean,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    tracksState: UiState<List<MusicTrack>>,
    playerState: MusicPlayerState,
    pendingUpload: MediaProcessor.Mp3UploadPayload?,
    isUploading: Boolean,
    uploadProgress: Float,
    uploadError: String?,
    onPickMp3Uri: (Uri) -> Unit,
    onCancelUpload: () -> Unit,
    onConfirmUpload: (title: String, artist: String) -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onDeleteTrack: (MusicTrack) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val context = LocalContext.current

    BackHandler(onBack = onBack)

    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun playWithNotificationPermission(track: MusicTrack) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotificationPermission) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        onPlayTrack(track)
    }

    val mp3Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onPickMp3Uri(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            strongSurface = true,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("music_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.close,
                            tint = palette.inkPrimary
                        )
                    }
                    Text(
                        text = s.musicLibrary,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                    if (isAdmin) {
                        GlassButton(
                            text = s.uploadMp3,
                            onClick = { mp3Picker.launch(arrayOf("audio/mpeg", "audio/*")) },
                            icon = Icons.Rounded.UploadFile,
                            modifier = Modifier.testTag("music_upload_button")
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        playerState.currentTrack?.let { active ->
            NowPlayingCard(
                track = active,
                playerState = playerState,
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onPrevious = onPrevious,
                onNext = onNext,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeatMode = onCycleRepeatMode
            )
            Spacer(Modifier.height(12.dp))
        }

        when (tracksState) {
            UiState.Loading -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassSkeletonCard()
                    GlassSkeletonCard()
                }
            }

            is UiState.Error -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(tracksState.message, color = MemoraDanger, style = MaterialTheme.typography.bodyMedium)
                }
            }

            is UiState.Success -> {
                val tracks = tracksState.data
                if (tracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = s.musicEmptyTitle,
                            description = s.musicEmptyDesc,
                            actionLabel = if (isAdmin) s.uploadMp3 else null,
                            onAction = if (isAdmin) {
                                { mp3Picker.launch(arrayOf("audio/mpeg", "audio/*")) }
                            } else null,
                            modifier = Modifier.widthIn(max = 520.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(tracks, key = { it.id }) { track ->
                            val isCurrent = playerState.currentTrack?.id == track.id
                            val isPlayingThis = isCurrent && playerState.isPlaying
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                strongSurface = isCurrent,
                                onClick = { playWithNotificationPermission(track) },
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isCurrent) MemoraBrandGradient
                                                else androidx.compose.ui.graphics.SolidColor(MemoraOcean.copy(alpha = 0.14f))
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isCurrent && playerState.isLoadingTrack) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = Color.White,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlayingThis) s.pauseLabel else s.playLabel,
                                                tint = if (isCurrent) Color.White else MemoraOcean
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = buildString {
                                            if (track.artist.isNotBlank()) {
                                                append(track.artist)
                                                append(" • ")
                                            }
                                            append(formatDurationMs(track.durationMs))
                                            append(" • ")
                                            append(formatFileSize(track.fileSizeBytes))
                                        }
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isAdmin) {
                                        IconButton(
                                            onClick = { onDeleteTrack(track) },
                                            modifier = Modifier.testTag("delete_track_${track.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = s.deleteTrack,
                                                tint = MemoraDanger
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingUpload != null) {
        Mp3UploadDialog(
            payload = pendingUpload,
            isUploading = isUploading,
            progress = uploadProgress,
            uploadError = uploadError,
            onDismiss = onCancelUpload,
            onConfirm = onConfirmUpload
        )
    }
}

@Composable
private fun NowPlayingCard(
    track: MusicTrack,
    playerState: MusicPlayerState,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val totalMs = playerState.durationMs.coerceAtLeast(1L)
    val fraction = (playerState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        strongSurface = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MemoraBrandGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.nowPlaying,
                    style = MaterialTheme.typography.labelSmall,
                    color = MemoraOcean
                )
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (track.artist.isNotBlank()) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Slider(
            value = fraction,
            onValueChange = { pct -> onSeekTo((pct * totalMs).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = MemoraOcean,
                activeTrackColor = MemoraOcean
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDurationMs(playerState.positionMs),
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )
            Text(
                text = formatDurationMs(playerState.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )
        }

        Spacer(Modifier.height(6.dp))
        val repeatIcon = if (playerState.repeatMode == MusicRepeatMode.ONE) {
            Icons.Rounded.RepeatOne
        } else {
            Icons.Rounded.Repeat
        }
        val repeatLabel = when (playerState.repeatMode) {
            MusicRepeatMode.OFF -> s.repeatOffLabel
            MusicRepeatMode.ALL -> s.repeatAllLabel
            MusicRepeatMode.ONE -> s.repeatOneLabel
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier.testTag("music_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = s.shuffleModeLabel,
                    tint = if (playerState.shuffleEnabled) MemoraOcean else palette.inkSecondary.copy(alpha = 0.6f)
                )
            }
            IconButton(onClick = onPrevious) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = s.previousTrack, tint = palette.inkPrimary)
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MemoraBrandGradient),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) s.pauseLabel else s.playLabel,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = s.nextTrack, tint = palette.inkPrimary)
            }
            IconButton(
                onClick = onCycleRepeatMode,
                modifier = Modifier.testTag("music_repeat_button")
            ) {
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = repeatLabel,
                    tint = if (playerState.repeatMode != MusicRepeatMode.OFF) MemoraOcean else palette.inkSecondary.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
fun Mp3UploadDialog(
    payload: MediaProcessor.Mp3UploadPayload,
    isUploading: Boolean,
    progress: Float,
    uploadError: String?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, artist: String) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var title by remember(payload) { mutableStateOf(payload.title) }
    var artist by remember(payload) { mutableStateOf(payload.artist) }

    GlassModal(onDismiss = { if (!isUploading) onDismiss() }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.uploadMp3, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            if (!isUploading) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkPrimary)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${formatDurationMs(payload.durationMs)} • ${formatFileSize(payload.fileSizeBytes)}",
            style = MaterialTheme.typography.labelMedium,
            color = MemoraOcean
        )
        Spacer(Modifier.height(12.dp))
        GlassInput(
            value = title,
            onValueChange = { title = it.take(80) },
            label = s.mp3TitleLabel,
            modifier = Modifier.testTag("mp3_title_input")
        )
        Spacer(Modifier.height(10.dp))
        GlassInput(
            value = artist,
            onValueChange = { artist = it.take(60) },
            label = s.mp3ArtistLabel,
            modifier = Modifier.testTag("mp3_artist_input")
        )

        if (!uploadError.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MemoraDanger.copy(alpha = 0.14f))
                    .padding(10.dp)
                    .testTag("mp3_upload_error_banner")
            ) {
                Text(
                    text = uploadError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MemoraDanger
                )
            }
        }

        if (isUploading) {
            Spacer(Modifier.height(14.dp))
            Text(s.uploadingMp3, style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                color = MemoraOcean
            )
        }

        Spacer(Modifier.height(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                text = s.cancel,
                onClick = onDismiss,
                isPrimary = false,
                enabled = !isUploading,
                modifier = Modifier.weight(1f)
            )
            GlassButton(
                text = if (uploadError != null) s.retry else s.uploadMp3,
                onClick = { onConfirm(title, artist) },
                isLoading = isUploading,
                enabled = title.isNotBlank() && !isUploading,
                modifier = Modifier.weight(1f).testTag("confirm_mp3_upload_button")
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) String.format(Locale.US, "%.1f MB", kb / 1024.0)
    else String.format(Locale.US, "%.0f KB", kb)
}
