package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.media.MediaProcessor
import com.example.data.media.MusicPlayerState
import com.example.data.model.AppLanguage
import com.example.data.model.MediaKind
import com.example.data.model.MusicTrack
import com.example.data.model.Post
import com.example.data.model.PublicProfile
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.model.UserReport
import com.example.ui.components.AvatarView
import com.example.ui.components.Base64MediaImage
import com.example.ui.components.EmptyStateGlassCard
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.GlassModal
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraGreen
import com.example.ui.theme.MemoraOcean
import java.text.DateFormat

@Composable
fun AdminPanelScreen(
    currentUserId: String,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    usersState: UiState<List<PublicProfile>>,
    postsState: UiState<List<Post>>,
    storiesState: UiState<List<Story>>,
    tracksState: UiState<List<MusicTrack>>,
    reportsState: UiState<List<UserReport>>,
    playerState: MusicPlayerState,
    pendingUpload: MediaProcessor.Mp3UploadPayload?,
    isUploading: Boolean,
    uploadProgress: Float,
    uploadError: String?,
    isBusy: Boolean,
    onToggleSuspendUser: (PublicProfile) -> Unit,
    onDeleteUser: (PublicProfile) -> Unit,
    onDeletePost: (String) -> Unit,
    onDeleteStory: (String) -> Unit,
    onDismissReport: (String) -> Unit,
    onPickMp3Uri: (Uri) -> Unit,
    onCancelUpload: () -> Unit,
    onConfirmUpload: (String, String) -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onDeleteTrack: (MusicTrack) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var userSearch by remember { mutableStateOf("") }
    var mediaFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Photos, 2=Videos, 3=Stories

    var confirmDeleteUser by remember { mutableStateOf<PublicProfile?>(null) }
    var confirmDeletePostId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteStoryId by remember { mutableStateOf<String?>(null) }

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

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val stories = (storiesState as? UiState.Success)?.data.orEmpty()
    val tracks = (tracksState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val profileByUid = remember(users) { users.associateBy { it.uid } }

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
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.close,
                            tint = palette.inkPrimary
                        )
                    }
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MemoraGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = s.adminPanel,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LanguageTogglePill(language = language, onToggle = onToggleLanguage)
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "${s.adminTabUsers} (${users.size})",
                "${s.adminTabMedia} (${posts.size + stories.size})",
                "${s.adminTabMp3} (${tracks.size})",
                "${s.adminTabReports} (${reports.size})"
            ).forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("admin_tab_$idx"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MemoraOcean,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            // USERS TAB
            0 -> {
                GlassInput(
                    value = userSearch,
                    onValueChange = { userSearch = it },
                    label = s.searchUsersHint,
                    leadingIcon = Icons.Rounded.Search
                )
                Spacer(Modifier.height(10.dp))

                when (usersState) {
                    UiState.Loading -> GlassSkeletonCard()
                    is UiState.Error -> GlassCard { Text(usersState.message, color = MemoraDanger) }
                    is UiState.Success -> {
                        val q = userSearch.trim().lowercase()
                        val filtered = users.filter {
                            q.isEmpty() ||
                                it.username.lowercase().contains(q.removePrefix("@")) ||
                                it.displayName.lowercase().contains(q)
                        }
                        if (filtered.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                EmptyStateGlassCard(
                                    icon = Icons.Rounded.Group,
                                    title = s.adminUsersEmpty,
                                    description = s.discoverEmptyDesc,
                                    modifier = Modifier.widthIn(max = 520.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filtered, key = { it.uid }) { user ->
                                    val isSelf = user.uid == currentUserId
                                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AvatarView(user.displayName, user.avatarData, size = 44.dp)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = user.displayName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = palette.inkPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (user.suspended) {
                                                        Spacer(Modifier.width(8.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(50))
                                                                .background(MemoraDanger.copy(alpha = 0.16f))
                                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = s.suspendedBadge,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MemoraDanger
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = "@${user.username}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.inkSecondary
                                                )
                                            }
                                            if (!isSelf) {
                                                TextButton(
                                                    onClick = { onToggleSuspendUser(user) },
                                                    enabled = !isBusy
                                                ) {
                                                    Icon(
                                                        imageVector = if (user.suspended) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                                        contentDescription = null,
                                                        tint = if (user.suspended) MemoraGreen else MemoraOcean,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (user.suspended) s.unsuspendUser else s.suspendUser,
                                                        color = if (user.suspended) MemoraGreen else MemoraOcean
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { confirmDeleteUser = user },
                                                    enabled = !isBusy
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s.deleteUser, tint = MemoraDanger)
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

            // MEDIA TAB (Photos, Videos, Stories)
            1 -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(s.filterAll, s.filterPhotos, s.filterVideos, s.filterStories).forEachIndexed { i, lbl ->
                        FilterChip(
                            selected = mediaFilter == i,
                            onClick = { mediaFilter = i },
                            label = { Text(lbl) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MemoraOcean,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                val showPosts = when (mediaFilter) {
                    0 -> posts
                    1 -> posts.filter { it.mediaTypes.any { t -> t == MediaKind.PHOTO.name } }
                    2 -> posts.filter { it.mediaTypes.any { t -> t == MediaKind.VIDEO.name } }
                    else -> emptyList()
                }
                val showStories = if (mediaFilter == 0 || mediaFilter == 3) stories else emptyList()

                if (postsState is UiState.Loading && storiesState is UiState.Loading) {
                    GlassSkeletonCard()
                } else if (showPosts.isEmpty() && showStories.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = s.adminMediaEmpty,
                            description = s.exploreEmptyDesc,
                            modifier = Modifier.widthIn(max = 520.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(showPosts, key = { "post_${it.id}" }) { post ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Base64MediaImage(
                                        base64Data = post.mediaDataList.firstOrNull().orEmpty(),
                                        contentDescription = post.caption,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@${post.authorHandle} • ${post.audience}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MemoraOcean
                                        )
                                        Text(
                                            text = post.caption.ifBlank { post.mediaTypes.joinToString() },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { confirmDeletePostId = post.id }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = s.deletePost, tint = MemoraDanger)
                                    }
                                }
                            }
                        }

                        items(showStories, key = { "story_${it.id}" }) { story ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Base64MediaImage(
                                        base64Data = story.mediaData,
                                        contentDescription = story.caption,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@${story.authorHandle} • ${s.filterStories}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MemoraGreen
                                        )
                                        Text(
                                            text = story.caption.ifBlank { story.mediaType },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { confirmDeleteStoryId = story.id }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = s.deletePost, tint = MemoraDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // MP3 FILES TAB
            2 -> {
                GlassButton(
                    text = s.uploadMp3,
                    onClick = { mp3Picker.launch(arrayOf("audio/mpeg", "audio/*")) },
                    icon = Icons.Rounded.UploadFile,
                    modifier = Modifier.fillMaxWidth().testTag("admin_upload_mp3_button")
                )
                Spacer(Modifier.height(10.dp))

                if (tracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = s.musicEmptyTitle,
                            description = s.musicEmptyDesc,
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
                            val isPlaying = playerState.currentTrack?.id == track.id && playerState.isPlaying
                            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { playWithNotificationPermission(track) }) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlaying) s.pauseLabel else s.playLabel,
                                            tint = MemoraOcean
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${track.artist.ifBlank { "MP3" }} • ${formatDurationMs(track.durationMs)} • ${formatFileSize(track.fileSizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteTrack(track) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = s.deleteTrack, tint = MemoraDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // REPORTS TAB
            else -> {
                when (reportsState) {
                    UiState.Loading -> GlassSkeletonCard()
                    is UiState.Error -> GlassCard { Text(reportsState.message, color = MemoraDanger) }
                    is UiState.Success -> {
                        if (reports.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                EmptyStateGlassCard(
                                    icon = Icons.Rounded.Flag,
                                    title = s.adminReportsEmpty,
                                    description = s.notifEmptyDesc,
                                    modifier = Modifier.widthIn(max = 520.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(reports, key = { it.id }) { report ->
                                    val target = profileByUid[report.targetUid]
                                    val reporter = profileByUid[report.reporterId]
                                    val timeStr = report.createdAt?.toDate()?.let {
                                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(it)
                                    }.orEmpty()

                                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                                        Text(
                                            text = "${s.reportedTarget}: ${target?.let { "${it.displayName} (@${it.username})" } ?: report.targetUid}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = "${s.reportedByLabel}: ${reporter?.let { "@${it.username}" } ?: report.reporterId}${if (timeStr.isNotBlank()) " • $timeStr" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = report.reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.inkPrimary
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (target != null && target.uid != currentUserId) {
                                                TextButton(onClick = { onToggleSuspendUser(target) }) {
                                                    Text(
                                                        text = if (target.suspended) s.unsuspendUser else s.suspendUser,
                                                        color = MemoraOcean
                                                    )
                                                }
                                            }
                                            TextButton(onClick = { onDismissReport(report.id) }) {
                                                Text(s.dismissReport, color = palette.inkSecondary)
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

    confirmDeleteUser?.let { target ->
        GlassModal(onDismiss = { confirmDeleteUser = null }) {
            Text(s.confirmActionTitle, style = MaterialTheme.typography.titleLarge, color = MemoraDanger)
            Spacer(Modifier.height(8.dp))
            Text("${s.confirmDeleteUserMsg} (@${target.username})", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(text = s.cancel, onClick = { confirmDeleteUser = null }, isPrimary = false, modifier = Modifier.weight(1f))
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        onDeleteUser(target)
                        confirmDeleteUser = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    confirmDeletePostId?.let { pid ->
        GlassModal(onDismiss = { confirmDeletePostId = null }) {
            Text(s.confirmActionTitle, style = MaterialTheme.typography.titleLarge, color = MemoraDanger)
            Spacer(Modifier.height(8.dp))
            Text(s.confirmDeleteMediaMsg, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(text = s.cancel, onClick = { confirmDeletePostId = null }, isPrimary = false, modifier = Modifier.weight(1f))
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        onDeletePost(pid)
                        confirmDeletePostId = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    confirmDeleteStoryId?.let { sid ->
        GlassModal(onDismiss = { confirmDeleteStoryId = null }) {
            Text(s.confirmActionTitle, style = MaterialTheme.typography.titleLarge, color = MemoraDanger)
            Spacer(Modifier.height(8.dp))
            Text(s.confirmDeleteMediaMsg, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(text = s.cancel, onClick = { confirmDeleteStoryId = null }, isPrimary = false, modifier = Modifier.weight(1f))
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        onDeleteStory(sid)
                        confirmDeleteStoryId = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
