package com.example.ui.state

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CalendarEvent
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.FamilyStatus
import com.example.data.GeminiAiService
import com.example.data.KharchaEntry
import com.example.data.LanguageCloneResult
import com.example.data.PhotoVideoStoryboard
import com.example.data.PrimeFamilyRepository
import com.example.data.PrivacyPreferences
import com.example.data.PrivacyPreferencesStore
import com.example.data.ReelComment
import com.example.data.ReelItem
import com.example.data.SosAlert
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope

private const val TAG = "PrimeHubVM"
private const val STOP_TIMEOUT_MS = 5000L

enum class HubTab {
  CHATS,
  REELS,
  QR,
  FAMILY,
  SETTINGS,
}

sealed interface HubStreamState<out T> {
  data object Loading : HubStreamState<Nothing>
  data class Success<T>(val data: T) : HubStreamState<T>
  data class Error(val message: String) : HubStreamState<Nothing>
}

sealed interface AiTaskState<out T> {
  data object Idle : AiTaskState<Nothing>
  data object Loading : AiTaskState<Nothing>
  data class Success<T>(val data: T) : AiTaskState<T>
  data class Error(val message: String) : AiTaskState<Nothing>
}

data class AiMotionStoryBundle(
  val bitmap: Bitmap,
  val storyboard: PhotoVideoStoryboard,
)

