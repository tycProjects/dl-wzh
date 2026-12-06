package com.example.ui

import androidx.compose.runtime.State
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SongEntity
import com.example.data.remote.AlunCloudRepository
import com.example.data.remote.CloudTrack
import com.example.data.remote.UserProfile
import com.example.ui.theme.AppearanceStyle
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

sealed interface CloudUiState<out T> {
  data object Loading : CloudUiState<Nothing>
  data class Success<T>(val data: T) : CloudUiState<T>
  data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudSyncViewModel(
  private val repository: AlunCloudRepository,
  private val currentUserId: String,
) : ViewModel() {

  val userProfile: StateFlow<CloudUiState<UserProfile?>> =
    repository
      .observeUserProfile(currentUserId)
      .map<UserProfile?, CloudUiState<UserProfile?>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Gagal memuat profil cloud"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudUiState.Loading,
      )

  val cloudTracks: StateFlow<CloudUiState<List<CloudTrack>>> =
    repository
      .observeCloudTracks(currentUserId)
      .map<List<CloudTrack>, CloudUiState<List<CloudTrack>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Gagal memuat lagu cloud"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CloudUiState.Loading,
      )

  private val _isSyncing = MutableStateFlow(false)
  val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

  fun ensureProfile(
    displayName: String,
    email: String?,
    photoUrl: String?,
    preferredStyle: AppearanceStyle,
  ) {
    viewModelScope.launch {
      repository.ensureUserProfile(
        userId = currentUserId,
        displayName = displayName,
        email = email,
        photoUrl = photoUrl,
        preferredStyle = preferredStyle,
      )
    }
  }

  fun updatePreferredStyle(style: AppearanceStyle) {
    viewModelScope.launch { repository.updatePreferredStyle(currentUserId, style) }
  }

  fun syncLibrary(songs: List<SongEntity>, onComplete: (String) -> Unit) {
    viewModelScope.launch {
      _isSyncing.value = true
      repository
        .syncSongsToCloud(currentUserId, songs)
        .onSuccess { count -> onComplete("$count lagu berhasil disinkronkan ke cloud") }
        .onFailure { err ->
          onComplete(err.localizedMessage ?: "Gagal menyinkronkan lagu ke cloud")
        }
      _isSyncing.value = false
    }
  }
}
