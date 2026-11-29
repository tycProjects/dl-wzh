package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AudienceType
import com.example.data.model.MediaFilter
import com.example.data.model.MediaKind
import com.example.data.model.Post
import com.example.data.model.PostComment
import com.example.data.model.PublicProfile
import com.example.data.model.ReactionType
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.ui.components.AvatarView
import com.example.ui.components.Base64MediaImage
import com.example.ui.components.EmptyStateGlassCard
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.GlassModal
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.HeartBurstOverlay
import com.example.ui.components.OriginalOrThumbImage
import com.example.ui.components.VideoMediaCard
import com.example.ui.components.ZoomablePhotoBox
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.audienceLabel
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraGreen
import com.example.ui.theme.MemoraHeartRed
import com.example.ui.theme.MemoraOcean
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeFeedScreen(
    currentUser: UserAccount,
    postsState: UiState<List<Post>>,
    storiesState: UiState<List<Story>>,
    savedPostIds: Set<String>,
    myReactions: Map<String, ReactionType>,
    friendsProfiles: List<PublicProfile>,
    activePostComments: UiState<List<PostComment>>,
    activeCommentPost: Post?,
    onCreateMomentClick: () -> Unit,
    onCreateStoryClick: () -> Unit,
    onToggleReaction: (Post, ReactionType) -> Unit,
    onToggleSave: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onDeletePostPhoto: (Post, Int) -> Unit,
    onOpenComments: (Post?) -> Unit,
    onAddComment: (Post, String, String?, List<String>, () -> Unit) -> Unit,
    onShareToFriend: (String, Post, String, () -> Unit) -> Unit,
    onLinkCopied: () -> Unit,
    contentPadding: PaddingValues
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    var viewingStoryGroup by remember { mutableStateOf<List<Story>?>(null) }
    var shareTargetPost by remember { mutableStateOf<Post?>(null) }
    var viewingPostAndPage by remember { mutableStateOf<Pair<String, Int>?>(null) }

    val blockedSet = remember(currentUser.blockedUids) { currentUser.blockedUids.toSet() }
    val friendUidSet = remember(friendsProfiles) { friendsProfiles.map { it.uid }.toSet() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 14.dp,
            end = 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 24h Stories Strip
        item(key = "stories_strip") {
            val stories = (storiesState as? UiState.Success)?.data.orEmpty()
                .filter { it.authorId !in blockedSet }
            StoriesRow(
                currentUser = currentUser,
                stories = stories,
                onAddStory = onCreateStoryClick,
                onViewStories = { authorStories -> viewingStoryGroup = authorStories }
            )
        }

        when (postsState) {
            is UiState.Loading -> {
                items(3) { GlassSkeletonCard() }
            }
            is UiState.Error -> {
                item {
                    EmptyStateGlassCard(
                        icon = Icons.Rounded.AutoStories,
                        title = s.feedEmptyTitle,
                        description = postsState.message,
                        actionLabel = s.createFirstMoment,
                        onAction = onCreateMomentClick
                    )
                }
            }
            is UiState.Success -> {
                val visibleFeed = postsState.data.filter { post ->
                    if (post.authorId in blockedSet) return@filter false
                    when (AudienceType.fromRaw(post.audience)) {
                        AudienceType.PUBLIC -> post.authorId == currentUser.uid || post.authorId in friendUidSet
                        AudienceType.FRIENDS, AudienceType.SPECIFIC ->
                            post.authorId == currentUser.uid || currentUser.uid in post.allowedUids
                        AudienceType.PRIVATE -> post.authorId == currentUser.uid
                    }
                }

                if (visibleFeed.isEmpty()) {
                    item(key = "feed_empty") {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.AutoStories,
                            title = s.feedEmptyTitle,
                            description = s.feedEmptyDesc,
                            actionLabel = s.createFirstMoment,
                            onAction = onCreateMomentClick
                        )
                    }
                } else {
                    items(visibleFeed, key = { it.id }) { post ->
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            FeedPostCard(
                                post = post,
                                isOwner = post.authorId == currentUser.uid,
                                isSaved = savedPostIds.contains(post.id),
                                myReaction = myReactions[post.id],
                                onReact = { reaction -> onToggleReaction(post, reaction) },
                                onOpenComments = { onOpenComments(post) },
                                onOpenShare = { shareTargetPost = post },
                                onToggleSave = { onToggleSave(post) },
                                onDelete = { onDeletePost(post) },
                                onDeletePhotoAt = { idx -> onDeletePostPhoto(post, idx) },
                                onOpenMediaViewer = { page -> viewingPostAndPage = post.id to page },
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Story Full-Screen Viewer
    viewingStoryGroup?.let { group ->
        StoryViewerDialog(
            stories = group,
            onDismiss = { viewingStoryGroup = null }
        )
    }

    // Full-Screen Post Photo/Video Viewer with Pinch-to-Zoom & Single Photo Delete
    viewingPostAndPage?.let { (postId, initialPage) ->
        val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
        val livePost = allPosts.firstOrNull { it.id == postId }
        if (livePost != null) {
            FullScreenPostViewerDialog(
                post = livePost,
                isOwner = livePost.authorId == currentUser.uid,
                initialPage = initialPage,
                onDeletePhotoAt = { idx -> onDeletePostPhoto(livePost, idx) },
                onDismiss = { viewingPostAndPage = null }
            )
        }
    }

    // Comments Sheet Modal
    activeCommentPost?.let { post ->
        CommentsModal(
            post = post,
            commentsState = activePostComments,
            friendsProfiles = friendsProfiles,
            onDismiss = { onOpenComments(null) },
            onSubmitComment = { text, parentId, mentions, onDone ->
                onAddComment(post, text, parentId, mentions, onDone)
            }
        )
    }

    // Share Post Modal
    shareTargetPost?.let { post ->
        SharePostModal(
            post = post,
            friendsProfiles = friendsProfiles,
            onDismiss = { shareTargetPost = null },
            onSendToFriend = { friendUid, note ->
                onShareToFriend(friendUid, post, note) { shareTargetPost = null }
            },
            onCopyLink = {
                onLinkCopied()
                shareTargetPost = null
            }
        )
    }
}

@Composable
private fun StoriesRow(
    currentUser: UserAccount,
    stories: List<Story>,
    onAddStory: () -> Unit,
    onViewStories: (List<Story>) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val grouped = remember(stories) { stories.groupBy { it.authorId } }
    val myStories = grouped[currentUser.uid].orEmpty()
    val otherGroups = grouped.filterKeys { it != currentUser.uid }.values.toList()

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = s.storiesTitle,
            style = MaterialTheme.typography.labelLarge,
            color = palette.inkSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            item(key = "add_story") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(68.dp).clickable {
                        if (myStories.isNotEmpty()) onViewStories(myStories) else onAddStory()
                    }
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        AvatarView(
                            displayName = currentUser.displayName,
                            avatarBase64 = currentUser.avatarData,
                            size = 56.dp,
                            showStoryRing = myStories.isNotEmpty()
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MemoraBrandGradient)
                                .border(2.dp, palette.glassSurfaceStrong, CircleShape)
                                .clickable(onClick = onAddStory),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = s.addStory,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (myStories.isNotEmpty()) s.yourStory else s.addStory,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            items(otherGroups, key = { it.first().authorId }) { authorStories ->
                val first = authorStories.first()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(68.dp).clickable { onViewStories(authorStories) }
                ) {
                    AvatarView(
                        displayName = first.authorName,
                        avatarBase64 = first.authorAvatar,
                        size = 56.dp,
                        showStoryRing = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = first.authorName,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FeedPostCard(
    post: Post,
    isOwner: Boolean,
    isSaved: Boolean,
    myReaction: ReactionType?,
    onReact: (ReactionType) -> Unit,
    onOpenComments: () -> Unit,
    onOpenShare: () -> Unit,
    onToggleSave: () -> Unit,
    onDelete: () -> Unit,
    onDeletePhotoAt: (Int) -> Unit = {},
    onOpenMediaViewer: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var showReactionBar by remember { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmDeletePhotoIdx by remember { mutableStateOf<Int?>(null) }

    val pagerState = rememberPagerState(pageCount = { post.mediaDataList.size.coerceAtLeast(1) })
    var zoomedPages by remember(post.id) { mutableStateOf(emptySet<Int>()) }
    val isCurrentZoomed = pagerState.currentPage in zoomedPages

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650)
            showHeartBurst = false
        }
    }

    val audience = AudienceType.fromRaw(post.audience)

    GlassCard(modifier = modifier.fillMaxWidth()) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarView(
                displayName = post.authorName,
                avatarBase64 = post.authorAvatar,
                size = 42.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.authorName,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "@${post.authorHandle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    Text("•", color = palette.inkSecondary)
                    Icon(
                        imageVector = if (audience == AudienceType.PUBLIC) Icons.Rounded.Public else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MemoraOcean,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = s.audienceLabel(audience),
                        style = MaterialTheme.typography.labelSmall,
                        color = MemoraOcean
                    )
                }
            }
            if (isOwner) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("post_more_button_${post.id}")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = palette.inkSecondary)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        if (post.mediaDataList.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(s.deleteThisPhoto, color = MemoraDanger) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MemoraDanger)
                                },
                                onClick = {
                                    menuExpanded = false
                                    confirmDeletePhotoIdx = pagerState.currentPage
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(s.deletePost, color = MemoraDanger) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MemoraDanger)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }

        // Media Carousel
        if (post.mediaDataList.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isCurrentZoomed,
                    modifier = Modifier.fillMaxSize()
                ) { idx ->
                    val kind = MediaKind.fromRaw(post.mediaTypes.getOrNull(idx))
                    val data = post.mediaDataList[idx]
                    val uri = post.mediaLocalUris.getOrNull(idx).orEmpty()
                    val originalId = post.mediaOriginalIds.getOrNull(idx)
                    if (kind == MediaKind.VIDEO) {
                        VideoMediaCard(
                            thumbnailBase64 = data,
                            localUriString = uri,
                            contentDescription = post.caption,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ZoomablePhotoBox(
                            base64Data = data,
                            originalMediaId = originalId,
                            contentDescription = post.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            onZoomChanged = { zoomed ->
                                zoomedPages = if (zoomed) zoomedPages + idx else zoomedPages - idx
                            },
                            onSingleTap = { onOpenMediaViewer(idx) },
                            onDoubleTapExtra = {
                                showHeartBurst = true
                                if (myReaction == null) onReact(ReactionType.LOVE)
                            }
                        )
                    }
                }

                if (post.mediaDataList.size > 1) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        repeat(post.mediaDataList.size) { i ->
                            Box(
                                modifier = Modifier
                                    .size(if (pagerState.currentPage == i) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (pagerState.currentPage == i) Color.White else Color.White.copy(alpha = 0.45f))
                            )
                        }
                    }
                }

                HeartBurstOverlay(
                    visible = showHeartBurst,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Reaction Bar
        if (showReactionBar) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.glassSurfaceStrong)
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReactionType.entries.forEach { r ->
                    Text(
                        text = r.emoji,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.clickable {
                            showReactionBar = false
                            onReact(r)
                        }.padding(4.dp)
                    )
                }
            }
        }

        // Action Row
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onReact(myReaction ?: ReactionType.LOVE) },
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = { showReactionBar = !showReactionBar },
                            onTap = { onReact(myReaction ?: ReactionType.LOVE) }
                        )
                    }
                ) {
                    if (myReaction != null) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "React",
                            tint = MemoraHeartRed
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.FavoriteBorder,
                            contentDescription = "React",
                            tint = palette.inkPrimary
                        )
                    }
                }
                Text(
                    text = myReaction?.emoji ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.clickable { showReactionBar = !showReactionBar }
                )
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onOpenComments) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = s.commentsTitle,
                        tint = palette.inkPrimary
                    )
                }
                IconButton(onClick = onOpenShare) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = s.shareToFriend,
                        tint = palette.inkPrimary
                    )
                }
            }

            IconButton(onClick = onToggleSave) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Save",
                    tint = if (isSaved) MemoraGreen else palette.inkPrimary
                )
            }
        }

        // Counts & Caption
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = s.likesCount(post.likeCount),
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary
            )
            Text(
                text = s.commentsCount(post.commentCount),
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkSecondary,
                modifier = Modifier.clickable(onClick = onOpenComments)
            )
        }

        if (post.caption.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.inkPrimary
            )
        }

        if (post.hashtags.isNotEmpty() || post.location.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (post.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MemoraGreen.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MemoraGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = post.location,
                            style = MaterialTheme.typography.labelSmall,
                            color = MemoraGreen
                        )
                    }
                }
                post.hashtags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MemoraOcean.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MemoraOcean
                        )
                    }
                }
            }
        }

        val timestamp = post.createdAt ?: Timestamp.now()
        Spacer(Modifier.height(6.dp))
        Text(
            text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp.seconds * 1000)),
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary
        )
    }

    confirmDeletePhotoIdx?.let { targetIdx ->
        GlassModal(onDismiss = { confirmDeletePhotoIdx = null }) {
            Text(s.confirmActionTitle, style = MaterialTheme.typography.titleLarge, color = MemoraDanger)
            Spacer(Modifier.height(8.dp))
            Text(s.confirmDeletePhotoMsg, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = s.cancel,
                    onClick = { confirmDeletePhotoIdx = null },
                    isPrimary = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        confirmDeletePhotoIdx = null
                        onDeletePhotoAt(targetIdx)
                    },
                    modifier = Modifier.weight(1f).testTag("confirm_carousel_delete_photo")
                )
            }
        }
    }
}

