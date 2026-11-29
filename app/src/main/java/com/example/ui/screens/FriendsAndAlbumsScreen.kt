package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AlbumInvite
import com.example.data.model.AlbumItem
import com.example.data.model.Friendship
import com.example.data.model.MediaKind
import com.example.data.model.PublicProfile
import com.example.data.model.SharedAlbum
import com.example.data.model.SharedInboxItem
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.AlbumInviteError
import com.example.ui.components.AvatarView
import com.example.ui.components.Base64MediaImage
import com.example.ui.components.EmptyStateGlassCard
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.GlassModal
import com.example.ui.components.OriginalOrThumbImage
import com.example.ui.components.VideoMediaCard
import com.example.ui.components.ZoomablePhotoBox
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraGreen
import com.example.ui.theme.MemoraOcean

@Composable
fun FriendsAndAlbumsScreen(
    currentUser: UserAccount,
    publicProfiles: List<PublicProfile>,
    friendshipsState: UiState<List<Friendship>>,
    sharedInboxState: UiState<List<SharedInboxItem>>,
    albumsState: UiState<List<SharedAlbum>>,
    selectedAlbum: SharedAlbum?,
    selectedAlbumItems: UiState<List<AlbumItem>>,
    isAddingAlbumMedia: Boolean,
    albumUploadError: String?,
    pendingJoinCode: String?,
    inviteBusy: Boolean,
    inviteError: String?,
    lookupInvite: AlbumInvite?,
    joinBusy: Boolean,
    joinErrorCode: AlbumInviteError?,
    joinErrorText: String?,
    buildInviteLink: (String) -> String,
    onConsumePendingJoinCode: () -> Unit,
    onClearAlbumUploadError: () -> Unit,
    onEnsureAlbumInvite: (SharedAlbum) -> Unit,
    onUpdateAlbumInviteSettings: (
        album: SharedAlbum,
        inviteEnabled: Boolean,
        newPassword: String?,
        clearPassword: Boolean,
        regenerateCode: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onLookupInvite: (String) -> Unit,
    onJoinAlbum: (String, String, (String) -> Unit) -> Unit,
    onClearJoinState: () -> Unit,
    onClearInviteError: () -> Unit,
    onInviteCopiedFeedback: (String) -> Unit,
    onSendFriendRequest: (String) -> Unit,
    onAcceptRequest: (Friendship) -> Unit,
    onRemoveFriendship: (String) -> Unit,
    onBlockUser: (String) -> Unit,
    onReportUser: (String, String) -> Unit,
    onOpenChat: (PublicProfile) -> Unit,
    onSelectAlbum: (SharedAlbum?) -> Unit,
    onCreateAlbum: (String, String, List<String>, (String) -> Unit) -> Unit,
    onAddAlbumMedia: (SharedAlbum, Uri, String) -> Unit,
    onDeleteAlbumItem: (SharedAlbum, AlbumItem) -> Unit,
    contentPadding: PaddingValues
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var reportTarget by remember { mutableStateOf<PublicProfile?>(null) }
    var showCreateAlbumModal by remember { mutableStateOf(false) }
    var showJoinAlbumModal by remember { mutableStateOf(false) }
    var joinInputPrefill by remember { mutableStateOf("") }
    var pendingOpenAlbumId by remember { mutableStateOf<String?>(null) }
    var sharingAlbumId by remember { mutableStateOf<String?>(null) }

    val albums = (albumsState as? UiState.Success)?.data.orEmpty()
    val freshSelectedAlbum = remember(selectedAlbum, albums) {
        selectedAlbum?.let { sel -> albums.firstOrNull { it.id == sel.id } ?: sel }
    }
    val sharingAlbum = remember(sharingAlbumId, albums) {
        sharingAlbumId?.let { id -> albums.firstOrNull { it.id == id } }
    }

    LaunchedEffect(pendingJoinCode) {
        if (!pendingJoinCode.isNullOrBlank()) {
            selectedTab = 4
            joinInputPrefill = pendingJoinCode
            onClearJoinState()
            showJoinAlbumModal = true
            onLookupInvite(pendingJoinCode)
            onConsumePendingJoinCode()
        }
    }

    LaunchedEffect(albums, pendingOpenAlbumId) {
        val targetId = pendingOpenAlbumId ?: return@LaunchedEffect
        val joined = albums.firstOrNull { it.id == targetId }
        if (joined != null) {
            onSelectAlbum(joined)
            pendingOpenAlbumId = null
        }
    }

    val blockedSet = remember(currentUser.blockedUids) { currentUser.blockedUids.toSet() }
    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val profileByUid = remember(publicProfiles) { publicProfiles.associateBy { it.uid } }

    val acceptedFriendships = friendships.filter { it.status == "ACCEPTED" }
    val acceptedFriendProfiles = acceptedFriendships.mapNotNull { fs ->
        val otherUid = fs.uids.firstOrNull { it != currentUser.uid }
        if (otherUid != null && otherUid !in blockedSet) profileByUid[otherUid]?.let { it to fs } else null
    }

    val incomingRequests = friendships.filter { it.status == "PENDING" && it.recipientId == currentUser.uid }
    val outgoingRequests = friendships.filter { it.status == "PENDING" && it.requesterId == currentUser.uid }
    val pendingUids = friendships.flatMap { it.uids }.toSet()

    val discoverableOthers = publicProfiles.filter {
        it.uid != currentUser.uid &&
            it.uid !in blockedSet &&
            it.uid !in pendingUids &&
            (searchQuery.isBlank() ||
                it.username.contains(searchQuery.trim().removePrefix("@"), ignoreCase = true) ||
                it.displayName.contains(searchQuery.trim(), ignoreCase = true))
    }

    val tabs = listOf(
        s.tabFriends,
        "${s.tabRequests} (${incomingRequests.size})",
        s.tabDiscover,
        s.tabSharedInbox,
        s.tabAlbums
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp,
            start = 14.dp,
            end = 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                        modifier = Modifier.testTag("friends_tab_$idx"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MemoraOcean,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (selectedTab == 2 || selectedTab == 0) {
            item {
                GlassInput(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = s.searchUsersHint,
                    leadingIcon = Icons.Rounded.Search,
                    modifier = Modifier.testTag("friends_search_input")
                )
            }
        }

        when (selectedTab) {
            0 -> { // Friends
                val filteredFriends = acceptedFriendProfiles.filter { (profile, _) ->
                    searchQuery.isBlank() ||
                        profile.displayName.contains(searchQuery.trim(), ignoreCase = true) ||
                        profile.username.contains(searchQuery.trim().removePrefix("@"), ignoreCase = true)
                }
                if (filteredFriends.isEmpty()) {
                    item {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.Group,
                            title = s.friendsEmptyTitle,
                            description = s.friendsEmptyDesc,
                            actionLabel = s.tabDiscover,
                            onAction = { selectedTab = 2 }
                        )
                    }
                } else {
                    items(filteredFriends, key = { it.first.uid }) { (profile, fs) ->
                        FriendProfileRowCard(
                            profile = profile,
                            onMessage = { onOpenChat(profile) },
                            onUnfriend = { onRemoveFriendship(fs.id) },
                            onBlock = { onBlockUser(profile.uid) },
                            onReport = { reportTarget = profile }
                        )
                    }
                }
            }

            1 -> { // Requests
                if (incomingRequests.isEmpty() && outgoingRequests.isEmpty()) {
                    item {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.PersonAdd,
                            title = s.requestsEmptyTitle,
                            description = s.requestsEmptyDesc
                        )
                    }
                } else {
                    items(incomingRequests, key = { it.id }) { req ->
                        val profile = profileByUid[req.requesterId]
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarView(
                                    displayName = profile?.displayName ?: "User",
                                    avatarBase64 = profile?.avatarData.orEmpty(),
                                    size = 44.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile?.displayName ?: req.requesterId, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                                    profile?.let {
                                        Text("@${it.username}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                    }
                                }
                                TextButton(onClick = { onRemoveFriendship(req.id) }) {
                                    Text(s.decline, color = MemoraDanger)
                                }
                                GlassButton(
                                    text = s.accept,
                                    onClick = { onAcceptRequest(req) }
                                )
                            }
                        }
                    }

                    items(outgoingRequests, key = { it.id }) { req ->
                        val profile = profileByUid[req.recipientId]
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarView(
                                    displayName = profile?.displayName ?: "User",
                                    avatarBase64 = profile?.avatarData.orEmpty(),
                                    size = 44.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile?.displayName ?: req.recipientId, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                                    Text(s.requestSent, style = MaterialTheme.typography.labelSmall, color = MemoraOcean)
                                }
                                TextButton(onClick = { onRemoveFriendship(req.id) }) {
                                    Text(s.cancel, color = palette.inkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            2 -> { // Discover
                if (discoverableOthers.isEmpty()) {
                    item {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.Search,
                            title = s.discoverEmptyTitle,
                            description = s.discoverEmptyDesc
                        )
                    }
                } else {
                    items(discoverableOthers, key = { it.uid }) { profile ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarView(displayName = profile.displayName, avatarBase64 = profile.avatarData, size = 46.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                                    Text("@${profile.username}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                    if (profile.bio.isNotBlank()) {
                                        Text(profile.bio, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                GlassButton(
                                    text = s.addFriend,
                                    onClick = { onSendFriendRequest(profile.uid) },
                                    icon = Icons.Rounded.PersonAdd
                                )
                            }
                        }
                    }
                }
            }

            3 -> { // Shared With Me
                val inbox = (sharedInboxState as? UiState.Success)?.data.orEmpty()
                if (inbox.isEmpty()) {
                    item {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.Inbox,
                            title = s.sharedInboxEmptyTitle,
                            description = s.sharedInboxEmptyDesc
                        )
                    }
                } else {
                    items(inbox, key = { it.id }) { item ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.postThumb.isNotBlank()) {
                                    Base64MediaImage(
                                        base64Data = item.postThumb,
                                        contentDescription = item.postCaption,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.sharedBy(item.senderName),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MemoraOcean
                                    )
                                    if (item.note.isNotBlank()) {
                                        Text(item.note, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                    }
                                    if (item.postCaption.isNotBlank()) {
                                        Text(item.postCaption, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> { // Shared Albums
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassButton(
                            text = s.createAlbum,
                            onClick = { showCreateAlbumModal = true },
                            icon = Icons.Rounded.Add,
                            modifier = Modifier.weight(1f).testTag("create_album_button")
                        )
                        GlassButton(
                            text = s.joinAlbum,
                            onClick = {
                                joinInputPrefill = ""
                                onClearJoinState()
                                showJoinAlbumModal = true
                            },
                            icon = Icons.Rounded.Key,
                            isPrimary = false,
                            modifier = Modifier.weight(1f).testTag("join_album_button")
                        )
                    }
                }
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
                        GlassCard(onClick = { onSelectAlbum(album) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MemoraOcean.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (album.coverData.isNotBlank()) {
                                        Base64MediaImage(
                                            base64Data = album.coverData,
                                            contentDescription = album.title,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Collections, contentDescription = null, tint = MemoraOcean)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = album.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (album.passwordProtected) {
                                            Spacer(Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = s.albumPasswordSetBadge,
                                                tint = MemoraOcean,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (album.description.isNotBlank()) {
                                        Text(album.description, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary, maxLines = 1)
                                    }
                                    Text(
                                        text = "${album.itemCount} items • ${album.memberUids.size} members",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MemoraGreen
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onClearInviteError()
                                        sharingAlbumId = album.id
                                    },
                                    modifier = Modifier.testTag("album_card_share_${album.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = s.shareAlbum,
                                        tint = MemoraOcean
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        GlassModal(onDismiss = { reportTarget = null }) {
            Text("${s.reportUser} @${target.username}", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            Spacer(Modifier.height(10.dp))
            GlassInput(
                value = reason,
                onValueChange = { reason = it.take(300) },
                label = s.reportUser
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassButton(text = s.cancel, onClick = { reportTarget = null }, isPrimary = false, modifier = Modifier.weight(1f))
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        onReportUser(target.uid, reason)
                        reportTarget = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showCreateAlbumModal) {
        CreateAlbumModal(
            friendsProfiles = acceptedFriendProfiles.map { it.first },
            onDismiss = { showCreateAlbumModal = false },
            onCreate = { title, desc, invited ->
                onCreateAlbum(title, desc, invited) { _ -> showCreateAlbumModal = false }
            }
        )
    }

    freshSelectedAlbum?.let { album ->
        AlbumDetailModal(
            album = album,
            currentUserId = currentUser.uid,
            itemsState = selectedAlbumItems,
            isAddingMedia = isAddingAlbumMedia,
            uploadError = albumUploadError,
            onClearUploadError = onClearAlbumUploadError,
            onShareAlbum = {
                onClearInviteError()
                sharingAlbumId = album.id
            },
            onDismiss = { onSelectAlbum(null) },
            onAddMedia = { uri, caption -> onAddAlbumMedia(album, uri, caption) },
            onDeleteItem = { item -> onDeleteAlbumItem(album, item) }
        )
    }

    sharingAlbum?.let { album ->
        ShareAlbumModal(
            album = album,
            isOwner = album.ownerId == currentUser.uid,
            isBusy = inviteBusy,
            errorText = inviteError,
            buildInviteLink = buildInviteLink,
            onEnsureInvite = { onEnsureAlbumInvite(album) },
            onSaveSettings = { inviteEnabled, newPass, clearPass, regenCode ->
                onUpdateAlbumInviteSettings(album, inviteEnabled, newPass, clearPass, regenCode) {}
            },
            onCopied = onInviteCopiedFeedback,
            onDismiss = {
                onClearInviteError()
                sharingAlbumId = null
            }
        )
    }

    if (showJoinAlbumModal) {
        JoinAlbumModal(
            initialCode = joinInputPrefill,
            lookupInvite = lookupInvite,
            isBusy = joinBusy,
            errorCode = joinErrorCode,
            errorText = joinErrorText,
            onLookup = onLookupInvite,
            onJoin = { codeOrLink, password ->
                onJoinAlbum(codeOrLink, password) { joinedAlbumId ->
                    showJoinAlbumModal = false
                    pendingOpenAlbumId = joinedAlbumId
                }
            },
            onDismiss = {
                onClearJoinState()
                showJoinAlbumModal = false
            }
        )
    }
}

@Composable
private fun FriendProfileRowCard(
    profile: PublicProfile,
    onMessage: () -> Unit,
    onUnfriend: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var menuOpen by remember { mutableStateOf(false) }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarView(displayName = profile.displayName, avatarBase64 = profile.avatarData, size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(profile.displayName, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                Text("@${profile.username}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
            }
            IconButton(onClick = onMessage) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = s.messageBtn, tint = MemoraOcean)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = palette.inkSecondary)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(s.unfriend) },
                        leadingIcon = { Icon(Icons.Rounded.PersonRemove, contentDescription = null) },
                        onClick = { menuOpen = false; onUnfriend() }
                    )
                    DropdownMenuItem(
                        text = { Text(s.blockUser, color = MemoraDanger) },
                        leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = MemoraDanger) },
                        onClick = { menuOpen = false; onBlock() }
                    )
                    DropdownMenuItem(
                        text = { Text(s.reportUser) },
                        leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                        onClick = { menuOpen = false; onReport() }
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateAlbumModal(
    friendsProfiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onCreate: (String, String, List<String>) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var invited by remember { mutableStateOf(setOf<String>()) }

    GlassModal(onDismiss = onDismiss) {
        Text(s.createAlbum, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
        Spacer(Modifier.height(12.dp))
        GlassInput(value = title, onValueChange = { title = it.take(60) }, label = s.albumTitleLabel)
        Spacer(Modifier.height(10.dp))
        GlassInput(value = description, onValueChange = { description = it.take(200) }, label = s.albumDescLabel)

        if (friendsProfiles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(s.inviteFriends, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
            LazyColumn(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                items(friendsProfiles, key = { it.uid }) { f ->
                    val checked = invited.contains(f.uid)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { invited = if (checked) invited - f.uid else invited + f.uid }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = {
                            invited = if (checked) invited - f.uid else invited + f.uid
                        })
                        AvatarView(displayName = f.displayName, avatarBase64 = f.avatarData, size = 32.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("${f.displayName} (@${f.username})", color = palette.inkPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassButton(text = s.cancel, onClick = onDismiss, isPrimary = false, modifier = Modifier.weight(1f))
            GlassButton(
                text = s.confirm,
                onClick = { onCreate(title, description, invited.toList()) },
                enabled = title.isNotBlank(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AlbumDetailModal(
    album: SharedAlbum,
    currentUserId: String,
    itemsState: UiState<List<AlbumItem>>,
    isAddingMedia: Boolean,
    uploadError: String?,
    onClearUploadError: () -> Unit,
    onShareAlbum: () -> Unit,
    onDismiss: () -> Unit,
    onAddMedia: (Uri, String) -> Unit,
    onDeleteItem: (AlbumItem) -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var caption by remember { mutableStateOf("") }
    var lastPickedUri by remember { mutableStateOf<Uri?>(null) }
    var lastPickedCaption by remember { mutableStateOf("") }
    var viewingItem by remember { mutableStateOf<AlbumItem?>(null) }
    var confirmDeleteItem by remember { mutableStateOf<AlbumItem?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onClearUploadError()
            lastPickedUri = uri
            lastPickedCaption = caption
            onAddMedia(uri, caption)
            caption = ""
        }
    }

    GlassModal(onDismiss = { if (!isAddingMedia) onDismiss() }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onShareAlbum,
                    modifier = Modifier.testTag("share_album_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = s.shareAlbum, tint = MemoraOcean)
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !isAddingMedia
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkSecondary)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        GlassInput(value = caption, onValueChange = { caption = it.take(200) }, label = s.captionLabel)
        Spacer(Modifier.height(8.dp))
        GlassButton(
            text = if (isAddingMedia) s.publishing else s.addMediaToAlbum,
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
            icon = Icons.Rounded.Add,
            isLoading = isAddingMedia,
            enabled = !isAddingMedia,
            modifier = Modifier.fillMaxWidth().testTag("album_add_media_button")
        )

        if (isAddingMedia) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                color = MemoraOcean
            )
        }

        if (!uploadError.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MemoraDanger.copy(alpha = 0.14f))
                    .padding(10.dp)
                    .testTag("album_upload_error_banner")
            ) {
                Column {
                    Text(uploadError, style = MaterialTheme.typography.bodySmall, color = MemoraDanger)
                    if (lastPickedUri != null) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                val u = lastPickedUri ?: return@TextButton
                                onAddMedia(u, lastPickedCaption)
                            },
                            modifier = Modifier.testTag("album_retry_upload_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MemoraOcean, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.retry, color = MemoraOcean)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        val itemsList = (itemsState as? UiState.Success)?.data.orEmpty()
        if (itemsList.isEmpty()) {
            Text(
                text = s.albumItemsEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().height(260.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(itemsList, key = { it.id }) { item ->
                    val canDelete = item.uploaderId == currentUserId || album.ownerId == currentUserId
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewingItem = item }
                    ) {
                        if (item.mediaType == MediaKind.VIDEO.name && item.mediaLocalUri.isNotBlank()) {
                            VideoMediaCard(
                                thumbnailBase64 = item.mediaData,
                                localUriString = item.mediaLocalUri,
                                contentDescription = item.caption,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            OriginalOrThumbImage(
                                base64Data = item.mediaData,
                                originalMediaId = item.originalMediaId,
                                contentDescription = item.caption,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (canDelete) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.58f))
                                    .clickable { confirmDeleteItem = item }
                                    .testTag("album_item_delete_${item.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = s.deleteThisPhoto,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = item.uploaderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }

    viewingItem?.let { item ->
        val canDelete = item.uploaderId == currentUserId || album.ownerId == currentUserId
        Dialog(
            onDismissRequest = { viewingItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                if (item.mediaType == MediaKind.VIDEO.name && item.mediaLocalUri.isNotBlank()) {
                    VideoMediaCard(
                        thumbnailBase64 = item.mediaData,
                        localUriString = item.mediaLocalUri,
                        contentDescription = item.caption,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    ZoomablePhotoBox(
                        base64Data = item.mediaData,
                        originalMediaId = item.originalMediaId,
                        contentDescription = item.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item.uploaderName, color = Color.White, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (canDelete) {
                            IconButton(
                                onClick = { confirmDeleteItem = item },
                                modifier = Modifier.testTag("album_viewer_delete_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.deleteThisPhoto, tint = Color.White)
                            }
                        }
                        IconButton(onClick = { viewingItem = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = s.close, tint = Color.White)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    if (item.mediaType != MediaKind.VIDEO.name) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 8.dp)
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
                    }
                    if (item.caption.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(18.dp)
                        ) {
                            Text(item.caption, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    confirmDeleteItem?.let { target ->
        GlassModal(onDismiss = { confirmDeleteItem = null }) {
            Text(s.confirmActionTitle, style = MaterialTheme.typography.titleLarge, color = MemoraDanger)
            Spacer(Modifier.height(8.dp))
            Text(s.confirmDeletePhotoMsg, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = s.cancel,
                    onClick = { confirmDeleteItem = null },
                    isPrimary = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = s.confirm,
                    onClick = {
                        confirmDeleteItem = null
                        if (viewingItem?.id == target.id) viewingItem = null
                        onDeleteItem(target)
                    },
                    modifier = Modifier.weight(1f).testTag("confirm_album_delete_item")
                )
            }
        }
    }
}

@Composable
private fun ShareAlbumModal(
    album: SharedAlbum,
    isOwner: Boolean,
    isBusy: Boolean,
    errorText: String?,
    buildInviteLink: (String) -> String,
    onEnsureInvite: () -> Unit,
    onSaveSettings: (
        inviteEnabled: Boolean,
        newPassword: String?,
        clearPassword: Boolean,
        regenerateCode: Boolean
    ) -> Unit,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var inviteEnabled by remember(album.id, album.inviteEnabled) { mutableStateOf(album.inviteEnabled) }
    var passwordInput by remember(album.id) { mutableStateOf("") }

    LaunchedEffect(album.id, isOwner) {
        if (isOwner && album.inviteCode.isBlank()) {
            onEnsureInvite()
        }
    }

    val inviteLink = remember(album.inviteCode) { buildInviteLink(album.inviteCode) }

    GlassModal(onDismiss = { if (!isBusy) onDismiss() }) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.albumInviteTitle, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                IconButton(onClick = onDismiss, enabled = !isBusy) {
                    Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkSecondary)
                }
            }
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleSmall,
                color = MemoraOcean
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = s.albumInviteDesc,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )

            Spacer(Modifier.height(12.dp))
            if (album.inviteCode.isNotBlank() && album.inviteEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MemoraOcean.copy(alpha = 0.12f))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.inviteCodeLabel, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                        Text(
                            text = album.inviteCode,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MemoraOcean,
                            modifier = Modifier.testTag("album_invite_code_text")
                        )
                        Text(s.inviteLinkLabel, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                        Text(
                            text = inviteLink,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("album_invite_link_text")
                        )
                        if (album.passwordProtected) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MemoraGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.albumPasswordSetBadge, style = MaterialTheme.typography.labelMedium, color = MemoraGreen)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassButton(
                        text = s.copyCode,
                        onClick = {
                            clipboard.setText(AnnotatedString(album.inviteCode))
                            onCopied(s.codeCopied)
                        },
                        icon = Icons.Rounded.ContentCopy,
                        isPrimary = false,
                        modifier = Modifier.weight(1f).testTag("copy_album_code_button")
                    )
                    GlassButton(
                        text = s.shareInviteVia,
                        onClick = {
                            val shareText = buildString {
                                append("${album.title}\n")
                                append("${s.inviteCodeLabel}: ${album.inviteCode}\n")
                                append("${s.inviteLinkLabel}: $inviteLink")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, s.shareAlbum))
                        },
                        icon = Icons.Rounded.Share,
                        modifier = Modifier.weight(1f).testTag("share_album_link_button")
                    )
                }
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(inviteLink))
                        onCopied(s.linkCopied)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("copy_album_link_button")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = MemoraOcean, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.copyLink, color = MemoraOcean)
                }
            } else if (!album.inviteEnabled && album.inviteCode.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MemoraDanger.copy(alpha = 0.10f))
                        .padding(12.dp)
                ) {
                    Text(s.inviteDisabledError, style = MaterialTheme.typography.bodySmall, color = MemoraDanger)
                }
            } else if (isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                    color = MemoraOcean
                )
            }

            if (isOwner) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = s.enableInviteToggle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Switch(
                        checked = inviteEnabled,
                        onCheckedChange = { inviteEnabled = it },
                        enabled = !isBusy,
                        colors = SwitchDefaults.colors(checkedTrackColor = MemoraOcean),
                        modifier = Modifier.testTag("album_invite_enabled_switch")
                    )
                }

                Spacer(Modifier.height(8.dp))
                GlassInput(
                    value = passwordInput,
                    onValueChange = { passwordInput = it.take(40) },
                    label = s.albumPasswordOptionalLabel,
                    leadingIcon = Icons.Rounded.Lock,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.testTag("album_share_password_input")
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            onSaveSettings(true, passwordInput.takeIf { it.isNotBlank() }, false, true)
                            passwordInput = ""
                        },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("regenerate_album_code_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MemoraOcean, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.regenerateCode, color = MemoraOcean)
                    }
                    if (album.passwordProtected) {
                        TextButton(
                            onClick = {
                                passwordInput = ""
                                onSaveSettings(inviteEnabled, null, true, false)
                            },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("remove_album_password_button")
                        ) {
                            Text(s.removePassword, color = MemoraDanger)
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorText, style = MaterialTheme.typography.bodySmall, color = MemoraDanger)
                }

                Spacer(Modifier.height(10.dp))
                GlassButton(
                    text = s.saveInviteSettings,
                    onClick = {
                        val trimmed = passwordInput.trim()
                        onSaveSettings(inviteEnabled, trimmed.takeIf { it.isNotEmpty() }, false, false)
                        passwordInput = ""
                    },
                    isLoading = isBusy,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("save_album_invite_button")
                )
            }
        }
    }
}

@Composable
private fun JoinAlbumModal(
    initialCode: String,
    lookupInvite: AlbumInvite?,
    isBusy: Boolean,
    errorCode: AlbumInviteError?,
    errorText: String?,
    onLookup: (String) -> Unit,
    onJoin: (codeOrLink: String, password: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var codeOrLink by remember(initialCode) { mutableStateOf(initialCode) }
    var password by remember { mutableStateOf("") }

    val localizedError = when (errorCode) {
        AlbumInviteError.INVALID_CODE -> s.inviteInvalidError
        AlbumInviteError.NOT_FOUND -> s.inviteNotFoundError
        AlbumInviteError.INACTIVE -> s.inviteDisabledError
        AlbumInviteError.PASSWORD_REQUIRED -> s.invitePasswordRequiredError
        AlbumInviteError.WRONG_PASSWORD_OR_DISABLED -> s.inviteWrongPasswordError
        AlbumInviteError.TIMEOUT -> s.uploadTimeoutError
        null -> errorText
    }

    val needsPassword = lookupInvite?.passwordProtected == true ||
        errorCode == AlbumInviteError.PASSWORD_REQUIRED ||
        errorCode == AlbumInviteError.WRONG_PASSWORD_OR_DISABLED

    GlassModal(onDismiss = { if (!isBusy) onDismiss() }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.joinAlbum, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
            IconButton(onClick = onDismiss, enabled = !isBusy) {
                Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkSecondary)
            }
        }
        Spacer(Modifier.height(10.dp))
        GlassInput(
            value = codeOrLink,
            onValueChange = { codeOrLink = it.take(160) },
            label = s.enterInviteCodeOrLink,
            leadingIcon = Icons.Rounded.Link,
            modifier = Modifier.testTag("join_album_code_input")
        )
        Spacer(Modifier.height(8.dp))
        GlassButton(
            text = s.findAlbumBtn,
            onClick = { onLookup(codeOrLink) },
            icon = Icons.Rounded.Search,
            isPrimary = false,
            isLoading = isBusy && lookupInvite == null,
            enabled = codeOrLink.isNotBlank() && !isBusy,
            modifier = Modifier.fillMaxWidth().testTag("lookup_album_invite_button")
        )

        if (lookupInvite != null) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MemoraGreen.copy(alpha = 0.14f))
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = lookupInvite.albumTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        modifier = Modifier.testTag("join_album_preview_title")
                    )
                    if (lookupInvite.passwordProtected) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MemoraOcean, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.passwordRequiredNotice, style = MaterialTheme.typography.bodySmall, color = MemoraOcean)
                        }
                    }
                }
            }
        }

        if (needsPassword) {
            Spacer(Modifier.height(10.dp))
            GlassInput(
                value = password,
                onValueChange = { password = it.take(40) },
                label = s.enterAlbumPasswordLabel,
                leadingIcon = Icons.Rounded.Lock,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.testTag("join_album_password_input")
            )
        }

        if (!localizedError.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MemoraDanger.copy(alpha = 0.14f))
                    .padding(10.dp)
                    .testTag("join_album_error_banner")
            ) {
                Text(localizedError, style = MaterialTheme.typography.bodySmall, color = MemoraDanger)
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                text = s.cancel,
                onClick = onDismiss,
                isPrimary = false,
                enabled = !isBusy,
                modifier = Modifier.weight(1f)
            )
            GlassButton(
                text = s.joinAlbum,
                onClick = { onJoin(codeOrLink, password) },
                isLoading = isBusy,
                enabled = codeOrLink.isNotBlank() && !isBusy,
                modifier = Modifier.weight(1f).testTag("confirm_join_album_button")
            )
        }
    }
}

