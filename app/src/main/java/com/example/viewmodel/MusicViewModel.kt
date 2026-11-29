package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.media.MediaProcessor
import com.example.data.media.MusicPlayerController
import com.example.data.media.MusicPlayerState
import com.example.data.model.MusicTrack
import com.example.data.model.UiState
import com.example.data.repository.MusicAndAdminRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeoutException

class MusicViewModel(
    context: Context,
    private val repo: MusicAndAdminRepository,
    private val currentUserId: String
) : ViewModel() {

    private val playerController = MusicPlayerController(context, repo)

    val playerState: StateFlow<MusicPlayerState> = playerController.state

    val tracksState: StateFlow<UiState<List<MusicTrack>>> = repo.observeMusicTracks(currentUserId)
        .onEach { list -> playerController.updatePlaylist(list) }
        .map<List<MusicTrack>, UiState<List<MusicTrack>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fs == null && error is CancellationException) throw error
            Log.w("MusicVM", "Error observing tracks", fs ?: error)
            emit(UiState.Error((fs ?: error).message ?: "Failed to load music"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _pendingUpload = MutableStateFlow<MediaProcessor.Mp3UploadPayload?>(null)
    val pendingUpload: StateFlow<MediaProcessor.Mp3UploadPayload?> = _pendingUpload.asStateFlow()

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _uploadProgress = MutableStateFlow(0f)
    val uploadProgress: StateFlow<Float> = _uploadProgress.asStateFlow()

    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError: StateFlow<String?> = _uploadError.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearUploadError() {
        _uploadError.value = null
    }

    fun prepareMp3Uri(context: Context, uri: Uri, tooLargeMsg: String, readErrorMsg: String) {
        viewModelScope.launch {
            _uploadError.value = null
            try {
                when (val res = MediaProcessor.readMp3MetadataAndChunks(context, uri)) {
                    is MediaProcessor.Mp3ReadResult.Ready -> _pendingUpload.value = res.payload
                    MediaProcessor.Mp3ReadResult.TooLarge -> _feedback.value = tooLargeMsg
                    MediaProcessor.Mp3ReadResult.Invalid -> _feedback.value = readErrorMsg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _feedback.value = readErrorMsg
            }
        }
    }

    fun cancelPendingUpload() {
        if (!_isUploading.value) {
            _pendingUpload.value = null
            _uploadError.value = null
        }
    }

    fun confirmUpload(
        title: String,
        artist: String,
        successMsg: String,
        timeoutMsg: String = "Upload timed out. Please check your connection and retry.",
        genericFailMsg: String = "Upload failed"
    ) {
        val payload = _pendingUpload.value ?: return
        if (_isUploading.value) return
        viewModelScope.launch {
            _isUploading.value = true
            _uploadProgress.value = 0.05f
            _uploadError.value = null
            try {
                val res = repo.uploadMp3Track(
                    title = title,
                    artist = artist,
                    payload = payload,
                    onProgress = { pct -> _uploadProgress.value = pct }
                )
                if (res.isSuccess) {
                    _pendingUpload.value = null
                    _uploadError.value = null
                    _feedback.value = successMsg
                } else {
                    val err = res.exceptionOrNull()
                    val msg = if (err is TimeoutException) timeoutMsg else (err?.localizedMessage ?: genericFailMsg)
                    _uploadError.value = msg
                    _feedback.value = msg
                }
            } catch (e: TimeoutCancellationException) {
                _uploadError.value = timeoutMsg
                _feedback.value = timeoutMsg
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = if (t is TimeoutException) timeoutMsg else (t.localizedMessage ?: genericFailMsg)
                _uploadError.value = msg
                _feedback.value = msg
            } finally {
                _isUploading.value = false
                _uploadProgress.value = 0f
            }
        }
    }

    fun deleteTrack(track: MusicTrack, deletedMsg: String) {
        viewModelScope.launch {
            val res = repo.deleteMp3Track(track)
            if (res.isSuccess) {
                _feedback.value = deletedMsg
            } else {
                _feedback.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun playTrack(track: MusicTrack) = playerController.playTrack(track)
    fun togglePlayPause() = playerController.togglePlayPause()
    fun seekTo(ms: Long) = playerController.seekTo(ms)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun playNext() = playerController.playNext()
    fun playPrevious() = playerController.playPrevious()
    fun closeMiniPlayer() = playerController.stopAndDismiss()

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }
}
