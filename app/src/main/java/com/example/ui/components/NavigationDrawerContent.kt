package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConversationEntity
import com.example.domain.model.AppDestination
import com.example.domain.model.ConnectionStatus
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PureBlack

@Composable
fun NavigationDrawerContent(
    currentDestination: AppDestination,
    activeConversationId: String?,
    conversations: List<ConversationEntity>,
    searchQuery: String,
    connectionStatus: ConnectionStatus,
    onSearchChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalIqEditColors.current
    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(extra.sidebarBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        IqEditBrandHeader(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onNewChat,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("new_chat_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryGreen,
                contentColor = PureBlack
            )
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "New Chat",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Primary Workspace Navigation
        DrawerNavItem(
            label = "AI Chat",
            icon = if (currentDestination == AppDestination.CHAT) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
            selected = currentDestination == AppDestination.CHAT,
            onClick = { onNavigate(AppDestination.CHAT) },
            testTag = "nav_chat"
        )
        DrawerNavItem(
            label = "AI Tools",
            icon = if (currentDestination == AppDestination.TOOLS || currentDestination == AppDestination.TOOL_WORKSPACE)
                Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
            selected = currentDestination == AppDestination.TOOLS || currentDestination == AppDestination.TOOL_WORKSPACE,
            onClick = { onNavigate(AppDestination.TOOLS) },
            testTag = "nav_tools"
        )
        DrawerNavItem(
            label = "Image Studio",
            icon = if (currentDestination == AppDestination.IMAGE_STUDIO) Icons.Filled.Image else Icons.Outlined.Image,
            selected = currentDestination == AppDestination.IMAGE_STUDIO,
            onClick = { onNavigate(AppDestination.IMAGE_STUDIO) },
            testTag = "nav_image_studio"
        )
        DrawerNavItem(
            label = "API Settings",
            icon = if (currentDestination == AppDestination.API_SETTINGS) Icons.Filled.Key else Icons.Outlined.Key,
            selected = currentDestination == AppDestination.API_SETTINGS,
            badgeText = when (connectionStatus) {
                is ConnectionStatus.Connected -> "Live"
                is ConnectionStatus.RequiresFirebase -> "Setup"
                is ConnectionStatus.Error -> "Error"
                else -> null
            },
            onClick = { onNavigate(AppDestination.API_SETTINGS) },
            testTag = "nav_api_settings"
        )
        DrawerNavItem(
            label = "User Settings",
            icon = if (currentDestination == AppDestination.USER_SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
            selected = currentDestination == AppDestination.USER_SETTINGS,
            onClick = { onNavigate(AppDestination.USER_SETTINGS) },
            testTag = "nav_user_settings"
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = extra.subtleBorder)
        Spacer(modifier = Modifier.height(10.dp))

        // Search Conversations
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    "Search chats...",
                    style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = "Search conversations",
                    tint = extra.mutedText,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = extra.mutedText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PrimaryGreen,
                unfocusedBorderColor = extra.subtleBorder,
                focusedContainerColor = extra.cardElevated,
                unfocusedContainerColor = extra.cardElevated
            ),
            textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_conversations_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "CHAT HISTORY",
            style = MaterialTheme.typography.labelSmall.copy(
                color = extra.mutedText,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )

        if (conversations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (searchQuery.isNotBlank()) "No matching conversations" else "No saved chats yet.\nStart a conversation!",
                    style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(conversations, key = { it.id }) { conv ->
                    val isSelected = conv.id == activeConversationId && currentDestination == AppDestination.CHAT
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) PrimaryGreen.copy(alpha = 0.14f)
                                else extra.cardElevated.copy(alpha = 0.45f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) PrimaryGreen.copy(alpha = 0.45f) else extra.subtleBorder.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectConversation(conv.id) }
                            .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) PrimaryGreen else MaterialTheme.colorScheme.onSurface
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (conv.lastMessagePreview.isNotBlank()) {
                                Text(
                                    text = conv.lastMessagePreview,
                                    style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                renameInput = conv.title
                                renameTarget = conv
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "Rename conversation",
                                tint = extra.mutedText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteConversation(conv.id) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete conversation",
                                tint = extra.mutedText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val target = renameTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameConversation(target.id, renameInput)
                        renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DrawerNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeText: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    val extra = LocalIqEditColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) PrimaryGreen.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) PrimaryGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) PrimaryGreen else MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.weight(1f)
        )
        if (badgeText != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(extra.cardElevated)
                    .border(
                        1.dp,
                        if (badgeText == "Live") PrimaryGreen.copy(alpha = 0.45f) else extra.subtleBorder,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (badgeText == "Live") {
                    PulsingStatusOrb(color = PrimaryGreen, size = 6.dp)
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (badgeText == "Live") PrimaryGreen else extra.mutedText,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}
