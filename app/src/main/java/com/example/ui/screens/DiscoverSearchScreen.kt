package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.EthioCategories
import com.example.data.model.SoundTrack
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.VerifiedUsernameRow
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.AddisGold
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.HabeshaCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.EthioTikViewModel

@Composable
fun DiscoverSearchScreen(
    viewModel: EthioTikViewModel,
    initialQuery: String,
    onOpenCreatorProfile: (String) -> Unit,
    onUseSoundInCreate: (SoundTrack) -> Unit,
    onNavigateLive: () -> Unit,
    onPlayVideoInFeed: () -> Unit,
) {
    var searchQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showAddSoundDialog by remember { mutableStateOf(false) }

    val videosState by viewModel.publicVideosState.collectAsStateWithLifecycle()
    val creators by viewModel.publicCreators.collectAsStateWithLifecycle()
    val following by viewModel.followingList.collectAsStateWithLifecycle()
    val sounds by viewModel.sounds.collectAsStateWithLifecycle()
    val liveSessions by viewModel.activeLiveSessions.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    val followedIds = remember(following) { following.map { it.targetUserId }.toSet() }
    val allVideos = (videosState as? UiState.Success)?.data ?: emptyList()

    val normalizedQuery = searchQuery.trim().removePrefix("#").lowercase()

    val filteredVideos = remember(allVideos, normalizedQuery, selectedCategory) {
        allVideos.filter { v ->
            val catMatch = selectedCategory == null || v.category.equals(selectedCategory, ignoreCase = true)
            val queryMatch = normalizedQuery.isBlank() ||
                v.caption.lowercase().contains(normalizedQuery) ||
                v.creatorUsername.lowercase().contains(normalizedQuery) ||
                v.soundTitle.lowercase().contains(normalizedQuery) ||
                v.hashtags.any { it.lowercase().contains(normalizedQuery) }
            catMatch && queryMatch
        }
    }

    val filteredCreators = remember(creators, normalizedQuery) {
        creators.filter { c ->
            normalizedQuery.isBlank() ||
                c.username.lowercase().contains(normalizedQuery) ||
                c.displayName.lowercase().contains(normalizedQuery) ||
                c.category.lowercase().contains(normalizedQuery)
        }
    }

    val filteredSounds = remember(sounds, normalizedQuery, selectedCategory) {
        sounds.filter { s ->
            val catMatch = selectedCategory == null || s.category.equals(selectedCategory, ignoreCase = true)
            val queryMatch = normalizedQuery.isBlank() ||
                s.title.lowercase().contains(normalizedQuery) ||
                s.artist.lowercase().contains(normalizedQuery)
            catMatch && queryMatch
        }
    }

    val trendingHashtags = remember(allVideos) {
        allVideos.flatMap { it.hashtags }
            .groupingBy { it.lowercase() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(12)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Search Input Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Discover & Search",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search videos, @creators, #hashtags, sounds...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotBlank()) viewModel.saveSearchQuery(searchQuery)
                                },
                            ) {
                                Icon(Icons.Filled.Tag, contentDescription = null, tint = AddisGold)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_search_input"),
                )
            }
        }

        // Featured Creator Hub Banner
        if (normalizedQuery.isBlank()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onNavigateLive),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_discover_banner_1796073728745),
                        contentDescription = "Ethio Tik Creator Hub",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ObsidianVoid.copy(alpha = 0.85f), Color.Transparent),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = HabeshaCrimson,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "ETHIO CREATOR HUB",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = "Explore LIVE Stages\n& Trending Sounds",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "${liveSessions.size} active LIVE rooms  •  ${allVideos.size} videos",
                            style = MaterialTheme.typography.bodySmall,
                            color = AddisGold,
                        )
                    }
                }
            }
        }

        // Recent Searches (Room)
        if (recentSearches.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Recent Searches", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { viewModel.clearSearchHistory() }) {
                            Text("Clear")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentSearches, key = { it.query }) { item ->
                            FilterChip(
                                selected = searchQuery.equals(item.query, ignoreCase = true),
                                onClick = { searchQuery = item.query },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(item.query) },
                            )
                        }
                    }
                }
            }
        }

        // Category Filter Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") },
                    )
                }
                items(EthioCategories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        },
                        label = { Text(cat) },
                    )
                }
            }
        }

        // Trending Hashtags
        if (trendingHashtags.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trending Hashtags", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(trendingHashtags, key = { it.key }) { (tag, count) ->
                            Surface(
                                onClick = {
                                    searchQuery = "#$tag"
                                    viewModel.saveSearchQuery("#$tag")
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.border(
                                    1.dp,
                                    AddisGold.copy(alpha = 0.3f),
                                    RoundedCornerShape(14.dp),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("#$tag", style = MaterialTheme.typography.labelLarge, color = AddisGold)
                                    Text(
                                        "$count",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active LIVE Streams
        if (liveSessions.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("LIVE Right Now", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onNavigateLive) { Text("Open LIVE Hub") }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(liveSessions, key = { it.id }) { session ->
                            Card(
                                onClick = onNavigateLive,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.width(210.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Surface(color = HabeshaCrimson, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text(
                                            "${session.viewerCount} watching",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EthioEmerald,
                                        )
                                    }
                                    Text(
                                        text = session.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "@${session.hostUsername} • ${session.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Music & Sound Library
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Music & Sound Library", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { showAddSoundDialog = true },
                    modifier = Modifier.testTag("add_sound_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Sound")
                }
            }
        }

        if (filteredSounds.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No sounds published yet. Tap 'Add Sound' to publish an original Ethio Tik sound track!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(filteredSounds.take(8), key = { it.id }) { sound ->
                SoundTrackCard(
                    sound = sound,
                    onUseSound = { onUseSoundInCreate(sound) },
                )
            }
        }

        // Creators Directory
        item {
            Text(
                text = "Creators (${filteredCreators.size})",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (filteredCreators.isEmpty()) {
            item {
                Text(
                    text = "No matching public creators found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(filteredCreators.take(10), key = { it.id }) { creator ->
                CreatorDiscoverRow(
                    creator = creator,
                    isMe = creator.userId == viewModel.currentUserId,
                    isFollowing = creator.userId in followedIds,
                    onOpen = { onOpenCreatorProfile(creator.userId) },
                    onToggleFollow = { viewModel.toggleFollow(creator) },
                )
            }
        }

        // Matching Videos
        item {
            Text(
                text = "Videos (${filteredVideos.size})",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (filteredVideos.isEmpty()) {
            item {
                Text(
                    text = "No matching videos yet. Record or publish a video from the Create tab!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(filteredVideos.take(15), key = { it.id }) { video ->
                DiscoverVideoCard(
                    video = video,
                    onClick = {
                        if (searchQuery.isNotBlank()) viewModel.saveSearchQuery(searchQuery)
                        onPlayVideoInFeed()
                    },
                )
            }
        }
    }

    if (showAddSoundDialog) {
        AddSoundDialog(
            onDismiss = { showAddSoundDialog = false },
            onAdd = { title, artist, cat, dur, bpm, url ->
                viewModel.addSoundTrack(title, artist, cat, dur, bpm, url) {
                    showAddSoundDialog = false
                }
            },
        )
    }
}

@Composable
private fun SoundTrackCard(
    sound: SoundTrack,
    onUseSound: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AddisGold.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = AddisGold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(sound.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${sound.artist} • ${sound.durationSec}s • ${sound.bpm} BPM • ${sound.usesCount} uses",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onUseSound,
                colors = ButtonDefaults.buttonColors(containerColor = EthioEmerald),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("Use", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun CreatorDiscoverRow(
    creator: UserProfile,
    isMe: Boolean,
    isFollowing: Boolean,
    onOpen: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CreatorAvatar(
                avatarUrl = creator.avatarUrl,
                displayName = creator.displayName,
                size = 46.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                VerifiedUsernameRow(username = creator.username, verified = creator.verified)
                Text(
                    text = "${creator.displayName} • ${formatCompactCount(creator.followersCount)} followers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!isMe) {
                Button(
                    onClick = onToggleFollow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFollowing) MaterialTheme.colorScheme.outline else EthioEmerald,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(if (isFollowing) "Following" else "Follow")
                }
            }
        }
    }
}

@Composable
private fun DiscoverVideoCard(
    video: VideoPost,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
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
                    .size(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(EthioEmerald.copy(alpha = 0.25f), HabeshaCrimson.copy(alpha = 0.25f)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = video.caption,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "@${video.creatorUsername} • ${video.category} • ${formatCompactCount(video.viewsCount)} views • ${formatCompactCount(video.likesCount)} likes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AddSoundDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, artist: String, category: String, durationSec: Long, bpm: Long, audioUrl: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Music") }
    var durationStr by remember { mutableStateOf("30") }
    var bpmStr by remember { mutableStateOf("112") }
    var audioUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Original Sound") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text("Sound Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { if (it.length <= 80) artist = it },
                    label = { Text("Artist / Creator") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter(Char::isDigit).take(3) },
                        label = { Text("Sec") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = bpmStr,
                        onValueChange = { bpmStr = it.filter(Char::isDigit).take(3) },
                        label = { Text("BPM") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = audioUrl,
                    onValueChange = { if (it.length <= 500) audioUrl = it },
                    label = { Text("Audio Stream URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        title,
                        artist,
                        category,
                        durationStr.toLongOrNull() ?: 30L,
                        bpmStr.toLongOrNull() ?: 110L,
                        audioUrl,
                    )
                },
            ) { Text("Publish Sound") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
