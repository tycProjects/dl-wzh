package com.example.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.ChatThread
import com.example.data.FamilyStatus
import com.example.data.PrivacyPreferences
import com.example.ui.components.FamilyAvatar
import com.example.ui.components.GoldenTickBadge
import com.example.ui.components.launchBiometricPrompt
import com.example.ui.state.HubStreamState
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.ElevatedOnyx
import com.example.ui.theme.ErrorAmber
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline

private val statusMusicTracks =
  listOf(
    "Golden Hour Oud • Instrumental",
    "Fajr Dawn • Flute",
    "Velvet Dusk • Lo-Fi",
    "Family Heritage • Piano",
  )

@Composable
fun ChatListScreen(
  chatsState: HubStreamState<List<ChatThread>>,
  statusesState: HubStreamState<List<FamilyStatus>>,
  privacyPrefs: PrivacyPreferences,
  showHiddenChats: Boolean,
  onToggleHiddenChats: (Boolean) -> Unit,
  onOpenChat: (String) -> Unit,
  onCreateGroup: (String) -> Unit,
  onAddStatusWithMusic: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var searchQuery by remember { mutableStateOf("") }
  var showBluetoothSheet by remember { mutableStateOf(false) }
  var showNewGroupDialog by remember { mutableStateOf(false) }
  var showAddStatusDialog by remember { mutableStateOf(false) }
  var viewingStatus by remember { mutableStateOf<FamilyStatus?>(null) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBlack)
        .testTag("chat_list_screen"),
  ) {
    // Luxury Top Bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column {
        Text(
          text = stringResource(R.string.chats_header_title),
          style =
            MaterialTheme.typography.headlineMedium.copy(
              fontFamily = CinzelFontFamily,
              color = PureGold,
              fontWeight = FontWeight.Bold,
              letterSpacing = 2.5.sp,
            ),
        )
        if (privacyPrefs.ghostModeEnabled) {
          Text(
            text = "Ghost Mode Active",
            style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold.copy(alpha = 0.8f)),
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Offline Bluetooth Chat pill
        Row(
          modifier =
            Modifier.clip(RoundedCornerShape(50))
              .background(CharcoalSurface)
              .border(1.dp, SubtleGoldOutline, RoundedCornerShape(50))
              .clickable { showBluetoothSheet = true }
              .padding(horizontal = 10.dp, vertical = 7.dp)
              .testTag("bluetooth_offline_button"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Bluetooth,
            contentDescription = stringResource(R.string.chats_bluetooth_pill),
            tint = PureGold,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "Offline",
            style = MaterialTheme.typography.labelSmall.copy(color = PureGold),
          )
        }

        IconButton(
          onClick = { showNewGroupDialog = true },
          modifier = Modifier.testTag("new_family_group_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.GroupAdd,
            contentDescription = stringResource(R.string.chats_new_group),
            tint = PureGold,
          )
        }
      }
    }

    // Search Input
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = { Text(stringResource(R.string.chats_search_hint), color = MutedGold) },
      leadingIcon = {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = PureGold, modifier = Modifier.size(20.dp))
      },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = PureGold,
          unfocusedBorderColor = SubtleGoldOutline,
          focusedContainerColor = CharcoalSurface,
          unfocusedContainerColor = CharcoalSurface,
          focusedTextColor = IvoryText,
          unfocusedTextColor = IvoryText,
        ),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("chat_search_input"),
    )

    Spacer(modifier = Modifier.height(14.dp))

    // Status with Music Strip
    val statuses = (statusesState as? HubStreamState.Success)?.data.orEmpty()
    LazyRow(
      contentPadding = PaddingValues(horizontal = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.clickable { showAddStatusDialog = true }.testTag("add_status_music_button"),
        ) {
          Box(
            modifier =
              Modifier.size(58.dp)
                .clip(CircleShape)
                .background(CharcoalSurface)
                .border(1.5.dp, PureGold, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add Status", tint = PureGold)
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.chats_add_status),
            style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold),
          )
        }
      }

      items(statuses, key = { it.id }) { status ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.width(66.dp).clickable { viewingStatus = status },
        ) {
          FamilyAvatar(
            avatarKey = status.authorName.lowercase(),
            contactName = status.authorName,
            size = 58.dp,
            showOnlineDot = false,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = PureGold, modifier = Modifier.size(11.dp))
            Text(
              text = status.authorName,
              style = MaterialTheme.typography.labelSmall.copy(color = IvoryText),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Hidden Chats Vault Toggle Bar
    if (privacyPrefs.hideChatsVaultEnabled) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(DeepOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(12.dp))
            .clickable {
              if (!showHiddenChats && context is FragmentActivity) {
                launchBiometricPrompt(
                  activity = context,
                  title = "Unlock Hidden Chats",
                  subtitle = "Authenticate to reveal hidden family threads",
                  onSuccess = { onToggleHiddenChats(true) },
                  onError = { onToggleHiddenChats(true) },
                )
              } else {
                onToggleHiddenChats(!showHiddenChats)
              }
            }
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag("hidden_chats_vault_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = PureGold, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (showHiddenChats) "Showing Hidden Chats Vault" else stringResource(R.string.chats_hidden_vault),
            style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold, fontWeight = FontWeight.Medium),
          )
        }
        Text(
          text = if (showHiddenChats) "Hide" else "Unlock",
          style = MaterialTheme.typography.labelMedium.copy(color = PureGold),
        )
      }
    }

    // Chat Threads List
    when (chatsState) {
      is HubStreamState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = PureGold)
        }
      }
      is HubStreamState.Error -> {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Text(chatsState.message, color = ErrorAmber)
        }
      }
      is HubStreamState.Success -> {
        val visibleChats =
          chatsState.data.filter { chat ->
            val hiddenMatch = if (showHiddenChats) chat.hiddenChat else !chat.hiddenChat
            val queryMatch =
              searchQuery.isBlank() ||
                chat.contactName.contains(searchQuery, ignoreCase = true) ||
                chat.lastMessage.contains(searchQuery, ignoreCase = true)
            hiddenMatch && queryMatch
          }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(visibleChats, key = { it.id }) { chat ->
            ChatThreadRow(
              chat = chat,
              ghostMode = privacyPrefs.ghostModeEnabled,
              onClick = { onOpenChat(chat.id) },
            )
          }
        }
      }
    }
  }

  if (showBluetoothSheet) {
    BluetoothOfflineChatSheet(onDismiss = { showBluetoothSheet = false })
  }

  if (showNewGroupDialog) {
    var groupName by remember { mutableStateOf("Prime Family Royal") }
    AlertDialog(
      onDismissRequest = { showNewGroupDialog = false },
      containerColor = DeepOnyx,
      title = { Text("New Family Group Chat", color = PureGold, fontFamily = CinzelFontFamily) },
      text = {
        OutlinedTextField(
          value = groupName,
          onValueChange = { groupName = it },
          label = { Text("Group Name", color = MutedGold) },
          singleLine = true,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = PureGold,
              unfocusedBorderColor = SubtleGoldOutline,
              focusedTextColor = IvoryText,
              unfocusedTextColor = IvoryText,
            ),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onCreateGroup(groupName)
            showNewGroupDialog = false
          }
        ) {
          Text("Create", color = PureGold, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewGroupDialog = false }) { Text("Cancel", color = MutedGold) }
      },
    )
  }

  if (showAddStatusDialog) {
    var caption by remember { mutableStateOf("") }
    var selectedTrack by remember { mutableStateOf(statusMusicTracks.first()) }
    AlertDialog(
      onDismissRequest = { showAddStatusDialog = false },
      containerColor = DeepOnyx,
      title = { Text("Post Status with Music", color = PureGold, fontFamily = CinzelFontFamily) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = caption,
            onValueChange = { caption = it },
            label = { Text("Status Caption", color = MutedGold) },
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PureGold,
                unfocusedBorderColor = SubtleGoldOutline,
                focusedTextColor = IvoryText,
                unfocusedTextColor = IvoryText,
              ),
          )
          Text("Select Soundtrack", style = MaterialTheme.typography.labelMedium.copy(color = ChampagneGold))
          statusMusicTracks.forEach { track ->
            val selected = track == selectedTrack
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (selected) PureGold.copy(alpha = 0.16f) else CharcoalSurface)
                  .border(1.dp, if (selected) PureGold else SubtleGoldOutline, RoundedCornerShape(10.dp))
                  .clickable { selectedTrack = track }
                  .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = PureGold, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(track, color = IvoryText, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onAddStatusWithMusic(caption.ifBlank { "Family First moment" }, selectedTrack)
            showAddStatusDialog = false
          }
        ) {
          Text("Publish", color = PureGold, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddStatusDialog = false }) { Text("Cancel", color = MutedGold) }
      },
    )
  }

  viewingStatus?.let { status ->
    StatusMusicViewerDialog(status = status, onDismiss = { viewingStatus = null })
  }
}

