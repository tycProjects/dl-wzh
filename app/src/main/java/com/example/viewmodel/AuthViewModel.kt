package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.media.MediaProcessor
import com.example.data.model.AudienceType
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.AuthRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepo: AuthRepository,
    private val currentUserId: String
) : ViewModel() {

    val accountState: StateFlow<UiState<UserAccount?>> = authRepo.observeUserAccount(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w("AuthVM", "Error observing user account", root)
            emit(UiState.Error(root.message ?: "Failed to load account"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    fun clearError() {
        _actionError.value = null
    }

    fun claimProfile(
        username: String,
        displayName: String,
        bio: String,
        onInvalidUsername: String,
        onUsernameTaken: String,
        onInvalidDisplayName: String
    ) {
        val cleanHandle = username.trim().lowercase()
        val handleRegex = Regex("^[a-z0-9_.]{3,24}\$")
        if (!handleRegex.matches(cleanHandle)) {
            _actionError.value = onInvalidUsername
            return
        }
        if (displayName.trim().isEmpty()) {
            _actionError.value = onInvalidDisplayName
            return
        }

        viewModelScope.launch {
            _busy.value = true
            _actionError.value = null
            val availRes = authRepo.isUsernameAvailable(cleanHandle)
            if (availRes.isFailure) {
                _busy.value = false
                _actionError.value = availRes.exceptionOrNull()?.localizedMessage ?: "Error checking username"
                return@launch
            }
            if (availRes.getOrNull() != true) {
                _busy.value = false
                _actionError.value = onUsernameTaken
                return@launch
            }
            val claimRes = authRepo.claimProfileAndUsername(cleanHandle, displayName, bio)
            _busy.value = false
            if (claimRes.isFailure) {
                val msg = claimRes.exceptionOrNull()?.message
                _actionError.value = if (msg == "USERNAME_TAKEN") onUsernameTaken
                else claimRes.exceptionOrNull()?.localizedMessage ?: "Setup failed"
            }
        }
    }

    fun updateProfile(
        context: Context,
        displayName: String,
        bio: String,
        newAvatarUri: Uri?,
        newCoverUri: Uri?,
        onDone: () -> Unit
    ) {
        if (displayName.trim().isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            _actionError.value = null
            val avatarData = newAvatarUri?.let {
                MediaProcessor.processImageToBase64(context, it, maxDimension = 360, maxBytes = 80_000)
            }
            val coverData = newCoverUri?.let {
                MediaProcessor.processImageToBase64(context, it, maxDimension = 720, maxBytes = 120_000)
            }
            val res = authRepo.updateProfile(displayName, bio, avatarData, coverData)
            _busy.value = false
            if (res.isSuccess) {
                onDone()
            } else {
                _actionError.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun updateSettings(
        defaultAudience: AudienceType? = null,
        discoverable: Boolean? = null,
        notifyLikes: Boolean? = null,
        notifyComments: Boolean? = null,
        notifyFriends: Boolean? = null,
        notifyMessages: Boolean? = null
    ) {
        viewModelScope.launch {
            val res = authRepo.updateSettings(
                defaultAudience = defaultAudience,
                discoverable = discoverable,
                notifyLikes = notifyLikes,
                notifyComments = notifyComments,
                notifyFriends = notifyFriends,
                notifyMessages = notifyMessages
            )
            if (res.isFailure) {
                _actionError.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun signOut(credentialManager: CredentialManager) {
        authRepo.signOut(credentialManager, viewModelScope)
    }

    fun deleteAccount(username: String, credentialManager: CredentialManager) {
        viewModelScope.launch {
            _busy.value = true
            val res = authRepo.deleteAccountData(username, credentialManager)
            _busy.value = false
            if (res.isFailure) {
                _actionError.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }
}
