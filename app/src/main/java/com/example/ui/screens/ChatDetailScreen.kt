package com.example.ui.screens

import android.Manifest
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.LanguageCloneResult
import com.example.data.PrivacyPreferences
import com.example.ui.components.FamilyAvatar
import com.example.ui.components.GoldenTickBadge
import com.example.ui.components.primeChatThemes
import com.example.ui.components.resolveChatTheme
import com.example.ui.components.speakWithVoiceClone
import com.example.ui.state.AiMotionStoryBundle
import com.example.ui.state.AiTaskState
import com.example.ui.state.HubStreamState
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.DeepOnyx
import com.example.ui.theme.ElevatedOnyx
import com.example.ui.theme.ErrorAmber
import com.example.ui.theme.IvoryText
import com.example.ui.theme.MutedGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import com.example.ui.theme.SubtleGoldOutline
import kotlinx.coroutines.delay

private val luxuryStickers =
  listOf(
    "Royal Crown",
    "Assalam o Alaikum",
    "Family First",
    "Jummah Mubarak",
    "Golden Dua",
    "Warm Chai",
  )

private val voiceCloneProfiles =
  listOf("Natural", "Warm Elder", "Crisp Studio", "Royal Narrator")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatDetailScreen(
  chat: ChatThread,
  messagesState: HubStreamState<List<ChatMessage>>,
  privacyPrefs: PrivacyPreferences,
  smartReplies: List<String>,
  smartRepliesLoading: Boolean,
  aiFeedbackError: String?,
  translatingMessageId: String?,
  languageCloneState: AiTaskState<LanguageCloneResult>,
  callSummaryState: AiTaskState<String>,
  photoStoryState: AiTaskState<AiMotionStoryBundle>,
  onBack: () -> Unit,
  onSendMessage: (text: String, type: String, voiceProfile: String?, mediaCaption: String?, destructSec: Int?) -> Unit,
  onToggleSecretMode: () -> Unit,
  onToggleHiddenChat: () -> Unit,
  onThemeSelected: (String) -> Unit,
  onFetchSmartReplies: (List<ChatMessage>) -> Unit,
  onTranslateMessage: (ChatMessage, String) -> Unit,
  onMarkPhotoDestroyed: (String) -> Unit,
  onRunLanguageClone: (String) -> Unit,
  onResetLanguageClone: () -> Unit,
  onSummarizeCall: (String) -> Unit,
  onResetCallSummary: () -> Unit,
  onGeneratePhotoToVideo: (Bitmap, String) -> Unit,
  onResetPhotoStory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val themeSpec = resolveChatTheme(chat.themeId.ifBlank { privacyPrefs.activeChatTheme })
  var inputText by remember { mutableStateOf("") }
  var showStickerBar by remember { mutableStateOf(false) }
  var showVoiceDialog by remember { mutableStateOf(false) }
  var showThemeDialog by remember { mutableStateOf(false) }
  var showLanguageClone by remember { mutableStateOf(false) }
  var showCallSummary by remember { mutableStateOf(false) }
  var showPhotoToVideo by remember { mutableStateOf(false) }
  var showTranslatePickerFor by remember { mutableStateOf<ChatMessage?>(null) }
  var activeVoiceProfile by remember { mutableStateOf(voiceCloneProfiles.first()) }
  var overflowOpen by remember { mutableStateOf(false) }

  var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
  DisposableEffect(context) {
    var createdTts: TextToSpeech? = null
    createdTts = TextToSpeech(context.applicationContext) { _ -> ttsInstance = createdTts }
    onDispose { createdTts?.shutdown() }
  }

  val selfDestructPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) {
        onSendMessage(
          "Private Family Moment (Tap to view • 10s)",
          "SELF_DESTRUCT_PHOTO",
          null,
          "Protected Self-Destruct Photo",
          10,
        )
      }
    }

  val photoToVideoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) {
        val bitmap =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
          } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
          }
        onGeneratePhotoToVideo(bitmap, "Prime Family Memory")
      }
    }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) showVoiceDialog = true
    }

  val messages = (messagesState as? HubStreamState.Success)?.data.orEmpty()
  val listState = rememberLazyListState()
  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(listOf(themeSpec.backdropTop, themeSpec.backdropBottom))
        )
        .imePadding()
        .testTag("chat_detail_screen"),
  ) {
    // Top App Bar
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(ObsidianBlack.copy(alpha = 0.94f))
          .border(1.dp, SubtleGoldOutline)
          .padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = PureGold)
      }

      FamilyAvatar(
        avatarKey = chat.avatarKey,
        contactName = chat.contactName,
        size = 42.dp,
        showOnlineDot = chat.online && !privacyPrefs.ghostModeEnabled,
        isGroup = chat.groupChat,
      )

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = chat.contactName,
            style = MaterialTheme.typography.titleMedium.copy(color = IvoryText, fontWeight = FontWeight.Bold),
          )
          if (chat.goldenVerified) {
            Spacer(modifier = Modifier.width(4.dp))
            GoldenTickBadge(size = 15.dp)
          }
        }
        Text(
          text =
            when {
              chat.secretMode -> "Secret Chat • Disappearing Mode"
              privacyPrefs.ghostModeEnabled -> "Ghost Mode"
              chat.online -> "Online • ${themeSpec.label}"
              else -> chat.contactRole
            },
          style = MaterialTheme.typography.labelSmall.copy(color = themeSpec.accentColor),
        )
      }

      IconButton(
        onClick = onToggleSecretMode,
        modifier = Modifier.testTag("secret_chat_toggle"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = stringResource(R.string.chat_secret_badge),
          tint = if (chat.secretMode) PureGold else MutedGold,
        )
      }

      Box {
        IconButton(onClick = { overflowOpen = true }) {
          Icon(Icons.Rounded.ColorLens, contentDescription = "Chat Options", tint = PureGold)
        }
        DropdownMenu(
          expanded = overflowOpen,
          onDismissRequest = { overflowOpen = false },
          containerColor = DeepOnyx,
        ) {
          DropdownMenuItem(
            text = { Text("Chat Themes", color = IvoryText) },
            leadingIcon = { Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = PureGold) },
            onClick = {
              overflowOpen = false
              showThemeDialog = true
            },
          )
          DropdownMenuItem(
            text = { Text(if (chat.hiddenChat) "Unhide Chat" else "Hide Chat", color = IvoryText) },
            leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = PureGold) },
            onClick = {
              overflowOpen = false
              onToggleHiddenChat()
            },
          )
          DropdownMenuItem(
            text = { Text("Call Recording Summary", color = IvoryText) },
            leadingIcon = { Icon(Icons.Rounded.Summarize, contentDescription = null, tint = PureGold) },
            onClick = {
              overflowOpen = false
              showCallSummary = true
            },
          )
        }
      }
    }

    if (chat.secretMode) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(PureGold.copy(alpha = 0.12f))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = PureGold, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Secret Chat enabled — end-to-end encrypted & screenshot protected",
          style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold),
        )
      }
    }

    // Message List
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(messages, key = { it.id }) { msg ->
        ChatBubbleItem(
          message = msg,
          accentColor = themeSpec.accentColor,
          isTranslating = translatingMessageId == msg.id,
          onTranslateClick = { showTranslatePickerFor = msg },
          onPlayVoice = {
            val pitch =
              when (msg.voiceProfile) {
                "Warm Elder" -> 0.85f
                "Royal Narrator" -> 0.92f
                else -> 1.0f
              }
            speakWithVoiceClone(ttsInstance, msg.text, "en", pitch = pitch)
          },
          onPhotoDestroyed = { onMarkPhotoDestroyed(msg.id) },
        )
      }
    }

    if (aiFeedbackError != null) {
      Text(
        text = aiFeedbackError,
        style = MaterialTheme.typography.bodyMedium.copy(color = ErrorAmber),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      )
    }

    // Smart Replies Row
    if (smartReplies.isNotEmpty() || smartRepliesLoading) {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (smartRepliesLoading) {
          item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(6.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), color = PureGold, strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Generating Smart Replies...", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
            }
          }
        } else {
          items(smartReplies) { suggestion ->
            AssistChip(
              onClick = { onSendMessage(suggestion, "TEXT", null, null, null) },
              label = { Text(suggestion, color = PureGold) },
              colors = AssistChipDefaults.assistChipColors(containerColor = CharcoalSurface),
              border = androidx.compose.foundation.BorderStroke(1.dp, SubtleGoldOutline),
            )
          }
        }
      }
    }

    // AI & Media Feature Strip
    LazyRow(
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        AiToolChip(
          icon = Icons.Rounded.AutoAwesome,
          label = stringResource(R.string.chat_ai_smart_reply),
          testTag = "ai_smart_reply_button",
          onClick = { onFetchSmartReplies(messages) },
        )
      }
      item {
        AiToolChip(
          icon = Icons.Rounded.RecordVoiceOver,
          label = stringResource(R.string.chat_ai_language_clone),
          testTag = "ai_language_clone_button",
          onClick = { showLanguageClone = true },
        )
      }
      item {
        AiToolChip(
          icon = Icons.Rounded.Movie,
          label = stringResource(R.string.chat_ai_photo_to_video),
          testTag = "ai_photo_to_video_button",
          onClick = { showPhotoToVideo = true },
        )
      }
      item {
        AiToolChip(
          icon = Icons.Rounded.Summarize,
          label = stringResource(R.string.chat_ai_call_summary),
          testTag = "ai_call_summary_button",
          onClick = { showCallSummary = true },
        )
      }
      item {
        AiToolChip(
          icon = Icons.Rounded.Timer,
          label = "10s Photo",
          testTag = "self_destruct_photo_button",
          onClick = {
            selfDestructPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
        )
      }
    }

    // Sticker Bar
    if (showStickerBar) {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().background(DeepOnyx),
      ) {
        items(luxuryStickers) { sticker ->
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(14.dp))
                .background(CharcoalSurface)
                .border(1.dp, PureGold.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .clickable {
                  onSendMessage(sticker, "STICKER", null, null, null)
                  showStickerBar = false
                }
                .padding(horizontal = 14.dp, vertical = 10.dp)
          ) {
            Text(sticker, color = PureGold, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // Composer Row: Sticker + Input + Voice + Voice Clone + Golden Send
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(ObsidianBlack)
          .padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { showStickerBar = !showStickerBar },
        modifier = Modifier.testTag("sticker_button"),
      ) {
        Icon(Icons.Rounded.EmojiEmotions, contentDescription = "Stickers", tint = PureGold)
      }

      OutlinedTextField(
        value = inputText,
        onValueChange = { inputText = it },
        placeholder = { Text(stringResource(R.string.chat_message_hint), color = MutedGold) },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PureGold,
            unfocusedBorderColor = SubtleGoldOutline,
            focusedContainerColor = CharcoalSurface,
            unfocusedContainerColor = CharcoalSurface,
            focusedTextColor = IvoryText,
            unfocusedTextColor = IvoryText,
          ),
        modifier = Modifier.weight(1f).testTag("chat_message_input"),
      )

      IconButton(
        onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
        modifier = Modifier.testTag("voice_message_button"),
      ) {
        Icon(Icons.Rounded.Mic, contentDescription = "Voice Message & Clone", tint = PureGold)
      }

      IconButton(
        onClick = {
          if (inputText.isNotBlank()) {
            onSendMessage(inputText, "TEXT", null, null, null)
            inputText = ""
          }
        },
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(PureGold, AntiqueGold)))
            .testTag("golden_send_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.Send,
          contentDescription = "Send",
          tint = ObsidianBlack,
        )
      }
    }
  }

  // Voice Message & Voice Clone Dialog
  if (showVoiceDialog) {
    var voiceScript by remember { mutableStateOf("Assalam o Alaikum, reaching home in 15 minutes.") }
    AlertDialog(
      onDismissRequest = { showVoiceDialog = false },
      containerColor = DeepOnyx,
      title = { Text("Voice Message & Voice Clone", color = PureGold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = voiceScript,
            onValueChange = { voiceScript = it },
            label = { Text("Spoken / Recorded Note", color = MutedGold) },
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PureGold,
                unfocusedBorderColor = SubtleGoldOutline,
                focusedTextColor = IvoryText,
                unfocusedTextColor = IvoryText,
              ),
          )
          Text("Voice Clone Profile", color = ChampagneGold, style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            voiceCloneProfiles.forEach { profile ->
              val selected = profile == activeVoiceProfile
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(10.dp))
                    .background(if (selected) PureGold else CharcoalSurface)
                    .clickable { activeVoiceProfile = profile }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
              ) {
                Text(profile, color = if (selected) ObsidianBlack else IvoryText, fontWeight = FontWeight.Medium)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onSendMessage(voiceScript, "VOICE", activeVoiceProfile, null, null)
            showVoiceDialog = false
          }
        ) {
          Text("Send Voice", color = PureGold, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showVoiceDialog = false }) { Text("Cancel", color = MutedGold) }
      },
    )
  }

  // Chat Themes Picker
  if (showThemeDialog) {
    AlertDialog(
      onDismissRequest = { showThemeDialog = false },
      containerColor = DeepOnyx,
      title = { Text("Select Chat Theme", color = PureGold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          primeChatThemes.forEach { spec ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(spec.backdropTop)
                  .border(1.dp, spec.accentColor, RoundedCornerShape(12.dp))
                  .clickable {
                    onThemeSelected(spec.id)
                    showThemeDialog = false
                  }
                  .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(spec.accentColor))
              Spacer(modifier = Modifier.width(10.dp))
              Text(spec.label, color = IvoryText, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showThemeDialog = false }) { Text("Close", color = PureGold) }
      },
    )
  }

  // Translate Message Language Picker
  showTranslatePickerFor?.let { targetMsg ->
    AlertDialog(
      onDismissRequest = { showTranslatePickerFor = null },
      containerColor = DeepOnyx,
      title = { Text("Translate with Gemini AI", color = PureGold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("English", "Urdu", "Sindhi", "Pashto", "Arabic").forEach { lang ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(CharcoalSurface)
                  .border(1.dp, SubtleGoldOutline, RoundedCornerShape(10.dp))
                  .clickable {
                    onTranslateMessage(targetMsg, lang)
                    showTranslatePickerFor = null
                  }
                  .padding(12.dp)
            ) {
              Text("Translate to $lang", color = IvoryText)
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showTranslatePickerFor = null }) { Text("Cancel", color = MutedGold) }
      },
    )
  }

  if (showLanguageClone) {
    LanguageCloneBottomSheet(
      state = languageCloneState,
      tts = ttsInstance,
      onRunClone = onRunLanguageClone,
      onDismiss = {
        onResetLanguageClone()
        showLanguageClone = false
      },
    )
  }

  if (showCallSummary) {
    CallSummaryBottomSheet(
      state = callSummaryState,
      onSummarize = onSummarizeCall,
      onDismiss = {
        onResetCallSummary()
        showCallSummary = false
      },
    )
  }

  if (showPhotoToVideo) {
    PhotoToVideoSheet(
      state = photoStoryState,
      onPickPhoto = {
        photoToVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onDismiss = {
        onResetPhotoStory()
        showPhotoToVideo = false
      },
    )
  }
}

