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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.AddisGold
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.HabeshaCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.EthioTikViewModel

@Composable
fun InboxScreen(
    viewModel: EthioTikViewModel,
    onOpenChatThread: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNewChatDialog by remember { mutableStateOf(false) }

    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val creators by viewModel.publicCreators.collectAsStateWithLifecycle()

    val unreadCount = remember(notifications) { notifications.count { it.unread } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Inbox",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            OutlinedButton(
                onClick = { showNewChatDialog = true },
                modifier = Modifier.testTag("new_dm_button"),
            ) {
                Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Chat")
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = EthioEmerald,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (unreadCount > 0) "Activity ($unreadCount)" else "Activity") },
                icon = { Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("inbox_tab_activity"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Messages (${conversations.size})") },
                icon = { Icon(Icons.Filled.MarkChatUnread, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("inbox_tab_messages"),
            )
        }

        when (selectedTab) {
            0 -> {
                if (notifications.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = AddisGold, modifier = Modifier.size(48.dp))
                            Text("All Caught Up", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Likes, comments, new followers, and mentions appear here in real time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            NotificationCard(
                                notif = notif,
                                onClick = {
                                    if (notif.unread) viewModel.markNotificationRead(notif.id)
                                },
                            )
                        }
                    }
                }
            }

            1 -> {
                if (conversations.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(Icons.Filled.ChatBubble, contentDescription = null, tint = EthioEmerald, modifier = Modifier.size(48.dp))
                            Text("No Direct Messages Yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap 'New Chat' to message another creator on Ethio Tik.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            ConversationRow(
                                conversation = conv,
                                currentUserId = viewModel.currentUserId,
                                onClick = {
                                    viewModel.openConversation(conv.id)
                                    onOpenChatThread(conv.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewChatDialog) {
        val otherCreators = creators.filter { it.userId != viewModel.currentUserId }
        AlertDialog(
            onDismissRequest = { showNewChatDialog = false },
            title = { Text("Start Direct Message") },
            text = {
                if (otherCreators.isEmpty()) {
                    Text(
                        "No other public creators have signed in yet. Once another user joins Ethio Tik, you can start a real-time chat here.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(otherCreators, key = { it.id }) { creator ->
                            Surface(
                                onClick = {
                                    viewModel.startConversationWith(creator) { convId ->
                                        showNewChatDialog = false
                                        onOpenChatThread(convId)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CreatorAvatar(creator.avatarUrl, creator.displayName, size = 38.dp)
                                    Column {
                                        Text(creator.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "@${creator.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNewChatDialog = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun NotificationCard(
    notif: UserNotification,
    onClick: () -> Unit,
) {
    val (icon, tint) = when (notif.type) {
        "like" -> Icons.Filled.Favorite to HabeshaCrimson
        "comment" -> Icons.Filled.ChatBubble to AddisGold
        "follow" -> Icons.Filled.PersonAdd to EthioEmerald
        "live" -> Icons.Filled.LiveTv to HabeshaCrimson
        else -> Icons.Filled.Notifications to EthioEmerald
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (notif.unread) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatRelativeTimestamp(notif.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (notif.unread) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(EthioEmerald),
                )
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    currentUserId: String,
    onClick: () -> Unit,
) {
    val otherId = conversation.participantIds.firstOrNull { it != currentUserId } ?: ""
    val otherName = conversation.participantNames[otherId] ?: "Creator"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CreatorAvatar(avatarUrl = "", displayName = otherName, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(otherName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        formatRelativeTimestamp(conversation.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = conversation.lastMessage.ifBlank { "Tap to start chatting" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    conversationId: String,
    viewModel: EthioTikViewModel,
    onBack: () -> Unit,
) {
    LaunchedEffect(conversationId) {
        viewModel.openConversation(conversationId)
    }

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
    val conversation = conversations.firstOrNull { it.id == conversationId }
    val otherId = conversation?.participantIds?.firstOrNull { it != viewModel.currentUserId } ?: ""
    val otherName = conversation?.participantNames?.get(otherId) ?: "Direct Message"

    var messageDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        TopAppBar(
            title = { Text(otherName) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val state = messagesState) {
                is UiState.Loading -> CircularProgressIndicator(
                    color = EthioEmerald,
                    modifier = Modifier.align(Alignment.Center),
                )

                is UiState.Error -> Text(
                    text = state.message,
                    color = HabeshaCrimson,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                )

                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Text(
                            text = "Say Selam to $otherName!",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.data, key = { it.id }) { msg ->
                                val isMine = msg.senderId == viewModel.currentUserId
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isMine) EthioEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isMine) MaterialTheme.colorScheme.onPrimary else Color.White,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = formatRelativeTimestamp(msg.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMine) {
                                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = messageDraft,
                onValueChange = { if (it.length <= 1000) messageDraft = it },
                placeholder = { Text("Write a message...") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dm_input_field"),
            )
            IconButton(
                onClick = {
                    val conv = conversation ?: return@IconButton
                    if (messageDraft.isNotBlank()) {
                        val toSend = messageDraft
                        viewModel.sendMessage(conv, toSend) {
                            messageDraft = ""
                        }
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(EthioEmerald)
                    .testTag("dm_send_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send message",
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}