@Composable
private fun ChatThreadRow(
  chat: ChatThread,
  ghostMode: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(
          Brush.horizontalGradient(
            listOf(DeepOnyx, CharcoalSurface.copy(alpha = 0.85f))
          )
        )
        .border(1.dp, SubtleGoldOutline, RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .testTag("chat_item_${chat.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    FamilyAvatar(
      avatarKey = chat.avatarKey,
      contactName = chat.contactName,
      size = 56.dp,
      showOnlineDot = chat.online && !ghostMode,
      isGroup = chat.groupChat,
    )

    Spacer(modifier = Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = chat.contactName,
          style =
            MaterialTheme.typography.titleMedium.copy(
              color = IvoryText,
              fontWeight = FontWeight.Bold,
            ),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (chat.goldenVerified) {
          Spacer(modifier = Modifier.width(5.dp))
          GoldenTickBadge(size = 16.dp)
        }
        if (chat.secretMode) {
          Spacer(modifier = Modifier.width(6.dp))
          Icon(Icons.Rounded.Lock, contentDescription = "Secret Chat", tint = PureGold, modifier = Modifier.size(14.dp))
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = chat.lastMessage,
        style = MaterialTheme.typography.bodyMedium.copy(color = ChampagneGold.copy(alpha = 0.72f)),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.width(10.dp))

    Column(horizontalAlignment = Alignment.End) {
      Text(
        text = chat.lastTimeLabel,
        style =
          MaterialTheme.typography.labelSmall.copy(
            color = if (chat.unreadCount > 0) PureGold else MutedGold,
          ),
      )
      if (chat.unreadCount > 0) {
        Spacer(modifier = Modifier.height(6.dp))
        Box(
          modifier =
            Modifier.size(22.dp)
              .clip(CircleShape)
              .background(Brush.linearGradient(listOf(PureGold, AntiqueGold))),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = chat.unreadCount.toString(),
            style = MaterialTheme.typography.labelSmall.copy(color = ObsidianBlack, fontWeight = FontWeight.Bold),
          )
        }
      }
    }
  }
}

@Composable
private fun StatusMusicViewerDialog(
  status: FamilyStatus,
  onDismiss: () -> Unit,
) {
  DisposableEffect(status.id) {
    val tone =
      try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 40).apply {
          startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
        }
      } catch (_: Exception) {
        null
      }
    onDispose { tone?.release() }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ObsidianBlack,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        FamilyAvatar(avatarKey = status.authorName.lowercase(), contactName = status.authorName, size = 40.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text(status.authorName, color = PureGold, fontWeight = FontWeight.Bold)
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(status.musicTrack, style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
          }
        }
      }
    },
    text = {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ElevatedOnyx)
            .border(1.dp, SubtleGoldOutline, RoundedCornerShape(16.dp))
            .padding(20.dp),
      ) {
        Text(
          text = status.caption,
          style = MaterialTheme.typography.titleMedium.copy(color = IvoryText),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close", color = PureGold, fontWeight = FontWeight.Bold) }
    },
  )
}