@Composable
private fun AiToolChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(50))
        .background(CharcoalSurface)
        .border(1.dp, SubtleGoldOutline, RoundedCornerShape(50))
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = PureGold, modifier = Modifier.size(15.dp))
    Spacer(modifier = Modifier.width(5.dp))
    Text(label, style = MaterialTheme.typography.labelSmall.copy(color = ChampagneGold))
  }
}

@Composable
private fun ChatBubbleItem(
  message: ChatMessage,
  accentColor: Color,
  isTranslating: Boolean,
  onTranslateClick: () -> Unit,
  onPlayVoice: () -> Unit,
  onPhotoDestroyed: () -> Unit,
) {
  val isOutgoing = message.fromMe
  val alignment = if (isOutgoing) Alignment.CenterEnd else Alignment.CenterStart

  var viewingSelfDestruct by remember(message.id) { mutableStateOf(false) }
  var secondsLeft by remember(message.id) { mutableIntStateOf(10) }

  LaunchedEffect(viewingSelfDestruct) {
    if (viewingSelfDestruct && !message.destroyed) {
      while (secondsLeft > 0) {
        delay(1000L)
        secondsLeft -= 1
      }
      viewingSelfDestruct = false
      onPhotoDestroyed()
    }
  }

  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
    Column(
      modifier =
        Modifier.widthIn(max = 300.dp)
          .clip(
            RoundedCornerShape(
              topStart = 18.dp,
              topEnd = 18.dp,
              bottomStart = if (isOutgoing) 18.dp else 4.dp,
              bottomEnd = if (isOutgoing) 4.dp else 18.dp,
            )
          )
          .background(
            if (isOutgoing) Brush.linearGradient(listOf(PureGold, AntiqueGold))
            else Brush.linearGradient(listOf(CharcoalSurface, ObsidianBlack))
          )
          .border(
            width = 1.dp,
            color = if (isOutgoing) PureGold else accentColor.copy(alpha = 0.45f),
            shape =
              RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isOutgoing) 18.dp else 4.dp,
                bottomEnd = if (isOutgoing) 4.dp else 18.dp,
              ),
          )
          .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
      val textColor = if (isOutgoing) ObsidianBlack else IvoryText
      val subColor = if (isOutgoing) ObsidianBlack.copy(alpha = 0.72f) else ChampagneGold.copy(alpha = 0.8f)

      when (message.messageType) {
        "VOICE" -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(onClick = onPlayVoice),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Voice", tint = textColor)
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = textColor)
            Spacer(modifier = Modifier.width(6.dp))
            Column {
              Text("Voice (${message.voiceProfile ?: "Natural"})", color = textColor, fontWeight = FontWeight.Bold)
              Text(message.text, color = subColor, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
        "STICKER" -> {
          Text(
            text = "★ ${message.text} ★",
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
          )
        }
        "SELF_DESTRUCT_PHOTO" -> {
          if (message.destroyed) {
            Text("Self-destruct photo expired", color = subColor, fontWeight = FontWeight.Medium)
          } else if (viewingSelfDestruct) {
            Column {
              Text("PRIVATE FAMILY PHOTO ($secondsLeft s)", color = textColor, fontWeight = FontWeight.Bold)
              Spacer(modifier = Modifier.height(4.dp))
              Text(message.mediaCaption ?: "Golden Family Memory", color = subColor)
            }
          } else {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.clickable { viewingSelfDestruct = true },
            ) {
              Icon(Icons.Rounded.Timer, contentDescription = null, tint = textColor)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Tap to view Self-Destruct Photo (10s)", color = textColor, fontWeight = FontWeight.SemiBold)
            }
          }
        }
        "AI_VIDEO" -> {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Movie, contentDescription = null, tint = textColor)
            Spacer(modifier = Modifier.width(6.dp))
            Column {
              Text(message.mediaCaption ?: "AI Memory Video", color = textColor, fontWeight = FontWeight.Bold)
              Text(message.text, color = subColor, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
        else -> {
          Text(text = message.text, color = textColor, style = MaterialTheme.typography.bodyLarge)
        }
      }

      if (!message.translatedText.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = message.translatedText,
          style = MaterialTheme.typography.bodyMedium.copy(color = subColor, fontWeight = FontWeight.Medium),
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (message.messageType == "TEXT") {
          Row(
            modifier = Modifier.clickable(onClick = onTranslateClick),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isTranslating) {
              CircularProgressIndicator(modifier = Modifier.size(12.dp), color = textColor, strokeWidth = 1.5.dp)
            } else {
              Icon(Icons.Rounded.Translate, contentDescription = "Translate", tint = subColor, modifier = Modifier.size(13.dp))
            }
            Spacer(modifier = Modifier.width(3.dp))
            Text(stringResource(R.string.chat_ai_translate), style = MaterialTheme.typography.labelSmall.copy(color = subColor))
          }
        } else {
          Spacer(modifier = Modifier.width(4.dp))
        }

        Text(
          text = message.timeLabel,
          style = MaterialTheme.typography.labelSmall.copy(color = subColor),
        )
      }
    }
  }
}