@Composable
private fun StoryViewerDialog(
    stories: List<Story>,
    onDismiss: () -> Unit
) {
    var index by remember { mutableStateOf(0) }
    val current = stories.getOrNull(index) ?: return

    LaunchedEffect(index) {
        delay(5000)
        if (index < stories.lastIndex) index++ else onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable {
                    if (index < stories.lastIndex) index++ else onDismiss()
                }
        ) {
            if (current.mediaType == MediaKind.VIDEO.name && current.mediaLocalUri.isNotBlank()) {
                VideoMediaCard(
                    thumbnailBase64 = current.mediaData,
                    localUriString = current.mediaLocalUri,
                    contentDescription = current.caption,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                OriginalOrThumbImage(
                    base64Data = current.mediaData,
                    originalMediaId = current.originalMediaId,
                    contentDescription = current.caption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    stories.forEachIndexed { idx, _ ->
                        LinearProgressIndicator(
                            progress = { if (idx <= index) 1f else 0f },
                            modifier = Modifier.weight(1f).height(3.dp).clip(CircleShape),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarView(
                            displayName = current.authorName,
                            avatarBase64 = current.authorAvatar,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(current.authorName, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("@${current.authorHandle}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }

            if (current.caption.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(20.dp)
                ) {
                    Text(current.caption, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun CommentsModal(
    post: Post,
    commentsState: UiState<List<PostComment>>,
    friendsProfiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onSubmitComment: (text: String, parentId: String?, mentionedUids: List<String>, onDone: () -> Unit) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var text by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<PostComment?>(null) }

    GlassModal(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.commentsTitle, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))

        val comments = (commentsState as? UiState.Success)?.data.orEmpty()
        val topLevel = comments.filter { it.parentCommentId.isBlank() }
        val repliesMap = comments.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }

        if (topLevel.isEmpty()) {
            Text(
                text = s.noCommentsYet,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(260.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(topLevel, key = { it.id }) { comment ->
                    Column {
                        CommentItemRow(
                            comment = comment,
                            onReply = { replyingTo = comment }
                        )
                        repliesMap[comment.id].orEmpty().forEach { reply ->
                            Box(modifier = Modifier.padding(start = 28.dp, top = 6.dp)) {
                                CommentItemRow(comment = reply, onReply = { replyingTo = comment })
                            }
                        }
                    }
                }
            }
        }

        if (friendsProfiles.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                friendsProfiles.take(6).forEach { friend ->
                    Text(
                        text = "@${friend.username}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MemoraOcean,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MemoraOcean.copy(alpha = 0.12f))
                            .clickable { text = "$text@${friend.username} " }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        replyingTo?.let { parent ->
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.replyingTo(parent.authorHandle), style = MaterialTheme.typography.labelSmall, color = MemoraOcean)
                TextButton(onClick = { replyingTo = null }) { Text(s.cancel) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassInput(
                value = text,
                onValueChange = { text = it.take(500) },
                label = s.commentHint,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    val mentionedUids = friendsProfiles
                        .filter { text.contains("@${it.username}", ignoreCase = true) }
                        .map { it.uid }
                    onSubmitComment(text, replyingTo?.id, mentionedUids) {
                        text = ""
                        replyingTo = null
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MemoraBrandGradient)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = s.postBtn, tint = Color.White)
            }
        }
    }
}

@Composable
private fun CommentItemRow(
    comment: PostComment,
    onReply: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    Row(verticalAlignment = Alignment.Top) {
        AvatarView(displayName = comment.authorName, avatarBase64 = comment.authorAvatar, size = 30.dp)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${comment.authorName} • @${comment.authorHandle}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkPrimary
            )
            Text(
                text = s.reply,
                style = MaterialTheme.typography.labelSmall,
                color = MemoraOcean,
                modifier = Modifier.clickable(onClick = onReply).padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun SharePostModal(
    post: Post,
    friendsProfiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onSendToFriend: (friendUid: String, note: String) -> Unit,
    onCopyLink: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var note by remember { mutableStateOf("") }

    GlassModal(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.shareToFriend, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkSecondary)
            }
        }

        Spacer(Modifier.height(10.dp))
        GlassButton(
            text = s.copyLink,
            onClick = {
                clipboard.setText(AnnotatedString("https://memoravien.app/post/${post.id}"))
                onCopyLink()
            },
            icon = Icons.Rounded.ContentCopy,
            isPrimary = false,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        GlassInput(
            value = note,
            onValueChange = { note = it.take(200) },
            label = s.shareNoteHint
        )

        Spacer(Modifier.height(12.dp))
        if (friendsProfiles.isEmpty()) {
            Text(
                text = s.noFriendsForSpecific,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(200.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(friendsProfiles, key = { it.uid }) { friend ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.glassSurface)
                            .clickable { onSendToFriend(friend.uid, note) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarView(displayName = friend.displayName, avatarBase64 = friend.avatarData, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friend.displayName, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                            Text("@${friend.username}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                        }
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = s.sendBtn, tint = MemoraOcean)
                    }
                }
            }
        }
    }
}
