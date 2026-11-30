package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.UiState
import com.example.data.model.VideoComment
import com.example.data.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.EthioVideoPlayer
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.AddisGold
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.HabeshaCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.EthioTikViewModel
import com.example.viewmodel.FeedTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: EthioTikViewModel,
    onNavigateCreate: () -> Unit,
    onNavigateSearch: (String) -> Unit,
    onNavigateLive: () -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val feedState by viewModel.feedVideos.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedFeedTab.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteVideoIds.collectAsStateWithLifecycle()
    val followingList by viewModel.followingList.collectAsStateWithLifecycle()
    val liveSessions by viewModel.activeLiveSessions.collectAsStateWithLifecycle()
    val activeCommentVideoId by viewModel.activeCommentVideoId.collectAsStateWithLifecycle()
    val commentsState by viewModel.activeComments.collectAsStateWithLifecycle()

    var reportVideoTarget by remember { mutableStateOf<VideoPost?>(null) }

    val followedIds = remember(followingList) { followingList.map { it.targetUserId }.toSet() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
    ) {
        when (val state = feedState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = EthioEmerald)
                        Text(
                            "Loading Ethio Tik feed...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Feed Sync Issue",
                            style = MaterialTheme.typography.titleLarge,
                            color = HabeshaCrimson,
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            is UiState.Success -> {
                val videos = state.data
                if (videos.isEmpty()) {
                    EmptyFeedLaunchpad(
                        tab = selectedTab,
                        onNavigateCreate = onNavigateCreate,
                        onSwitchToForYou = { viewModel.selectFeedTab(FeedTab.FOR_YOU) },
                        onNavigateDiscover = { onNavigateSearch("") },
                    )
                } else {
                    val pagerState = rememberPagerState(pageCount = { videos.size })
                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0, // Memory-efficient for 2GB RAM devices
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("video_vertical_pager"),
                    ) { page ->
                        val video = videos[page]
                        val isLiked = video.id in likedIds
                        val isSaved = video.id in favoriteIds
                        val isFollowing = video.creatorId in followedIds
                        val isOwnVideo = video.creatorId == viewModel.currentUserId

                        VideoFeedPage(
                            video = video,
                            isActivePage = pagerState.currentPage == page,
                            isLiked = isLiked,
                            isSaved = isSaved,
                            isFollowing = isFollowing,
                            isOwnVideo = isOwnVideo,
                            onLikeClick = { viewModel.toggleLike(video) },
                            onCommentClick = { viewModel.openComments(video.id) },
                            onBookmarkClick = { viewModel.toggleFavorite(video) },
                            onShareClick = {
                                viewModel.recordShare(video.id)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Watch @${video.creatorUsername} on Ethio Tik: ${video.caption}",
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Ethio Tik Video"))
                            },
                            onFollowClick = { viewModel.toggleFollowByVideo(video) },
                            onCreatorClick = { onOpenCreatorProfile(video.creatorId) },
                            onHashtagClick = { tag -> onNavigateSearch("#$tag") },
                            onReportClick = { reportVideoTarget = video },
                            onWatchProgress = { watched, total ->
                                viewModel.recordWatchTelemetry(video, watched, total)
                            },
                        )
                    }
                }
            }
        }

        // Top Floating Feed Header (LIVE | For You / Following / Friends | Search)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = onNavigateLive,
                shape = RoundedCornerShape(20.dp),
                color = if (liveSessions.isNotEmpty()) HabeshaCrimson else Color.Black.copy(alpha = 0.45f),
                modifier = Modifier.testTag("feed_live_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = stringResource(R.string.cd_live),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (liveSessions.isNotEmpty()) "LIVE ${liveSessions.size}" else "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FeedTab.entries.forEach { tab ->
                    val active = selectedTab == tab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { viewModel.selectFeedTab(tab) }
                            .padding(vertical = 4.dp)
                            .testTag("feed_tab_${tab.name.lowercase()}"),
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(if (active) 24.dp else 0.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(EthioEmerald),
                        )
                    }
                }
            }

            IconButton(
                onClick = { onNavigateSearch("") },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .testTag("feed_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = Color.White,
                )
            }
        }
    }

    // Comments Bottom Sheet
    val commentVideo = (feedState as? UiState.Success)?.data?.firstOrNull { it.id == activeCommentVideoId }
    if (activeCommentVideoId != null && commentVideo != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draftComment by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { viewModel.openComments(null) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = "${formatCompactCount(commentVideo.commentsCount)} Comments",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 12.dp),
                )

                when (val cState = commentsState) {
                    is UiState.Loading -> {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = EthioEmerald)
                        }
                    }

                    is UiState.Error -> {
                        Text(
                            text = cState.message,
                            color = HabeshaCrimson,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }

                    is UiState.Success -> {
                        val list = cState.data
                        if (list.isEmpty()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Be the first to drop a comment!",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 6.dp),
                            ) {
                                items(list, key = { it.id }) { comment ->
                                    CommentRow(
                                        comment = comment,
                                        onLike = { viewModel.likeComment(commentVideo.id, comment.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draftComment,
                        onValueChange = { if (it.length <= 500) draftComment = it },
                        placeholder = { Text("Add a comment...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("comment_input_field"),
                    )
                    IconButton(
                        onClick = {
                            if (draftComment.isNotBlank()) {
                                val textToSend = draftComment
                                viewModel.postComment(commentVideo, textToSend) {
                                    draftComment = ""
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(EthioEmerald)
                            .testTag("send_comment_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Post comment",
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }

    // Report Video Dialog
    reportVideoTarget?.let { target ->
        ReportContentDialog(
            targetLabel = "Video by @${target.creatorUsername}",
            onDismiss = { reportVideoTarget = null },
            onSubmit = { reason, details ->
                viewModel.submitReport("video", target.id, reason, details) {
                    reportVideoTarget = null
                }
            },
        )
    }
}

@Composable
private fun VideoFeedPage(
    video: VideoPost,
    isActivePage: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    isOwnVideo: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit,
    onFollowClick: () -> Unit,
    onCreatorClick: () -> Unit,
    onHashtagClick: (String) -> Unit,
    onReportClick: () -> Unit,
    onWatchProgress: (Long, Long) -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "disc")
    val discRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "discRotation",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        EthioVideoPlayer(
            videoUrl = video.videoUrl,
            filterName = video.filterName,
            isActivePage = isActivePage,
            onDoubleTapLike = { if (!isLiked) onLikeClick() },
            onWatchProgress = onWatchProgress,
            modifier = Modifier.fillMaxSize(),
        )

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.88f)),
                    ),
                ),
        )

        // Right-Side Engagement Action Rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Creator Avatar + Follow badge
            Box(contentAlignment = Alignment.BottomCenter) {
                CreatorAvatar(
                    avatarUrl = video.creatorAvatarUrl,
                    displayName = video.creatorDisplayName,
                    size = 48.dp,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .clickable(onClick = onCreatorClick)
                        .testTag("feed_creator_avatar"),
                )
                if (!isOwnVideo) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isFollowing) EthioEmerald else HabeshaCrimson)
                            .clickable(onClick = onFollowClick)
                            .testTag("feed_follow_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_follow_creator),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            // Like
            FeedRailAction(
                icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                tint = if (isLiked) HabeshaCrimson else Color.White,
                label = formatCompactCount(video.likesCount),
                contentDescription = stringResource(R.string.cd_like_video),
                testTag = "feed_like_button",
                onClick = onLikeClick,
            )

            // Comment
            FeedRailAction(
                icon = Icons.Filled.ChatBubble,
                tint = Color.White,
                label = formatCompactCount(video.commentsCount),
                contentDescription = stringResource(R.string.cd_comment_video),
                testTag = "feed_comment_button",
                onClick = onCommentClick,
            )

            // Save / Favorite
            FeedRailAction(
                icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                tint = if (isSaved) AddisGold else Color.White,
                label = formatCompactCount(video.favoritesCount),
                contentDescription = stringResource(R.string.cd_bookmark_video),
                testTag = "feed_bookmark_button",
                onClick = onBookmarkClick,
            )

            // Share
            FeedRailAction(
                icon = Icons.Filled.Share,
                tint = Color.White,
                label = formatCompactCount(video.sharesCount),
                contentDescription = stringResource(R.string.cd_share_video),
                testTag = "feed_share_button",
                onClick = onShareClick,
            )

            // Report
            IconButton(
                onClick = onReportClick,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("feed_report_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = "Report video",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp),
                )
            }

            // Spinning Sound Disc
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .rotate(if (isActivePage) discRotation else 0f)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1F2B))
                    .border(2.dp, AddisGold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = "Sound track",
                    tint = AddisGold,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Bottom-Left Metadata Overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clickable(onClick = onCreatorClick),
            ) {
                Text(
                    text = "@${video.creatorUsername}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EthioEmerald.copy(alpha = 0.25f),
                ) {
                    Text(
                        text = video.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = EthioEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = video.caption,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            if (video.hashtags.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(video.hashtags) { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelMedium,
                            color = AddisGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { onHashtagClick(tag) },
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${video.soundTitle}  •  ${formatCompactCount(video.viewsCount)} views",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FeedRailAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
    }
}

@Composable
private fun CommentRow(
    comment: VideoComment,
    onLike: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CreatorAvatar(
            avatarUrl = comment.authorAvatarUrl,
            displayName = comment.authorUsername,
            size = 36.dp,
            ringGradient = false,
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "@${comment.authorUsername}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatRelativeTimestamp(comment.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(onClick = onLike)
                .padding(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.FavoriteBorder,
                contentDescription = "Like comment",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = formatCompactCount(comment.likesCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyFeedLaunchpad(
    tab: FeedTab,
    onNavigateCreate: () -> Unit,
    onSwitchToForYou: () -> Unit,
    onNavigateDiscover: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(EthioEmerald.copy(alpha = 0.22f), AddisGold.copy(alpha = 0.22f))),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Videocam,
                contentDescription = null,
                tint = EthioEmerald,
                modifier = Modifier.size(42.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = when (tab) {
                FeedTab.FOR_YOU -> stringResource(R.string.empty_feed_title)
                FeedTab.FOLLOWING -> "No Following Videos Yet"
                FeedTab.FRIENDS -> "No Friends Activity Yet"
            },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = Color.White,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = when (tab) {
                FeedTab.FOR_YOU -> stringResource(R.string.empty_feed_subtitle)
                FeedTab.FOLLOWING -> "Follow creators in Discover to populate your Following feed in real time."
                FeedTab.FRIENDS -> "Publish a video or follow friends to see their short-form clips here."
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onNavigateCreate,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EthioEmerald),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("empty_feed_create_button"),
        ) {
            Icon(Icons.Filled.Videocam, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Create or Upload First Video", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = if (tab != FeedTab.FOR_YOU) onSwitchToForYou else onNavigateDiscover,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text(if (tab != FeedTab.FOR_YOU) "Explore For You Feed" else "Open Discover & Sounds")
        }
    }
}
