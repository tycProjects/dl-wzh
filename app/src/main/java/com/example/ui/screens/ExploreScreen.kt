package com.example.ui.screens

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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AudienceType
import com.example.data.model.ExploreMediaFilter
import com.example.data.model.MediaKind
import com.example.data.model.Post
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
import com.example.ui.components.VideoMediaCard
import com.example.ui.components.ZoomablePhotoBox
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraHeartRed
import com.example.ui.theme.MemoraOcean

@Composable
fun ExploreScreen(
    currentUser: UserAccount,
    postsState: UiState<List<Post>>,
    query: String,
    filter: ExploreMediaFilter,
    onQueryChange: (String) -> Unit,
    onFilterChange: (ExploreMediaFilter) -> Unit,
    onCreateClick: () -> Unit,
    onDeletePostPhoto: (Post, Int) -> Unit = { _, _ -> },
    contentPadding: PaddingValues
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var viewerPostId by remember { mutableStateOf<String?>(null) }

    val allPublic = remember(postsState, currentUser.blockedUids) {
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.filter {
            it.audience == AudienceType.PUBLIC.name && it.authorId !in currentUser.blockedUids
        }
    }

    val trendingTags = remember(allPublic) {
        allPublic.flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key }
    }

    val filtered = remember(allPublic, query, filter) {
        val q = query.trim().lowercase()
        allPublic.filter { post ->
            val mediaOk = when (filter) {
                ExploreMediaFilter.ALL -> true
                ExploreMediaFilter.PHOTOS -> post.mediaTypes.any { it == MediaKind.PHOTO.name }
                ExploreMediaFilter.VIDEOS -> post.mediaTypes.any { it == MediaKind.VIDEO.name }
            }
            val queryOk = q.isEmpty() ||
                post.caption.lowercase().contains(q) ||
                post.authorHandle.lowercase().contains(q.removePrefix("@")) ||
                post.authorName.lowercase().contains(q) ||
                post.hashtags.any { it.lowercase().contains(q.removePrefix("#")) }
            mediaOk && queryOk
        }
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(minSize = 165.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
            start = 14.dp,
            end = 14.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassInput(
                    value = query,
                    onValueChange = onQueryChange,
                    label = s.exploreSearchHint,
                    leadingIcon = Icons.Rounded.Search,
                    trailingContent = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = s.close)
                            }
                        }
                    } else null,
                    modifier = Modifier.testTag("explore_search_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ExploreMediaFilter.ALL to s.filterAll,
                        ExploreMediaFilter.PHOTOS to s.filterPhotos,
                        ExploreMediaFilter.VIDEOS to s.filterVideos
                    ).forEach { (f, label) ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { onFilterChange(f) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MemoraOcean,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                if (trendingTags.isNotEmpty()) {
                    Text(
                        text = s.trendingTags,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        trendingTags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MemoraOcean.copy(alpha = 0.14f))
                                    .border(1.dp, palette.glassBorder, RoundedCornerShape(50))
                                    .clickable { onQueryChange("#$tag") }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MemoraOcean
                                )
                            }
                        }
                    }
                }
            }
        }

        when {
            postsState is UiState.Loading -> {
                item(span = StaggeredGridItemSpan.FullLine) {
                    GlassSkeletonCard()
                }
            }
            allPublic.isEmpty() -> {
                item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyStateGlassCard(
                        icon = Icons.Rounded.Explore,
                        title = s.exploreEmptyTitle,
                        description = s.exploreEmptyDesc,
                        actionLabel = s.createFirstMoment,
                        onAction = onCreateClick
                    )
                }
            }
            filtered.isEmpty() -> {
                item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyStateGlassCard(
                        icon = Icons.Rounded.Search,
                        title = s.searchEmptyTitle,
                        description = s.searchEmptyDesc
                    )
                }
            }
            else -> {
                itemsIndexed(filtered, key = { _, p -> p.id }) { index, post ->
                    val ratio = if (index % 3 == 0) 0.78f else if (index % 2 == 0) 1.0f else 0.9f
                    val isVideo = post.mediaTypes.firstOrNull() == MediaKind.VIDEO.name
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(6.dp),
                        onClick = { viewerPostId = post.id }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            Base64MediaImage(
                                base64Data = post.mediaDataList.firstOrNull().orEmpty(),
                                contentDescription = post.caption,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isVideo) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .padding(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.42f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "@${post.authorHandle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = MemoraHeartRed,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = post.likeCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeViewerPost = viewerPostId?.let { id -> allPublic.firstOrNull { it.id == id } }
    if (activeViewerPost != null) {
        FullScreenPostViewerDialog(
            post = activeViewerPost,
            isOwner = activeViewerPost.authorId == currentUser.uid,
            onDeletePhotoAt = { idx -> onDeletePostPhoto(activeViewerPost, idx) },
            onDismiss = { viewerPostId = null }
        )
    }
}

@Composable
fun FullScreenPostViewerDialog(
    post: Post,
    isOwner: Boolean = false,
    initialPage: Int = 0,
    onDeletePhotoAt: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val totalCount = post.mediaDataList.size.coerceAtLeast(1)
    val safeInitial = initialPage.coerceIn(0, (totalCount - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { totalCount })
    var zoomedPages by remember(post.id) { mutableStateOf(emptySet<Int>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val currentPageZoomed = pagerState.currentPage in zoomedPages

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !currentPageZoomed,
                modifier = Modifier.fillMaxSize()
            ) { idx ->
                val kind = MediaKind.fromRaw(post.mediaTypes.getOrNull(idx))
                val data = post.mediaDataList.getOrNull(idx).orEmpty()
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
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                        onZoomChanged = { zoomed ->
                            zoomedPages = if (zoomed) zoomedPages + idx else zoomedPages - idx
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarView(displayName = post.authorName, avatarBase64 = post.authorAvatar, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(post.authorName, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("@${post.authorHandle}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isOwner && onDeletePhotoAt != null && post.mediaDataList.isNotEmpty()) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("viewer_delete_photo_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.deleteThisPhoto, tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = s.close, tint = Color.White)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val currentIsPhoto = MediaKind.fromRaw(post.mediaTypes.getOrNull(pagerState.currentPage)) != MediaKind.VIDEO
                    if (currentIsPhoto) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = s.pinchToZoomHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    if (post.mediaDataList.size > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1}/${post.mediaDataList.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                if (post.caption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(18.dp)
                    ) {
                        Text(post.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && onDeletePhotoAt != null) {
        GlassModal(onDismiss = { showDeleteConfirm = false }) {
            Text(s.confirmActionTitle, style = MaterialTheme.typography.titleLarge, color = MemoraDanger)
            Spacer(Modifier.height(8.dp))
            Text(s.confirmDeletePhotoMsg, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = s.cancel,
                    onClick = { showDeleteConfirm = false },
                    isPrimary = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        val idx = pagerState.currentPage
                        val closingLast = post.mediaDataList.size <= 1
                        showDeleteConfirm = false
                        onDeletePhotoAt(idx)
                        if (closingLast) onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("confirm_viewer_delete_photo")
                )
            }
        }
    }
}
