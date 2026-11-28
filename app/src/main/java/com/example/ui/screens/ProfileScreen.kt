package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AudienceType
import com.example.data.model.MediaKind
import com.example.data.model.Post
import com.example.data.model.SharedAlbum
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.ui.components.AvatarView
import com.example.ui.components.Base64MediaImage
import com.example.ui.components.EmptyStateGlassCard
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.GlassModal
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraGreen
import com.example.ui.theme.MemoraOcean
import java.util.Calendar

@Composable
fun ProfileScreen(
    currentUser: UserAccount,
    postsState: UiState<List<Post>>,
    savedPostIds: Set<String>,
    friendsCount: Int,
    albums: List<SharedAlbum>,
    isSavingProfile: Boolean,
    onUpdateProfile: (displayName: String, bio: String, avatarUri: Uri?, coverUri: Uri?, onDone: () -> Unit) -> Unit,
    onOpenSettings: () -> Unit,
    onCreateClick: () -> Unit,
    onOpenAlbum: (SharedAlbum) -> Unit,
    onDeletePostPhoto: (Post, Int) -> Unit,
    contentPadding: PaddingValues
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditModal by remember { mutableStateOf(false) }
    var viewingPostId by remember { mutableStateOf<String?>(null) }

    val allVisiblePosts = (postsState as? UiState.Success)?.data.orEmpty()
    val myPosts = remember(allVisiblePosts, currentUser.uid) {
        allVisiblePosts.filter { it.authorId == currentUser.uid }
    }
    val myVideos = remember(myPosts) {
        myPosts.filter { post -> post.mediaTypes.any { it == MediaKind.VIDEO.name } }
    }
    val savedPosts = remember(allVisiblePosts, savedPostIds) {
        allVisiblePosts.filter { savedPostIds.contains(it.id) }
    }
    val privatePosts = remember(myPosts) {
        myPosts.filter { it.audience == AudienceType.PRIVATE.name }
    }

    // Real "On this day" memories from past months/years
    val onThisDayPosts = remember(myPosts) {
        val today = Calendar.getInstance()
        val tMonth = today.get(Calendar.MONTH)
        val tDay = today.get(Calendar.DAY_OF_MONTH)
        val tYear = today.get(Calendar.YEAR)
        myPosts.filter { post ->
            val ts = post.createdAt ?: return@filter false
            val cal = Calendar.getInstance().apply { timeInMillis = ts.seconds * 1000L }
            val sameDay = cal.get(Calendar.DAY_OF_MONTH) == tDay
            val olderMonthOrYear = cal.get(Calendar.YEAR) < tYear ||
                (cal.get(Calendar.YEAR) == tYear && cal.get(Calendar.MONTH) < tMonth)
            sameDay && olderMonthOrYear
        }
    }

    val tabs = listOf(s.tabPosts, s.tabVideos, s.tabAlbums, s.tabSaved, s.tabPrivate)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp,
            start = 14.dp,
            end = 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card
        item {
            GlassCard(shape = RoundedCornerShape(28.dp), contentPadding = PaddingValues(0.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Cover banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .background(MemoraBrandGradient)
                    ) {
                        if (currentUser.coverData.isNotBlank()) {
                            Base64MediaImage(
                                base64Data = currentUser.coverData,
                                contentDescription = "Cover",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .testTag("profile_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = s.settings, tint = Color.White)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 82.dp, start = 18.dp, end = 18.dp, bottom = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .border(3.dp, palette.glassSurfaceStrong, CircleShape)
                                    .clip(CircleShape)
                            ) {
                                AvatarView(
                                    displayName = currentUser.displayName,
                                    avatarBase64 = currentUser.avatarData,
                                    size = 84.dp
                                )
                            }
                            GlassButton(
                                text = s.editProfile,
                                onClick = { showEditModal = true },
                                icon = Icons.Rounded.Edit,
                                isPrimary = false,
                                modifier = Modifier.testTag("edit_profile_button")
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = currentUser.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "@${currentUser.username}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MemoraOcean
                        )
                        if (currentUser.bio.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = currentUser.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ProfileStatItem(myPosts.size.toString(), s.postsLabel)
                            ProfileStatItem(friendsCount.toString(), s.friendsCountLabel)
                            ProfileStatItem(albums.size.toString(), s.albumsLabel)
                        }
                    }
                }
            }
        }

        // On This Day Memories
        item {
            GlassCard(shape = RoundedCornerShape(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MemoraOcean)
                    Spacer(Modifier.width(8.dp))
                    Text(s.onThisDayTitle, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                }
                Spacer(Modifier.height(8.dp))
                if (onThisDayPosts.isEmpty()) {
                    Text(
                        text = s.onThisDayEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        onThisDayPosts.forEach { memory ->
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { viewingPostId = memory.id }
                            ) {
                                Base64MediaImage(
                                    base64Data = memory.mediaDataList.firstOrNull().orEmpty(),
                                    contentDescription = memory.caption,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MemoraOcean,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> ProfilePostGridSection(
                posts = myPosts,
                emptyIcon = Icons.Rounded.PhotoLibrary,
                emptyTitle = s.tabPosts,
                emptyDesc = s.profilePostsEmpty,
                ctaLabel = s.createFirstMoment,
                onCta = onCreateClick,
                onSelectPost = { viewingPostId = it.id }
            )
            1 -> ProfilePostGridSection(
                posts = myVideos,
                emptyIcon = Icons.Rounded.Videocam,
                emptyTitle = s.tabVideos,
                emptyDesc = s.profileVideosEmpty,
                ctaLabel = s.createFirstMoment,
                onCta = onCreateClick,
                onSelectPost = { viewingPostId = it.id }
            )
            2 -> {
                if (albums.isEmpty()) {
                    item {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.Collections,
                            title = s.albumsEmptyTitle,
                            description = s.albumsEmptyDesc
                        )
                    }
                } else {
                    items(albums, key = { it.id }) { album ->
                        GlassCard(onClick = { onOpenAlbum(album) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MemoraOcean.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (album.coverData.isNotBlank()) {
                                        Base64MediaImage(album.coverData, album.title, Modifier.fillMaxSize())
                                    } else {
                                        Icon(Icons.Rounded.Collections, contentDescription = null, tint = MemoraOcean)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(album.title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                                    Text("${album.itemCount} items", style = MaterialTheme.typography.bodySmall, color = MemoraGreen)
                                }
                            }
                        }
                    }
                }
            }
            3 -> ProfilePostGridSection(
                posts = savedPosts,
                emptyIcon = Icons.Rounded.Bookmark,
                emptyTitle = s.tabSaved,
                emptyDesc = s.profileSavedEmpty,
                ctaLabel = null,
                onCta = null,
                onSelectPost = { viewingPostId = it.id }
            )
            4 -> ProfilePostGridSection(
                posts = privatePosts,
                emptyIcon = Icons.Rounded.Lock,
                emptyTitle = s.tabPrivate,
                emptyDesc = s.profilePrivateEmpty,
                ctaLabel = s.createFirstMoment,
                onCta = onCreateClick,
                onSelectPost = { viewingPostId = it.id }
            )
        }
    }

    if (showEditModal) {
        EditProfileModal(
            currentUser = currentUser,
            isBusy = isSavingProfile,
            onDismiss = { showEditModal = false },
            onSave = { name, bio, avatarUri, coverUri ->
                onUpdateProfile(name, bio, avatarUri, coverUri) { showEditModal = false }
            }
        )
    }

    val activeViewerPost = viewingPostId?.let { id -> allVisiblePosts.firstOrNull { it.id == id } }
    if (activeViewerPost != null) {
        FullScreenPostViewerDialog(
            post = activeViewerPost,
            isOwner = activeViewerPost.authorId == currentUser.uid,
            onDeletePhotoAt = { idx -> onDeletePostPhoto(activeViewerPost, idx) },
            onDismiss = { viewingPostId = null }
        )
    }
}

@Composable
private fun ProfileStatItem(value: String, label: String) {
    val palette = LocalMemoraColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.ProfilePostGridSection(
    posts: List<Post>,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    emptyTitle: String,
    emptyDesc: String,
    ctaLabel: String?,
    onCta: (() -> Unit)?,
    onSelectPost: (Post) -> Unit
) {
    if (posts.isEmpty()) {
        item {
            EmptyStateGlassCard(
                icon = emptyIcon,
                title = emptyTitle,
                description = emptyDesc,
                actionLabel = ctaLabel,
                onAction = onCta
            )
        }
    } else {
        val rows = posts.chunked(3)
        items(rows) { rowPosts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowPosts.forEach { post ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPost(post) }
                    ) {
                        Base64MediaImage(
                            base64Data = post.mediaDataList.firstOrNull().orEmpty(),
                            contentDescription = post.caption,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (post.mediaTypes.firstOrNull() == MediaKind.VIDEO.name) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp)
                            )
                        }
                    }
                }
                repeat(3 - rowPosts.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun EditProfileModal(
    currentUser: UserAccount,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (displayName: String, bio: String, avatarUri: Uri?, coverUri: Uri?) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var displayName by remember { mutableStateOf(currentUser.displayName) }
    var bio by remember { mutableStateOf(currentUser.bio) }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) avatarUri = it
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) coverUri = it
    }

    GlassModal(onDismiss = onDismiss) {
        Text(s.editProfile, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (avatarUri != null) {
                AsyncImage(
                    model = avatarUri,
                    contentDescription = null,
                    modifier = Modifier.size(54.dp).clip(CircleShape)
                )
            } else {
                AvatarView(currentUser.displayName, currentUser.avatarData, size = 54.dp)
            }
            GlassButton(
                text = s.changeAvatar,
                onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                isPrimary = false,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        GlassButton(
            text = s.changeCover,
            onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            isPrimary = false,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        GlassInput(value = displayName, onValueChange = { displayName = it.take(50) }, label = s.displayNameLabel)
        Spacer(Modifier.height(10.dp))
        GlassInput(value = bio, onValueChange = { bio = it.take(200) }, label = s.bioLabel, singleLine = false, maxLines = 3)

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassButton(text = s.cancel, onClick = onDismiss, isPrimary = false, modifier = Modifier.weight(1f))
            GlassButton(
                text = s.saveChanges,
                isLoading = isBusy,
                enabled = displayName.isNotBlank() && !isBusy,
                onClick = { onSave(displayName, bio, avatarUri, coverUri) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
