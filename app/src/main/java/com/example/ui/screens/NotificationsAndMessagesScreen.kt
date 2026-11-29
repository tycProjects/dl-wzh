package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.NotificationItem
import com.example.data.model.NotificationKind
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.ui.components.AvatarView
import com.example.ui.components.EmptyStateGlassCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassInput
import com.example.ui.components.GlassModal
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.notificationMessage
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraOcean
import java.text.DateFormat
import java.util.Date

@Composable
fun NotificationsScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    notificationsState: UiState<List<NotificationItem>>,
    onMarkAllRead: (List<NotificationItem>) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    BackHandler(onBack = onBack)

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
                        modifier = Modifier.testTag("notifications_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.close,
                            tint = palette.inkPrimary
                        )
                    }
                    Text(
                        text = s.notifications,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val items = (notificationsState as? UiState.Success)?.data.orEmpty()
                    if (items.any { !it.read }) {
                        TextButton(
                            onClick = { onMarkAllRead(items) },
                            modifier = Modifier.testTag("notifications_mark_all_read")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                tint = MemoraOcean,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(s.markAllRead, color = MemoraOcean)
                        }
                    }
                    LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (notificationsState) {
            UiState.Loading -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassSkeletonCard()
                    GlassSkeletonCard()
                }
            }

            is UiState.Error -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = notificationsState.message,
                        color = MemoraDanger,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            is UiState.Success -> {
                val list = notificationsState.data
                if (list.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateGlassCard(
                            icon = Icons.Rounded.NotificationsNone,
                            title = s.notifEmptyTitle,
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
                        items(list, key = { it.id }) { item ->
                            val kind = NotificationKind.fromRaw(item.type)
                            val msg = s.notificationMessage(kind, item.actorName)
                            val timeText = item.createdAt?.toDate()?.let {
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(it)
                            }.orEmpty()

                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                strongSurface = !item.read,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarView(
                                        displayName = item.actorName,
                                        avatarBase64 = item.actorAvatar,
                                        size = 44.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (item.read) FontWeight.Normal else FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                        if (item.previewText.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = item.previewText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (timeText.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = timeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkSecondary.copy(alpha = 0.75f)
                                            )
                                        }
                                    }
                                    if (!item.read) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MemoraOcean)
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

@Composable
fun MessagesScreen(
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    currentUser: UserAccount,
    friendsProfiles: List<PublicProfile>,
    allProfiles: List<PublicProfile>,
    conversationsState: UiState<List<Conversation>>,
    activeThreadId: String?,
    activeMessagesState: UiState<List<ChatMessage>>,
    onOpenThread: (String?) -> Unit,
    onStartChatWithFriend: (PublicProfile) -> Unit,
    onSendMessage: (recipient: PublicProfile, text: String, onSent: () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    var showNewChatModal by remember { mutableStateOf(false) }
    var draftMessage by remember(activeThreadId) { mutableStateOf("") }

    BackHandler {
        if (activeThreadId != null) {
            onOpenThread(null)
        } else {
            onBack()
        }
    }

    val profileByUid = remember(allProfiles) { allProfiles.associateBy { it.uid } }

    if (activeThreadId != null) {
        val convos = (conversationsState as? UiState.Success)?.data.orEmpty()
        val activeConvo = convos.firstOrNull { it.id == activeThreadId }
        val otherUid = activeConvo?.participantUids?.firstOrNull { it != currentUser.uid }
            ?: activeThreadId.split("_").firstOrNull { it != currentUser.uid }.orEmpty()
        val recipientProfile = profileByUid[otherUid] ?: PublicProfile(
            uid = otherUid,
            displayName = activeConvo?.participantNames?.get(otherUid) ?: "Memora Friend",
            username = activeConvo?.participantNames?.get(otherUid)?.lowercase()?.replace(" ", "_") ?: "friend"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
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
                            onClick = { onOpenThread(null) },
                            modifier = Modifier.testTag("chat_thread_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = s.close,
                                tint = palette.inkPrimary
                            )
                        }
                        AvatarView(
                            displayName = recipientProfile.displayName,
                            avatarBase64 = recipientProfile.avatarData,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = recipientProfile.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (recipientProfile.username.isNotBlank()) {
                                Text(
                                    text = "@${recipientProfile.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                    LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeMessagesState) {
                    UiState.Loading -> {
                        GlassSkeletonCard()
                    }

                    is UiState.Error -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(activeMessagesState.message, color = MemoraDanger)
                        }
                    }

                    is UiState.Success -> {
                        val msgs = activeMessagesState.data
                        if (msgs.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                EmptyStateGlassCard(
                                    icon = Icons.AutoMirrored.Rounded.Chat,
                                    title = recipientProfile.displayName,
                                    description = s.startChatPrompt,
                                    modifier = Modifier.widthIn(max = 460.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                items(msgs, key = { it.id }) { msg ->
                                    val isMine = msg.senderId == currentUser.uid
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                                    ) {
                                        val bubbleShape = RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomStart = if (isMine) 20.dp else 6.dp,
                                            bottomEnd = if (isMine) 6.dp else 20.dp
                                        )
                                        Box(
                                            modifier = Modifier
                                                .widthIn(max = 280.dp)
                                                .clip(bubbleShape)
                                                .then(
                                                    if (isMine) Modifier.background(MemoraBrandGradient)
                                                    else Modifier.background(palette.glassSurfaceStrong)
                                                )
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        ) {
                                            Column {
                                                Text(
                                                    text = msg.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isMine) Color.White else palette.inkPrimary
                                                )
                                                msg.createdAt?.toDate()?.let { d ->
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = DateFormat.getTimeInstance(DateFormat.SHORT).format(d),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isMine) Color.White.copy(alpha = 0.78f)
                                                        else palette.inkSecondary.copy(alpha = 0.7f)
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

            Spacer(Modifier.height(8.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                strongSurface = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassInput(
                        value = draftMessage,
                        onValueChange = { draftMessage = it.take(500) },
                        label = s.typeMessageHint,
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.weight(1f).testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .testTag("chat_send_button")
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (draftMessage.isNotBlank()) MemoraBrandGradient
                                else androidx.compose.ui.graphics.SolidColor(Color.Gray.copy(alpha = 0.35f))
                            )
                            .clickable(enabled = draftMessage.isNotBlank()) {
                                val textToSend = draftMessage.trim()
                                onSendMessage(recipientProfile, textToSend) {
                                    draftMessage = ""
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = s.sendBtn,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        return
    }

    // Conversations List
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
                        modifier = Modifier.testTag("messages_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.close,
                            tint = palette.inkPrimary
                        )
                    }
                    Text(
                        text = s.messages,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    LanguageTogglePill(language = language, onToggle = onToggleLanguage)
                    if (friendsProfiles.isNotEmpty()) {
                        IconButton(
                            onClick = { showNewChatModal = true },
                            modifier = Modifier.testTag("new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = s.messageBtn,
                                tint = MemoraOcean
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (conversationsState) {
            UiState.Loading -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassSkeletonCard()
                    GlassSkeletonCard()
                }
            }

            is UiState.Error -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(conversationsState.message, color = MemoraDanger)
                }
            }

            is UiState.Success -> {
                val convos = conversationsState.data
                if (convos.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateGlassCard(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            title = s.messagesEmptyTitle,
                            description = s.messagesEmptyDesc,
                            actionLabel = if (friendsProfiles.isNotEmpty()) s.messageBtn else null,
                            onAction = if (friendsProfiles.isNotEmpty()) {
                                { showNewChatModal = true }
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
                        items(convos, key = { it.id }) { convo ->
                            val otherUid = convo.participantUids.firstOrNull { it != currentUser.uid }.orEmpty()
                            val profile = profileByUid[otherUid]
                            val otherName = profile?.displayName
                                ?: convo.participantNames[otherUid]
                                ?: "Memora Friend"
                            val timeText = convo.updatedAt?.toDate()?.let { d ->
                                DateFormat.getTimeInstance(DateFormat.SHORT).format(d)
                            }.orEmpty()

                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onOpenThread(convo.id) },
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarView(
                                        displayName = otherName,
                                        avatarBase64 = profile?.avatarData.orEmpty(),
                                        size = 48.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = otherName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (timeText.isNotBlank()) {
                                                Text(
                                                    text = timeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkSecondary
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = convo.lastMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

    if (showNewChatModal) {
        GlassModal(onDismiss = { showNewChatModal = false }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.messageBtn,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary
                )
                IconButton(onClick = { showNewChatModal = false }) {
                    Icon(Icons.Rounded.Close, contentDescription = s.close, tint = palette.inkPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.height(260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(friendsProfiles, key = { it.uid }) { friend ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showNewChatModal = false
                            onStartChatWithFriend(friend)
                        },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarView(friend.displayName, friend.avatarData, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(friend.displayName, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                                Text("@${friend.username}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
