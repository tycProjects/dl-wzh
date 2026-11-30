package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.EthioCategories
import com.example.data.model.EthioLanguages
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.StatBadge
import com.example.ui.components.VerifiedUsernameRow
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.AddisGold
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.HabeshaCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.EthioTikViewModel

@Composable
fun ProfileScreen(
    viewModel: EthioTikViewModel,
    onNavigateCreatorStudio: () -> Unit,
    onNavigateWallet: () -> Unit,
    onNavigateLive: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateHelp: () -> Unit,
    onNavigateAdmin: () -> Unit,
    onOpenDraftInCreate: () -> Unit,
    onPlayVideoInFeed: () -> Unit,
) {
    val profile by viewModel.myProfile.collectAsStateWithLifecycle()
    val myVideos by viewModel.myVideos.collectAsStateWithLifecycle()
    val publicVideosState by viewModel.publicVideosState.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteVideoIds.collectAsStateWithLifecycle()
    val followingList by viewModel.followingList.collectAsStateWithLifecycle()
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showFollowingDialog by remember { mutableStateOf(false) }

    val allPublic = (publicVideosState as? UiState.Success)?.data ?: emptyList()
    val likedVideos = remember(allPublic, likedIds) { allPublic.filter { it.id in likedIds } }
    val savedVideos = remember(allPublic, favoriteIds) { allPublic.filter { it.id in favoriteIds } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onNavigateHelp,
                        modifier = Modifier.testTag("profile_help_button"),
                    ) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = "Help center")
                    }
                    IconButton(
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("profile_settings_button"),
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings and privacy")
                    }
                }
            }
        }

        // Profile Hero Card
        item {
            val current = profile
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CreatorAvatar(
                        avatarUrl = current?.avatarUrl ?: "",
                        displayName = current?.displayName ?: "Ethio Creator",
                        size = 80.dp,
                    )
                    Text(
                        text = current?.displayName ?: "Loading profile...",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    VerifiedUsernameRow(
                        username = current?.username ?: "creator",
                        verified = current?.verified == true,
                    )
                    Text(
                        text = current?.bio?.ifBlank { "Add a bio to tell Ethiopia about your content." } ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    // Stats Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatBadge(
                            value = formatCompactCount(current?.followingCount ?: followingList.size.toLong()),
                            label = "Following",
                            onClick = { showFollowingDialog = true },
                        )
                        StatBadge(
                            value = formatCompactCount(current?.followersCount ?: 0L),
                            label = "Followers",
                        )
                        StatBadge(
                            value = formatCompactCount(current?.likesCount ?: 0L),
                            label = "Likes",
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showEditDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = EthioEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_profile_button"),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Profile", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onNavigateCreatorStudio,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_creator_studio_button"),
                        ) {
                            Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Studio")
                        }
                    }
                }
            }
        }

        // Quick Creator Tools Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    ProfileToolChip(
                        icon = Icons.Filled.Analytics,
                        title = "Creator Studio",
                        accent = EthioEmerald,
                        testTag = "tool_creator_studio",
                        onClick = onNavigateCreatorStudio,
                    )
                }
                item {
                    ProfileToolChip(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = "Wallet",
                        accent = AddisGold,
                        testTag = "tool_wallet",
                        onClick = onNavigateWallet,
                    )
                }
                item {
                    ProfileToolChip(
                        icon = Icons.Filled.LiveTv,
                        title = "Go LIVE",
                        accent = HabeshaCrimson,
                        testTag = "tool_go_live",
                        onClick = onNavigateLive,
                    )
                }
                if (viewModel.isAdminUser) {
                    item {
                        ProfileToolChip(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = "Admin Panel",
                            accent = AddisGold,
                            testTag = "tool_admin_panel",
                            onClick = onNavigateAdmin,
                        )
                    }
                }
            }
        }

        // Content Tabs: Videos | Likes | Saved | Drafts
        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = EthioEmerald,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Videos (${myVideos.size})") },
                    icon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Likes (${likedVideos.size})") },
                    icon = { Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Saved (${savedVideos.size})") },
                    icon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Drafts (${drafts.size})") },
                    icon = { Icon(Icons.Filled.Drafts, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (myVideos.isEmpty()) {
                    item {
                        EmptyProfileTabHint("You haven't published any videos yet. Tap the + tab to record or publish!")
                    }
                } else {
                    items(myVideos, key = { it.id }) { video ->
                        ProfileVideoRow(
                            video = video,
                            canDelete = true,
                            onPlay = onPlayVideoInFeed,
                            onDelete = { viewModel.deleteVideo(video.id) },
                        )
                    }
                }
            }

            1 -> {
                if (likedVideos.isEmpty()) {
                    item { EmptyProfileTabHint("Videos you like in the feed will show up here.") }
                } else {
                    items(likedVideos, key = { it.id }) { video ->
                        ProfileVideoRow(video = video, canDelete = false, onPlay = onPlayVideoInFeed, onDelete = {})
                    }
                }
            }

            2 -> {
                if (savedVideos.isEmpty()) {
                    item { EmptyProfileTabHint("Bookmark videos to watch or reference later.") }
                } else {
                    items(savedVideos, key = { it.id }) { video ->
                        ProfileVideoRow(video = video, canDelete = false, onPlay = onPlayVideoInFeed, onDelete = {})
                    }
                }
            }

            3 -> {
                if (drafts.isEmpty()) {
                    item { EmptyProfileTabHint("No offline drafts saved.") }
                } else {
                    items(drafts, key = { it.id }) { draft ->
                        Surface(
                            onClick = {
                                viewModel.setDraftForEditor(draft)
                                onOpenDraftInCreate()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Filled.Drafts, contentDescription = null, tint = AddisGold)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(draft.caption.ifBlank { "Untitled Draft" }, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${draft.category} • ${draft.filterName} • ${draft.durationSec}s",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteDraft(draft.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete draft", tint = HabeshaCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Profile Dialog
    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile!!,
            onDismiss = { showEditDialog = false },
            onSave = { username, displayName, bio, language, category, visibility ->
                viewModel.updateProfile(username, displayName, bio, language, category, visibility) {
                    showEditDialog = false
                }
            },
        )
    }

    // Following List Dialog
    if (showFollowingDialog) {
        AlertDialog(
            onDismissRequest = { showFollowingDialog = false },
            title = { Text("Following (${followingList.size})") },
            text = {
                if (followingList.isEmpty()) {
                    Text("You are not following anyone yet. Discover creators to follow!")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(followingList, key = { it.id }) { rel ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CreatorAvatar(rel.targetAvatarUrl, rel.targetDisplayName, size = 36.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rel.targetDisplayName, style = MaterialTheme.typography.titleSmall)
                                    Text("@${rel.targetUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFollowingDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun ProfileToolChip(
    icon: ImageVector,
    title: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ProfileVideoRow(
    video: VideoPost,
    canDelete: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(EthioEmerald.copy(alpha = 0.28f), AddisGold.copy(alpha = 0.25f)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(video.caption, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${formatCompactCount(video.viewsCount)} views • ${formatCompactCount(video.likesCount)} likes • ${video.visibility}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete video", tint = HabeshaCrimson)
                }
            }
        }
    }
}

@Composable
private fun EmptyProfileTabHint(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit,
) {
    var username by remember { mutableStateOf(profile.username) }
    var displayName by remember { mutableStateOf(profile.displayName) }
    var bio by remember { mutableStateOf(profile.bio) }
    var language by remember { mutableStateOf(profile.language) }
    var category by remember { mutableStateOf(profile.category) }
    var visibility by remember { mutableStateOf(profile.visibility) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 30) username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 60) displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 220) bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EthioLanguages) { (code, label) ->
                        FilterChip(
                            selected = language == code,
                            onClick = { language = code },
                            label = { Text(label) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EthioCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(username, displayName, bio, language, category, visibility) },
                modifier = Modifier.testTag("save_profile_button"),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
