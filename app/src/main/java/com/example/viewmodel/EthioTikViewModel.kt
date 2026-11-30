package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.VideoDraftEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.FollowRelation
import com.example.data.model.LiveSession
import com.example.data.model.ModerationReport
import com.example.data.model.SoundTrack
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.data.model.UserPrivateSettings
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoPost
import com.example.data.model.WalletTransaction
import com.example.data.remote.EthioTikRepository
import com.example.domain.RecommendationContext
import com.example.domain.RecommendationScorer
import com.example.domain.RuleBasedRecommendationEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FeedTab(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following"),
    FRIENDS("Friends"),
}

data class UploadProgressState(
    val active: Boolean = false,
    val progress: Float = 0f,
    val statusLabel: String = "",
)

class EthioTikViewModel(
    private val repository: EthioTikRepository,
    val currentUserId: String,
    val currentUserEmail: String?,
    val isEmailVerified: Boolean,
    private val recommendationEngine: RecommendationScorer = RuleBasedRecommendationEngine(),
) : ViewModel() {

    val isAdminUser: Boolean = currentUserEmail.equals("ahma49089@gmail.com", ignoreCase = true) && isEmailVerified

    private val _selectedFeedTab = MutableStateFlow(FeedTab.FOR_YOU)
    val selectedFeedTab: StateFlow<FeedTab> = _selectedFeedTab.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _uploadState = MutableStateFlow(UploadProgressState())
    val uploadState: StateFlow<UploadProgressState> = _uploadState.asStateFlow()
    private var activeUploadJob: Job? = null

    private val _activeCommentVideoId = MutableStateFlow<String?>(null)
    val activeCommentVideoId: StateFlow<String?> = _activeCommentVideoId.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _viewingCreatorId = MutableStateFlow<String?>(null)
    val viewingCreatorId: StateFlow<String?> = _viewingCreatorId.asStateFlow()

    private val _activeDraftForEditor = MutableStateFlow<VideoDraftEntity?>(null)
    val activeDraftForEditor: StateFlow<VideoDraftEntity?> = _activeDraftForEditor.asStateFlow()

    private val _selectedSoundForCreate = MutableStateFlow<SoundTrack?>(null)
    val selectedSoundForCreate: StateFlow<SoundTrack?> = _selectedSoundForCreate.asStateFlow()

    private fun <T> Flow<T>.toSafeUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error [$tag]", rootError)
                emit(UiState.Error(rootError.message ?: "Unable to sync $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    private fun <T> Flow<T>.toSafeState(initial: T, tag: String): StateFlow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream fallback [$tag]", firestoreError ?: error)
            emit(initial)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = initial,
        )

    val myProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .toSafeState(null, "myProfile")

    val privateSettings: StateFlow<UserPrivateSettings?> = repository.observePrivateSettings(currentUserId)
        .toSafeState(null, "privateSettings")

    val publicVideosState: StateFlow<UiState<List<VideoPost>>> = repository.observePublicVideos()
        .toSafeUiState("publicVideos")

    val myVideos: StateFlow<List<VideoPost>> = repository.observeUserVideos(currentUserId)
        .toSafeState(emptyList(), "myVideos")

    val publicCreators: StateFlow<List<UserProfile>> = repository.observePublicCreators()
        .toSafeState(emptyList(), "publicCreators")

    val likedVideoIds: StateFlow<Set<String>> = repository.observeLikedVideos(currentUserId)
        .toSafeState(emptySet(), "likedVideoIds")

    val favoriteVideoIds: StateFlow<Set<String>> = repository.observeFavoriteVideos(currentUserId)
        .toSafeState(emptySet(), "favoriteVideoIds")

    val followingList: StateFlow<List<FollowRelation>> = repository.observeFollowing(currentUserId)
        .toSafeState(emptyList(), "following")

    val notifications: StateFlow<List<UserNotification>> = repository.observeNotifications(currentUserId)
        .toSafeState(emptyList(), "notifications")

    val conversations: StateFlow<List<Conversation>> = repository.observeConversations(currentUserId)
        .toSafeState(emptyList(), "conversations")

    val sounds: StateFlow<List<SoundTrack>> = repository.observeSounds()
        .toSafeState(emptyList(), "sounds")

    val activeLiveSessions: StateFlow<List<LiveSession>> = repository.observeActiveLiveSessions()
        .toSafeState(emptyList(), "liveSessions")

    val walletTransactions: StateFlow<List<WalletTransaction>> = repository.observeWalletTransactions(currentUserId)
        .toSafeState(emptyList(), "walletTransactions")

    val reports: StateFlow<List<ModerationReport>> = repository.observeMyReports(currentUserId, isAdminUser)
        .toSafeState(emptyList(), "reports")

    // Local Room streams
    val drafts: StateFlow<List<VideoDraftEntity>> = repository.observeDrafts(currentUserId)
        .toSafeState(emptyList(), "drafts")

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = repository.observeWatchHistory(currentUserId)
        .toSafeState(emptyList(), "watchHistory")

    val recentSearches: StateFlow<List<SearchHistoryEntity>> = repository.observeRecentSearches(currentUserId)
        .toSafeState(emptyList(), "recentSearches")

    // Dynamic comments stream for the currently open comments sheet
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeComments: StateFlow<UiState<List<VideoComment>>> = _activeCommentVideoId
        .flatMapLatest { videoId ->
            if (videoId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeComments(videoId)
        }
        .toSafeUiState("comments")

    // Dynamic DM thread stream
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<UiState<List<DirectMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(convId)
        }
        .toSafeUiState("messages")

    // Ranked For You / Following / Friends feed
    val feedVideos: StateFlow<UiState<List<VideoPost>>> = combine(
        publicVideosState,
        selectedFeedTab,
        followingList,
        likedVideoIds,
        privateSettings,
        watchHistory,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val videosState = values[0] as UiState<List<VideoPost>>
        val tab = values[1] as FeedTab
        @Suppress("UNCHECKED_CAST")
        val following = values[2] as List<FollowRelation>
        @Suppress("UNCHECKED_CAST")
        val likedIds = values[3] as Set<String>
        val settings = values[4] as UserPrivateSettings?
        @Suppress("UNCHECKED_CAST")
        val history = values[5] as List<WatchHistoryEntity>

        when (videosState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> videosState
            is UiState.Success -> {
                val blocked = settings?.blockedUserIds?.toSet() ?: emptySet()
                val visibleVideos = videosState.data.filterNot { it.creatorId in blocked }
                val followedIds = following.map { it.targetUserId }.toSet()
                val filtered = when (tab) {
                    FeedTab.FOR_YOU -> {
                        val recContext = RecommendationContext(
                            userId = currentUserId,
                            preferredLanguage = settings?.preferredLanguage ?: "am",
                            preferredCategories = settings?.preferredCategories ?: emptyList(),
                            followedCreatorIds = followedIds,
                            likedVideoIds = likedIds,
                            watchHistory = history,
                        )
                        recommendationEngine.rankForYouFeed(visibleVideos, recContext)
                    }
                    FeedTab.FOLLOWING -> visibleVideos.filter { it.creatorId in followedIds }
                    FeedTab.FRIENDS -> visibleVideos.filter { it.creatorId in followedIds || it.creatorId == currentUserId }
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading,
    )

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized().onFailure { err ->
                emitMessage(err.localizedMessage ?: "Profile sync pending...")
            }
        }
    }

    fun selectFeedTab(tab: FeedTab) {
        _selectedFeedTab.value = tab
    }

    fun openComments(videoId: String?) {
        _activeCommentVideoId.value = videoId
    }

    fun openConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun setViewingCreator(creatorId: String?) {
        _viewingCreatorId.value = creatorId
    }

    fun setDraftForEditor(draft: VideoDraftEntity?) {
        _activeDraftForEditor.value = draft
    }

    fun selectSoundForCreate(sound: SoundTrack?) {
        _selectedSoundForCreate.value = sound
    }

    private fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun toggleLike(video: VideoPost) {
        val currentlyLiked = video.id in likedVideoIds.value
        val actorUsername = myProfile.value?.username ?: "creator"
        viewModelScope.launch {
            repository.toggleLike(video, currentlyLiked, actorUsername).onFailure {
                emitMessage(it.localizedMessage ?: "Unable to update like")
            }
        }
    }

    fun toggleFavorite(video: VideoPost) {
        val currentlySaved = video.id in favoriteVideoIds.value
        viewModelScope.launch {
            repository.toggleFavorite(video, currentlySaved)
                .onSuccess {
                    emitMessage(if (currentlySaved) "Removed from Saved" else "Saved to Favorites")
                }
                .onFailure {
                    emitMessage(it.localizedMessage ?: "Unable to save video")
                }
        }
    }

    fun toggleFollow(targetProfile: UserProfile) {
        val currentlyFollowing = followingList.value.any { it.targetUserId == targetProfile.userId }
        val actorUsername = myProfile.value?.username ?: "creator"
        viewModelScope.launch {
            repository.toggleFollow(
                targetUserId = targetProfile.userId,
                targetUsername = targetProfile.username,
                targetDisplayName = targetProfile.displayName,
                targetAvatarUrl = targetProfile.avatarUrl,
                currentlyFollowing = currentlyFollowing,
                actorUsername = actorUsername,
            ).onSuccess {
                emitMessage(if (currentlyFollowing) "Unfollowed @${targetProfile.username}" else "Following @${targetProfile.username}")
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Unable to update follow")
            }
        }
    }

    fun toggleFollowByVideo(video: VideoPost) {
        if (video.creatorId == currentUserId || video.creatorId.isBlank()) return
        val currentlyFollowing = followingList.value.any { it.targetUserId == video.creatorId }
        val actorUsername = myProfile.value?.username ?: "creator"
        viewModelScope.launch {
            repository.toggleFollow(
                targetUserId = video.creatorId,
                targetUsername = video.creatorUsername,
                targetDisplayName = video.creatorDisplayName,
                targetAvatarUrl = video.creatorAvatarUrl,
                currentlyFollowing = currentlyFollowing,
                actorUsername = actorUsername,
            ).onSuccess {
                emitMessage(if (currentlyFollowing) "Unfollowed @${video.creatorUsername}" else "Following @${video.creatorUsername}")
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Unable to update follow")
            }
        }
    }

    fun recordWatchTelemetry(video: VideoPost, watchDurationMs: Long, totalDurationMs: Long) {
        if (video.id.isBlank() || watchDurationMs < 1_000L) return
        viewModelScope.launch {
            repository.saveWatchHistory(
                WatchHistoryEntity(
                    videoId = video.id,
                    userId = currentUserId,
                    creatorId = video.creatorId,
                    category = video.category,
                    language = video.language,
                    hashtagsCsv = video.hashtags.joinToString(","),
                    watchDurationMs = watchDurationMs,
                    totalDurationMs = totalDurationMs.coerceAtLeast(1_000L),
                ),
            )
            repository.recordVideoView(video.id)
        }
    }

    fun recordShare(videoId: String) {
        viewModelScope.launch {
            repository.recordVideoShare(videoId)
        }
    }

    fun postComment(video: VideoPost, text: String, onDone: () -> Unit) {
        val profile = myProfile.value ?: return
        viewModelScope.launch {
            repository.addComment(video, profile, text)
                .onSuccess { onDone() }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to post comment") }
        }
    }

    fun likeComment(videoId: String, commentId: String) {
        viewModelScope.launch {
            repository.likeComment(videoId, commentId)
        }
    }

    fun publishVideoWithProgress(
        caption: String,
        videoUrl: String,
        hashtagsRaw: String,
        category: String,
        language: String,
        soundId: String,
        soundTitle: String,
        filterName: String,
        durationSec: Long,
        resolution: String,
        visibility: String,
        draftIdToDelete: Long? = null,
        onPublished: () -> Unit,
    ) {
        val profile = myProfile.value ?: run {
            emitMessage("Profile still loading, please wait a moment.")
            return
        }
        activeUploadJob?.cancel()
        activeUploadJob = viewModelScope.launch {
            try {
                _uploadState.value = UploadProgressState(true, 0.18f, "Extracting metadata & validating...")
                delay(240)
                _uploadState.value = UploadProgressState(true, 0.52f, "Preparing playback manifest...")
                delay(260)
                _uploadState.value = UploadProgressState(true, 0.84f, "Publishing to Ethio Tik cloud...")

                val tags = hashtagsRaw.split(Regex("[\\s,]+"))
                    .map { it.removePrefix("#").trim() }
                    .filter { it.isNotBlank() }

                val result = repository.publishVideo(
                    profile = profile,
                    caption = caption,
                    videoUrl = videoUrl,
                    thumbnailUrl = "",
                    soundId = soundId,
                    soundTitle = soundTitle,
                    hashtags = tags,
                    category = category,
                    language = language,
                    filterName = filterName,
                    durationSec = durationSec,
                    resolution = resolution,
                    visibility = visibility,
                )
                result.onSuccess {
                    if (draftIdToDelete != null && draftIdToDelete > 0L) {
                        repository.deleteDraft(draftIdToDelete, currentUserId)
                    }
                    _uploadState.value = UploadProgressState(false, 1f, "")
                    _activeDraftForEditor.value = null
                    emitMessage("Video published to Ethio Tik!")
                    onPublished()
                }.onFailure { err ->
                    _uploadState.value = UploadProgressState(false, 0f, "")
                    emitMessage(err.localizedMessage ?: "Upload failed")
                }
            } catch (e: CancellationException) {
                _uploadState.value = UploadProgressState(false, 0f, "")
                emitMessage("Upload cancelled")
                throw e
            }
        }
    }

    fun cancelUpload() {
        activeUploadJob?.cancel()
        activeUploadJob = null
        _uploadState.value = UploadProgressState(false, 0f, "")
    }

    fun saveDraft(
        draftId: Long = 0L,
        localVideoUri: String,
        caption: String,
        hashtagsRaw: String,
        category: String,
        language: String,
        soundId: String,
        soundTitle: String,
        filterName: String,
        trimStartMs: Long,
        trimEndMs: Long,
        durationSec: Long,
        resolution: String,
        visibility: String,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.saveDraft(
                VideoDraftEntity(
                    id = draftId,
                    userId = currentUserId,
                    localVideoUri = localVideoUri,
                    caption = caption,
                    hashtagsCsv = hashtagsRaw,
                    category = category,
                    language = language,
                    soundId = soundId,
                    soundTitle = soundTitle,
                    filterName = filterName,
                    trimStartMs = trimStartMs,
                    trimEndMs = trimEndMs,
                    durationSec = durationSec,
                    resolution = resolution,
                    visibility = visibility,
                ),
            )
            emitMessage("Saved to local Drafts")
            onSaved()
        }
    }

    fun deleteDraft(draftId: Long) {
        viewModelScope.launch {
            repository.deleteDraft(draftId, currentUserId)
            emitMessage("Draft deleted")
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            repository.deleteVideo(videoId)
                .onSuccess { emitMessage("Video removed") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to delete video") }
        }
    }

    fun saveSearchQuery(query: String) {
        viewModelScope.launch {
            repository.saveSearchQuery(query, currentUserId)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory(currentUserId)
            emitMessage("Search history cleared")
        }
    }

    fun clearLocalWatchCache() {
        viewModelScope.launch {
            repository.clearLocalWatchHistory(currentUserId)
            emitMessage("Local watch history & recommendation cache reset")
        }
    }

    fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        language: String,
        category: String,
        visibility: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            repository.updateProfile(username, displayName, bio, language, category, visibility)
                .onSuccess {
                    emitMessage("Profile updated")
                    onSuccess()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Profile update failed") }
        }
    }

    fun updatePrivacySettings(
        privateAccount: Boolean,
        allowComments: Boolean,
        allowDuet: Boolean,
        allowMessages: Boolean,
        preferredLanguage: String,
        preferredCategories: List<String>,
    ) {
        viewModelScope.launch {
            repository.updatePrivacySettings(
                privateAccount = privateAccount,
                allowComments = allowComments,
                allowDuet = allowDuet,
                allowMessages = allowMessages,
                preferredLanguage = preferredLanguage,
                preferredCategories = preferredCategories,
            ).onSuccess {
                emitMessage("Privacy & preferences saved")
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Failed to update settings")
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun startConversationWith(otherProfile: UserProfile, onOpened: (String) -> Unit) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            repository.startOrGetConversation(me, otherProfile)
                .onSuccess { convId ->
                    _activeConversationId.value = convId
                    onOpened(convId)
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Unable to start chat") }
        }
    }

    fun sendMessage(conversation: Conversation, text: String, onSent: () -> Unit) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            repository.sendDirectMessage(conversation, me, text)
                .onSuccess { onSent() }
                .onFailure { emitMessage(it.localizedMessage ?: "Message failed to send") }
        }
    }

    fun addSoundTrack(
        title: String,
        artist: String,
        category: String,
        durationSec: Long,
        bpm: Long,
        audioUrl: String,
        onAdded: () -> Unit,
    ) {
        viewModelScope.launch {
            repository.addSoundTrack(title, artist, category, durationSec, bpm, audioUrl)
                .onSuccess {
                    emitMessage("Sound added to Music Library")
                    onAdded()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Unable to add sound") }
        }
    }

    fun startLiveSession(title: String, category: String, onStarted: (String) -> Unit) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            repository.startLiveSession(me, title, category)
                .onSuccess { sessionId ->
                    emitMessage("You are now LIVE!")
                    onStarted(sessionId)
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not start LIVE") }
        }
    }

    fun endLiveSession(sessionId: String) {
        viewModelScope.launch {
            repository.endLiveSession(sessionId)
                .onSuccess { emitMessage("LIVE broadcast ended") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to end LIVE") }
        }
    }

    fun sendLiveHeart(sessionId: String) {
        viewModelScope.launch {
            repository.sendLiveHeart(sessionId)
        }
    }

    fun updateLiveViewerCount(sessionId: String, delta: Long) {
        viewModelScope.launch {
            repository.updateLiveViewerCount(sessionId, delta)
        }
    }

    fun topUpCoins(coins: Long, etbCost: Double, label: String) {
        viewModelScope.launch {
            repository.recordWalletTopUp(coins, etbCost, label)
                .onSuccess { emitMessage("+$coins Ethio Coins recorded in wallet ledger") }
                .onFailure { emitMessage(it.localizedMessage ?: "Transaction failed") }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String, onSubmitted: () -> Unit) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details)
                .onSuccess {
                    emitMessage("Report submitted for moderation review")
                    onSubmitted()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to submit report") }
        }
    }

    fun adminUpdateReportStatus(reportId: String, status: String) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status)
                .onSuccess { emitMessage("Report marked $status") }
                .onFailure { emitMessage(it.localizedMessage ?: "Moderation action failed") }
        }
    }

    fun adminModerateVideo(videoId: String, status: String) {
        viewModelScope.launch {
            repository.adminModerateVideo(videoId, status)
                .onSuccess { emitMessage("Video status updated to $status") }
                .onFailure { emitMessage(it.localizedMessage ?: "Moderation action failed") }
        }
    }

    fun adminToggleVerifyUser(targetUserId: String, verified: Boolean) {
        viewModelScope.launch {
            repository.adminToggleVerifyUser(targetUserId, verified)
                .onSuccess { emitMessage(if (verified) "Creator verified" else "Verification removed") }
                .onFailure { emitMessage(it.localizedMessage ?: "Admin action failed") }
        }
    }

    companion object {
        private const val TAG = "EthioTikVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