class PrimeHubViewModel(
  private val repository: PrimeFamilyRepository,
  private val aiService: GeminiAiService,
  private val privacyStore: PrivacyPreferencesStore,
  private val currentUserId: String,
  private val initialPhoneNumber: String,
) : ViewModel() {

  private val _selectedTab = MutableStateFlow(HubTab.CHATS)
  val selectedTab: StateFlow<HubTab> = _selectedTab.asStateFlow()

  private val _activeChatId = MutableStateFlow<String?>(null)
  val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

  private val _showHiddenChats = MutableStateFlow(false)
  val showHiddenChats: StateFlow<Boolean> = _showHiddenChats.asStateFlow()

  private val _showPrivacyScreen = MutableStateFlow(false)
  val showPrivacyScreen: StateFlow<Boolean> = _showPrivacyScreen.asStateFlow()

  private val _activeReelIdForComments = MutableStateFlow<String?>(null)
  val activeReelIdForComments: StateFlow<String?> = _activeReelIdForComments.asStateFlow()

  private val _smartReplies = MutableStateFlow<List<String>>(emptyList())
  val smartReplies: StateFlow<List<String>> = _smartReplies.asStateFlow()

  private val _smartRepliesLoading = MutableStateFlow(false)
  val smartRepliesLoading: StateFlow<Boolean> = _smartRepliesLoading.asStateFlow()

  private val _aiFeedbackError = MutableStateFlow<String?>(null)
  val aiFeedbackError: StateFlow<String?> = _aiFeedbackError.asStateFlow()

  private val _languageCloneState =
    MutableStateFlow<AiTaskState<LanguageCloneResult>>(AiTaskState.Idle)
  val languageCloneState: StateFlow<AiTaskState<LanguageCloneResult>> =
    _languageCloneState.asStateFlow()

  private val _callSummaryState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
  val callSummaryState: StateFlow<AiTaskState<String>> = _callSummaryState.asStateFlow()

  private val _photoStoryState =
    MutableStateFlow<AiTaskState<AiMotionStoryBundle>>(AiTaskState.Idle)
  val photoStoryState: StateFlow<AiTaskState<AiMotionStoryBundle>> = _photoStoryState.asStateFlow()

  private val _translatingMessageId = MutableStateFlow<String?>(null)
  val translatingMessageId: StateFlow<String?> = _translatingMessageId.asStateFlow()

  private val _currentCoordinates = MutableStateFlow(24.8607 to 67.0011)
  val currentCoordinates: StateFlow<Pair<Double, Double>> = _currentCoordinates.asStateFlow()

  private val _isLiveLocationSharing = MutableStateFlow(false)
  val isLiveLocationSharing: StateFlow<Boolean> = _isLiveLocationSharing.asStateFlow()

  private val _actionStatusBanner = MutableStateFlow<String?>(null)
  val actionStatusBanner: StateFlow<String?> = _actionStatusBanner.asStateFlow()

  val privacyPrefs: StateFlow<PrivacyPreferences> =
    privacyStore.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
      initialValue = PrivacyPreferences(),
    )

  val profileState: StateFlow<HubStreamState<UserProfile?>> =
    wrapFirestoreStream(repository.observeProfile(currentUserId), "profile", null)

  val chatsState: StateFlow<HubStreamState<List<ChatThread>>> =
    wrapFirestoreStream(repository.observeChats(currentUserId), "chats", emptyList())

  @OptIn(ExperimentalCoroutinesApi::class)
  val activeMessagesState: StateFlow<HubStreamState<List<ChatMessage>>> =
    _activeChatId
      .flatMapLatest { chatId ->
        if (chatId == null) flowOf(HubStreamState.Success(emptyList()))
        else wrapStreamFlow(repository.observeMessages(currentUserId, chatId), "messages")
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = HubStreamState.Loading,
      )

  val kharchaState: StateFlow<HubStreamState<List<KharchaEntry>>> =
    wrapFirestoreStream(repository.observeKharcha(currentUserId), "kharcha", emptyList())

  val calendarState: StateFlow<HubStreamState<List<CalendarEvent>>> =
    wrapFirestoreStream(repository.observeCalendarEvents(currentUserId), "calendar", emptyList())

  val reelsState: StateFlow<HubStreamState<List<ReelItem>>> =
    wrapFirestoreStream(repository.observeReels(currentUserId), "reels", emptyList())

  @OptIn(ExperimentalCoroutinesApi::class)
  val reelCommentsState: StateFlow<HubStreamState<List<ReelComment>>> =
    _activeReelIdForComments
      .flatMapLatest { reelId ->
        if (reelId == null) flowOf(HubStreamState.Success(emptyList()))
        else wrapStreamFlow(repository.observeReelComments(currentUserId, reelId), "reelComments")
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = HubStreamState.Success(emptyList()),
      )

  val statusesState: StateFlow<HubStreamState<List<FamilyStatus>>> =
    wrapFirestoreStream(repository.observeStatuses(currentUserId), "statuses", emptyList())

  val sosAlertsState: StateFlow<HubStreamState<List<SosAlert>>> =
    wrapFirestoreStream(repository.observeSosAlerts(currentUserId), "sosAlerts", emptyList())

  init {
    viewModelScope.launch {
      repository.ensureInitialFamilyData(
        userId = currentUserId,
        phoneNumber = initialPhoneNumber,
        displayName = "Royal Member",
      )
    }
  }

  private fun <T> wrapStreamFlow(flow: Flow<T>, label: String): Flow<HubStreamState<T>> =
    flow
      .map<T, HubStreamState<T>> { HubStreamState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(HubStreamState.Error(rootError.message ?: "Failed to load $label"))
      }

  private fun <T> wrapFirestoreStream(
    flow: Flow<T>,
    label: String,
    @Suppress("UNUSED_PARAMETER") fallback: T,
  ): StateFlow<HubStreamState<T>> =
    wrapStreamFlow(flow, label)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = HubStreamState.Loading,
      )

  fun selectTab(tab: HubTab) {
    _selectedTab.value = tab
    _showPrivacyScreen.value = false
  }

  fun openChat(chatId: String) {
    _activeChatId.value = chatId
    _smartReplies.value = emptyList()
    _aiFeedbackError.value = null
    viewModelScope.launch { repository.clearUnread(currentUserId, chatId) }
  }

  fun closeChat() {
    _activeChatId.value = null
    _smartReplies.value = emptyList()
  }

  fun setShowHiddenChats(show: Boolean) {
    _showHiddenChats.value = show
  }

  fun openPrivacyScreen(open: Boolean) {
    _showPrivacyScreen.value = open
  }

  fun setReelCommentsTarget(reelId: String?) {
    _activeReelIdForComments.value = reelId
  }

  fun clearBanner() {
    _actionStatusBanner.value = null
  }

  fun clearAiError() {
    _aiFeedbackError.value = null
  }

  private fun nowLabel(): String = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

  fun sendChatMessage(
    chatId: String,
    text: String,
    messageType: String = "TEXT",
    voiceProfile: String? = null,
    mediaCaption: String? = null,
    destructSeconds: Int? = null,
  ) {
    if (text.isBlank() && messageType == "TEXT") return
    viewModelScope.launch {
      val result =
        repository.sendMessage(
          userId = currentUserId,
          chatId = chatId,
          senderName = "Me",
          fromMe = true,
          text = text.trim(),
          messageType = messageType,
          timeLabel = nowLabel(),
          voiceProfile = voiceProfile,
          mediaCaption = mediaCaption,
          destructSeconds = destructSeconds,
        )
      result.onFailure { _actionStatusBanner.value = it.localizedMessage ?: "Failed to send message" }
    }
  }

  fun toggleSecretMode(chat: ChatThread) {
    viewModelScope.launch {
      repository.updateChatFlags(
        userId = currentUserId,
        chatId = chat.id,
        secretMode = !chat.secretMode,
      )
    }
  }

  fun toggleHiddenChat(chat: ChatThread) {
    viewModelScope.launch {
      val nextHidden = !chat.hiddenChat
      repository.updateChatFlags(
        userId = currentUserId,
        chatId = chat.id,
        hiddenChat = nextHidden,
      )
      _actionStatusBanner.value =
        if (nextHidden) "${chat.contactName} moved to Hidden Chats vault"
        else "${chat.contactName} restored to Chats"
    }
  }

  fun updateChatTheme(chatId: String?, themeId: String) {
    viewModelScope.launch {
      privacyStore.updateChatTheme(themeId)
      repository.updateProfilePreferences(currentUserId, chatTheme = themeId)
      if (chatId != null) {
        repository.updateChatFlags(currentUserId, chatId, themeId = themeId)
      }
      _actionStatusBanner.value = "Chat theme updated"
    }
  }

  fun markSelfDestructPhotoDestroyed(chatId: String, messageId: String) {
    viewModelScope.launch { repository.markPhotoDestroyed(currentUserId, chatId, messageId) }
  }

  fun createFamilyGroupChat(groupName: String) {
    if (groupName.isBlank()) return
    viewModelScope.launch {
      val res =
        repository.createGroupOrContactChat(
          userId = currentUserId,
          name = groupName.trim(),
          role = "Family Circle",
          isGroup = true,
        )
      res.onSuccess { newId -> openChat(newId) }
      res.onFailure { _actionStatusBanner.value = it.localizedMessage ?: "Failed to create group" }
    }
  }

  fun connectQrContact(scannedPayload: String) {
    val cleanName =
      scannedPayload
        .removePrefix("PRIMEFAMILY://")
        .substringBefore("|")
        .trim()
        .ifBlank { "Family Member" }
        .take(40)
    viewModelScope.launch {
      val res =
        repository.createGroupOrContactChat(
          userId = currentUserId,
          name = cleanName,
          role = "QR Verified Member",
          isGroup = false,
        )
      res.onSuccess {
        _actionStatusBanner.value = "Connected with $cleanName via Golden QR"
        _selectedTab.value = HubTab.CHATS
      }
    }
  }

  fun fetchSmartReplies(contactName: String, messages: List<ChatMessage>) {
    viewModelScope.launch {
      _smartRepliesLoading.value = true
      _aiFeedbackError.value = null
      try {
        val recent =
          messages.takeLast(6).map { "${if (it.fromMe) "Me" else it.senderName}: ${it.text}" }
        val replies =
          aiService.generateSmartReplies(
            contactName = contactName,
            recentMessages = recent.ifEmpty { listOf("$contactName: Assalam o Alaikum!") },
          )
        _smartReplies.value = replies
      } catch (e: TimeoutCancellationException) {
        _aiFeedbackError.value = "AI Smart Reply timed out. Please try again."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Smart reply failed", e)
        _aiFeedbackError.value = e.localizedMessage ?: "Failed to generate smart replies."
      } finally {
        _smartRepliesLoading.value = false
      }
    }
  }

  fun translateMessage(chatId: String, message: ChatMessage, targetLanguage: String) {
    viewModelScope.launch {
      _translatingMessageId.value = message.id
      _aiFeedbackError.value = null
      try {
        val translated = aiService.translateMessage(message.text, targetLanguage)
        repository.saveMessageTranslation(currentUserId, chatId, message.id, "[$targetLanguage] $translated")
      } catch (e: TimeoutCancellationException) {
        _aiFeedbackError.value = "Translation timed out. Please try again."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Translate failed", e)
        _aiFeedbackError.value = e.localizedMessage ?: "Translation failed."
      } finally {
        _translatingMessageId.value = null
      }
    }
  }

  fun runLanguageClone(urduText: String) {
    if (urduText.isBlank()) return
    viewModelScope.launch {
      _languageCloneState.value = AiTaskState.Loading
      try {
        val result = aiService.languageCloneTranslate(urduText.trim())
        _languageCloneState.value = AiTaskState.Success(result)
      } catch (e: TimeoutCancellationException) {
        _languageCloneState.value = AiTaskState.Error("Language Clone timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Language clone failed", e)
        _languageCloneState.value =
          AiTaskState.Error(e.localizedMessage ?: "Language Clone failed.")
      }
    }
  }

  fun resetLanguageClone() {
    _languageCloneState.value = AiTaskState.Idle
  }

  fun summarizeCallRecording(chatId: String, transcript: String) {
    if (transcript.isBlank()) return
    viewModelScope.launch {
      _callSummaryState.value = AiTaskState.Loading
      try {
        val summary = aiService.summarizeCallRecording(transcript.trim())
        _callSummaryState.value = AiTaskState.Success(summary)
        repository.sendMessage(
          userId = currentUserId,
          chatId = chatId,
          senderName = "AI Concierge",
          fromMe = true,
          text = summary,
          messageType = "CALL_SUMMARY",
          timeLabel = nowLabel(),
        )
      } catch (e: TimeoutCancellationException) {
        _callSummaryState.value = AiTaskState.Error("Call summary timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Call summary failed", e)
        _callSummaryState.value =
          AiTaskState.Error(e.localizedMessage ?: "Call summary failed.")
      }
    }
  }

  fun resetCallSummary() {
    _callSummaryState.value = AiTaskState.Idle
  }

  fun generatePhotoToVideo(chatId: String, bitmap: Bitmap, captionHint: String) {
    viewModelScope.launch {
      _photoStoryState.value = AiTaskState.Loading
      try {
        val storyboard = aiService.analyzePhotoToStoryScript(bitmap, captionHint)
        _photoStoryState.value = AiTaskState.Success(AiMotionStoryBundle(bitmap, storyboard))
        repository.sendMessage(
          userId = currentUserId,
          chatId = chatId,
          senderName = "Me",
          fromMe = true,
          text = storyboard.sceneCaptions.joinToString(" • "),
          messageType = "AI_VIDEO",
          timeLabel = nowLabel(),
          mediaCaption = storyboard.title,
        )
      } catch (e: TimeoutCancellationException) {
        _photoStoryState.value = AiTaskState.Error("Photo to Video timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Photo to video failed", e)
        _photoStoryState.value =
          AiTaskState.Error(e.localizedMessage ?: "Photo to Video failed.")
      }
    }
  }

  fun resetPhotoStory() {
    _photoStoryState.value = AiTaskState.Idle
  }

  fun addKharcha(title: String, amountText: String, category: String, paidBy: String) {
    val amount = amountText.toDoubleOrNull() ?: 0.0
    if (title.isBlank() || amount <= 0.0) {
      _actionStatusBanner.value = "Enter a valid expense title and amount"
      return
    }
    viewModelScope.launch {
      val dateLabel = SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date())
      repository.addKharcha(currentUserId, title, amount, category, paidBy, dateLabel)
        .onFailure { _actionStatusBanner.value = it.localizedMessage ?: "Failed to add Kharcha" }
    }
  }

  fun deleteKharcha(entryId: String) {
    viewModelScope.launch { repository.deleteKharcha(currentUserId, entryId) }
  }

  fun addCalendarEvent(title: String, dateLabel: String, category: String, notes: String) {
    if (title.isBlank() || dateLabel.isBlank()) return
    viewModelScope.launch {
      repository.addCalendarEvent(currentUserId, title, dateLabel, category, notes)
        .onFailure { _actionStatusBanner.value = it.localizedMessage ?: "Failed to add event" }
    }
  }

  fun deleteCalendarEvent(eventId: String) {
    viewModelScope.launch { repository.deleteCalendarEvent(currentUserId, eventId) }
  }

  fun toggleReelLike(reel: ReelItem) {
    viewModelScope.launch { repository.toggleReelLike(currentUserId, reel) }
  }

  fun addReelComment(reelId: String, text: String) {
    if (text.isBlank()) return
    val author =
      (profileState.value as? HubStreamState.Success)?.data?.displayName ?: "Royal Member"
    viewModelScope.launch { repository.addReelComment(currentUserId, reelId, author, text) }
  }

  fun addStatusWithMusic(caption: String, musicTrack: String) {
    if (caption.isBlank()) return
    val author =
      (profileState.value as? HubStreamState.Success)?.data?.displayName ?: "Me"
    viewModelScope.launch {
      repository.addStatus(currentUserId, author, caption, musicTrack)
        .onSuccess { _actionStatusBanner.value = "Status with music published" }
    }
  }

  fun updateLiveLocation(lat: Double, lon: Double, sharing: Boolean) {
    _currentCoordinates.value = lat to lon
    _isLiveLocationSharing.value = sharing
  }

  fun triggerSosEmergency() {
    val (lat, lon) = _currentCoordinates.value
    viewModelScope.launch {
      repository.triggerSosAlert(currentUserId, lat, lon)
        .onSuccess {
          _actionStatusBanner.value =
            "SOS Emergency Alert dispatched with coordinates (${"%.4f".format(lat)}, ${"%.4f".format(lon)})"
        }
    }
  }

  fun updateAutoReply(enabled: Boolean, message: String) {
    viewModelScope.launch {
      repository.updateProfilePreferences(
        userId = currentUserId,
        autoReplyEnabled = enabled,
        autoReplyText = message,
      )
    }
  }

  fun triggerCloudBackup(onJsonReady: (String) -> Unit = {}) {
    viewModelScope.launch {
      val stamp = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date())
      repository.updateProfilePreferences(
        userId = currentUserId,
        lastBackupLabel = "Backed up $stamp",
      )
      repository.exportChatsBackupJson(currentUserId).onSuccess { json ->
        _actionStatusBanner.value = "Chats backed up ($stamp)"
        onJsonReady(json)
      }
    }
  }

  // Privacy Preferences toggles
  fun setFaceLock(enabled: Boolean) = viewModelScope.launch { privacyStore.updateFaceLock(enabled) }
  fun setFingerprintLock(enabled: Boolean) =
    viewModelScope.launch { privacyStore.updateFingerprintLock(enabled) }
  fun setHideChatsVault(enabled: Boolean) =
    viewModelScope.launch { privacyStore.updateHideChatsVault(enabled) }
  fun setSelfDestructTimer(enabled: Boolean) =
    viewModelScope.launch { privacyStore.updateSelfDestructTimer(enabled) }
  fun setGhostMode(enabled: Boolean) =
    viewModelScope.launch { privacyStore.updateGhostMode(enabled) }
  fun setScreenshotBlock(enabled: Boolean) =
    viewModelScope.launch { privacyStore.updateScreenshotBlock(enabled) }
  fun setAppLock(enabled: Boolean) = viewModelScope.launch { privacyStore.updateAppLock(enabled) }
  fun setPrayerAlerts(enabled: Boolean) =
    viewModelScope.launch { privacyStore.updatePrayerAlerts(enabled) }

  companion object {
    fun provideFactory(
      repository: PrimeFamilyRepository,
      aiService: GeminiAiService,
      privacyStore: PrivacyPreferencesStore,
      currentUserId: String,
      initialPhoneNumber: String,
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        PrimeHubViewModel(
          repository = repository,
          aiService = aiService,
          privacyStore = privacyStore,
          currentUserId = currentUserId,
          initialPhoneNumber = initialPhoneNumber,
        )
      }
    }
  }
}
