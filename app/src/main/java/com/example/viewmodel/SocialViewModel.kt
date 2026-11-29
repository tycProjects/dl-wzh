package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.media.MediaProcessor
import com.example.data.model.AlbumInvite
import com.example.data.model.AlbumItem
import com.example.data.model.AudienceType
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.Friendship
import com.example.data.model.MediaKind
import com.example.data.model.NotificationItem
import com.example.data.model.PublicProfile
import com.example.data.model.SharedAlbum
import com.example.data.model.SharedInboxItem
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.AlbumInviteError
import com.example.data.repository.AlbumInviteException
import com.example.data.repository.SocialRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeoutException

class SocialViewModel(
    private val socialRepo: SocialRepository,
    private val currentUserId: String
) : ViewModel() {

    val publicProfiles: StateFlow<List<PublicProfile>> = socialRepo.observeDiscoverableProfiles(currentUserId)
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            Log.w("SocialVM", "Profiles error", fs ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val friendshipsState: StateFlow<UiState<List<Friendship>>> = socialRepo.observeFriendships(currentUserId)
        .map<List<Friendship>, UiState<List<Friendship>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load friends"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val sharedInboxState: StateFlow<UiState<List<SharedInboxItem>>> = socialRepo.observeSharedInbox(currentUserId)
        .map<List<SharedInboxItem>, UiState<List<SharedInboxItem>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load shared items"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val albumsState: StateFlow<UiState<List<SharedAlbum>>> = socialRepo.observeSharedAlbums(currentUserId)
        .map<List<SharedAlbum>, UiState<List<SharedAlbum>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load albums"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> = socialRepo.observeNotifications(currentUserId)
        .map<List<NotificationItem>, UiState<List<NotificationItem>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load notifications"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = socialRepo.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load conversations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _selectedAlbum = MutableStateFlow<SharedAlbum?>(null)
    val selectedAlbum: StateFlow<SharedAlbum?> = _selectedAlbum.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedAlbumItems: StateFlow<UiState<List<AlbumItem>>> = _selectedAlbum
        .flatMapLatest { album ->
            if (album == null) flowOf(UiState.Success(emptyList()))
            else socialRepo.observeAlbumItems(album.id, currentUserId)
                .map<List<AlbumItem>, UiState<List<AlbumItem>>> { UiState.Success(it) }
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                    emit(UiState.Error((fs ?: error).message ?: "Failed to load album items"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<UiState<List<ChatMessage>>> = _activeThreadId
        .flatMapLatest { tid ->
            if (tid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else socialRepo.observeMessages(tid, currentUserId)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && error is CancellationException) throw error
                    emit(UiState.Error((fs ?: error).message ?: "Failed to load messages"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isAddingAlbumMedia = MutableStateFlow(false)
    val isAddingAlbumMedia: StateFlow<Boolean> = _isAddingAlbumMedia.asStateFlow()

    private val _albumUploadError = MutableStateFlow<String?>(null)
    val albumUploadError: StateFlow<String?> = _albumUploadError.asStateFlow()

    private val _inviteBusy = MutableStateFlow(false)
    val inviteBusy: StateFlow<Boolean> = _inviteBusy.asStateFlow()

    private val _inviteError = MutableStateFlow<String?>(null)
    val inviteError: StateFlow<String?> = _inviteError.asStateFlow()

    private val _lookupInvite = MutableStateFlow<AlbumInvite?>(null)
    val lookupInvite: StateFlow<AlbumInvite?> = _lookupInvite.asStateFlow()

    private val _joinBusy = MutableStateFlow(false)
    val joinBusy: StateFlow<Boolean> = _joinBusy.asStateFlow()

    private val _joinErrorCode = MutableStateFlow<AlbumInviteError?>(null)
    val joinErrorCode: StateFlow<AlbumInviteError?> = _joinErrorCode.asStateFlow()

    private val _joinErrorText = MutableStateFlow<String?>(null)
    val joinErrorText: StateFlow<String?> = _joinErrorText.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearAlbumUploadError() {
        _albumUploadError.value = null
    }

    fun clearInviteError() {
        _inviteError.value = null
    }

    fun clearJoinState() {
        _lookupInvite.value = null
        _joinErrorCode.value = null
        _joinErrorText.value = null
        _joinBusy.value = false
    }

    fun selectAlbum(album: SharedAlbum?) {
        _selectedAlbum.value = album
        _albumUploadError.value = null
        _inviteError.value = null
    }

    fun extractInviteCode(rawInput: String): String = socialRepo.extractInviteCode(rawInput)
    fun buildInviteLink(code: String): String = socialRepo.buildInviteLink(code)

    fun openConversationWith(otherUid: String) {
        val sorted = listOf(currentUserId, otherUid).sorted()
        _activeThreadId.value = "${sorted[0]}_${sorted[1]}"
    }

    fun openConversationById(threadId: String?) {
        _activeThreadId.value = threadId
    }

    fun sendFriendRequest(targetUid: String, sender: UserAccount) {
        viewModelScope.launch {
            val res = socialRepo.sendFriendRequest(targetUid, sender)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun acceptFriendRequest(friendship: Friendship, acceptor: UserAccount) {
        viewModelScope.launch {
            val res = socialRepo.acceptFriendRequest(friendship, acceptor)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun removeFriendship(friendshipId: String) {
        viewModelScope.launch {
            val res = socialRepo.removeFriendship(friendshipId)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun blockUser(targetUid: String) {
        viewModelScope.launch {
            val res = socialRepo.blockUser(targetUid)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            val res = socialRepo.unblockUser(targetUid)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun reportUser(targetUid: String, reason: String, confirmationMsg: String) {
        viewModelScope.launch {
            val res = socialRepo.reportUser(targetUid, reason)
            _feedback.value = if (res.isSuccess) confirmationMsg else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun createAlbum(
        title: String,
        description: String,
        invitedUids: List<String>,
        onCreated: (String) -> Unit
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val res = socialRepo.createSharedAlbum(title, description, invitedUids)
            if (res.isSuccess) {
                onCreated(res.getOrNull().orEmpty())
            } else {
                _feedback.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun addMediaToAlbum(
        context: Context,
        album: SharedAlbum,
        uploader: UserAccount,
        uri: Uri,
        caption: String,
        timeoutMsg: String = "Upload timed out. Please check your connection and retry.",
        readErrorMsg: String = "Unable to process selected media"
    ) {
        if (_isAddingAlbumMedia.value) return
        viewModelScope.launch {
            _isAddingAlbumMedia.value = true
            _albumUploadError.value = null
            var uploadedOrigId: String? = null
            try {
                val mime = context.contentResolver.getType(uri) ?: ""
                val isVideo = mime.startsWith("video/")
                val data = if (isVideo) {
                    MediaProcessor.extractVideoThumbnailBase64(context, uri, maxBytes = 150_000)
                } else {
                    MediaProcessor.processImageToBase64(context, uri, maxDimension = 720, maxBytes = 160_000)
                }
                if (data == null) {
                    _albumUploadError.value = readErrorMsg
                    return@launch
                }

                if (!isVideo) {
                    val origPayload = MediaProcessor.prepareOriginalPhotoPayload(context, uri)
                    if (origPayload != null) {
                        val origRes = socialRepo.uploadOriginalMediaAsset(
                            payload = origPayload,
                            audience = AudienceType.SPECIFIC,
                            allowedUids = album.memberUids,
                            albumId = album.id
                        )
                        if (origRes.isFailure) {
                            throw origRes.exceptionOrNull() ?: IllegalStateException(readErrorMsg)
                        }
                        uploadedOrigId = origRes.getOrNull()
                    }
                }

                val res = socialRepo.addAlbumItem(
                    album = album,
                    uploader = uploader,
                    mediaKind = if (isVideo) MediaKind.VIDEO else MediaKind.PHOTO,
                    mediaData = data,
                    mediaLocalUri = if (isVideo) uri.toString() else null,
                    originalMediaId = uploadedOrigId,
                    caption = caption
                )
                if (res.isFailure) {
                    uploadedOrigId?.let { id ->
                        withContext(NonCancellable) { socialRepo.deleteOriginalMediaAsset(id) }
                    }
                    val err = res.exceptionOrNull()
                    val msg = if (err is TimeoutException) timeoutMsg else (err?.localizedMessage ?: readErrorMsg)
                    _albumUploadError.value = msg
                    _feedback.value = msg
                }
            } catch (e: TimeoutCancellationException) {
                uploadedOrigId?.let { id ->
                    withContext(NonCancellable) { socialRepo.deleteOriginalMediaAsset(id) }
                }
                _albumUploadError.value = timeoutMsg
                _feedback.value = timeoutMsg
            } catch (e: CancellationException) {
                uploadedOrigId?.let { id ->
                    withContext(NonCancellable) { socialRepo.deleteOriginalMediaAsset(id) }
                }
                throw e
            } catch (t: Throwable) {
                uploadedOrigId?.let { id ->
                    withContext(NonCancellable) { socialRepo.deleteOriginalMediaAsset(id) }
                }
                val msg = if (t is TimeoutException) timeoutMsg else (t.localizedMessage ?: readErrorMsg)
                _albumUploadError.value = msg
                _feedback.value = msg
            } finally {
                _isAddingAlbumMedia.value = false
            }
        }
    }

    fun ensureAlbumInvite(album: SharedAlbum, timeoutMsg: String = "Request timed out.") {
        if (album.ownerId != currentUserId || _inviteBusy.value) return
        viewModelScope.launch {
            _inviteBusy.value = true
            _inviteError.value = null
            try {
                val res = socialRepo.ensureAlbumInvite(album)
                if (res.isFailure) {
                    val err = res.exceptionOrNull()
                    _inviteError.value = if (err is AlbumInviteException && err.error == AlbumInviteError.TIMEOUT) {
                        timeoutMsg
                    } else {
                        err?.localizedMessage ?: timeoutMsg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _inviteError.value = t.localizedMessage ?: timeoutMsg
            } finally {
                _inviteBusy.value = false
            }
        }
    }

    fun updateAlbumInviteSettings(
        album: SharedAlbum,
        inviteEnabled: Boolean,
        newPassword: String?,
        clearPassword: Boolean,
        regenerateCode: Boolean,
        savedMsg: String,
        timeoutMsg: String = "Request timed out.",
        onUpdated: () -> Unit = {}
    ) {
        if (_inviteBusy.value) return
        viewModelScope.launch {
            _inviteBusy.value = true
            _inviteError.value = null
            try {
                val res = socialRepo.updateAlbumInviteSettings(
                    album = album,
                    inviteEnabled = inviteEnabled,
                    newPassword = newPassword,
                    clearPassword = clearPassword,
                    regenerateCode = regenerateCode
                )
                if (res.isSuccess) {
                    _feedback.value = savedMsg
                    onUpdated()
                } else {
                    val err = res.exceptionOrNull()
                    _inviteError.value = if (err is AlbumInviteException && err.error == AlbumInviteError.TIMEOUT) {
                        timeoutMsg
                    } else {
                        err?.localizedMessage ?: timeoutMsg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _inviteError.value = t.localizedMessage ?: timeoutMsg
            } finally {
                _inviteBusy.value = false
            }
        }
    }

    fun lookupAlbumInvite(rawInput: String) {
        if (_joinBusy.value) return
        viewModelScope.launch {
            _joinBusy.value = true
            _joinErrorCode.value = null
            _joinErrorText.value = null
            try {
                val res = socialRepo.lookupAlbumInvite(rawInput)
                if (res.isSuccess) {
                    _lookupInvite.value = res.getOrNull()
                } else {
                    _lookupInvite.value = null
                    val err = res.exceptionOrNull()
                    if (err is AlbumInviteException) {
                        _joinErrorCode.value = err.error
                    } else {
                        _joinErrorText.value = err?.localizedMessage ?: "Unable to find album"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _lookupInvite.value = null
                _joinErrorText.value = t.localizedMessage
            } finally {
                _joinBusy.value = false
            }
        }
    }

    fun joinAlbumByInvite(
        rawInput: String,
        password: String,
        joinedMsg: String,
        onJoined: (albumId: String) -> Unit
    ) {
        if (_joinBusy.value) return
        viewModelScope.launch {
            _joinBusy.value = true
            _joinErrorCode.value = null
            _joinErrorText.value = null
            try {
                val res = socialRepo.joinAlbumWithInvite(rawInput, password)
                if (res.isSuccess) {
                    val albumId = res.getOrNull().orEmpty()
                    _lookupInvite.value = null
                    _feedback.value = joinedMsg
                    onJoined(albumId)
                } else {
                    val err = res.exceptionOrNull()
                    if (err is AlbumInviteException) {
                        _joinErrorCode.value = err.error
                        if (err.error == AlbumInviteError.NOT_FOUND || err.error == AlbumInviteError.INACTIVE) {
                            _lookupInvite.value = null
                        }
                    } else {
                        _joinErrorText.value = err?.localizedMessage ?: "Unable to join album"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _joinErrorText.value = t.localizedMessage
            } finally {
                _joinBusy.value = false
            }
        }
    }

    fun deleteAlbumItem(album: SharedAlbum, item: AlbumItem, deletedMsg: String) {
        viewModelScope.launch {
            val res = socialRepo.deleteAlbumItem(album, item)
            if (res.isSuccess) {
                _feedback.value = deletedMsg
            } else {
                _feedback.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun markAllNotificationsRead(items: List<NotificationItem>) {
        viewModelScope.launch {
            socialRepo.markAllNotificationsRead(items)
        }
    }

    fun sendMessage(recipient: PublicProfile, sender: UserAccount, text: String, onSent: () -> Unit) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val res = socialRepo.sendDirectMessage(recipient, sender, text)
            if (res.isSuccess) {
                _activeThreadId.value = res.getOrNull()
                onSent()
            } else {
                _feedback.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }
}
