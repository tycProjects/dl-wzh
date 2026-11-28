package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Post
import com.example.data.model.PublicProfile
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.model.UserReport
import com.example.data.repository.MusicAndAdminRepository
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

class AdminViewModel(
    private val repo: MusicAndAdminRepository,
    currentUserId: String
) : ViewModel() {

    val usersState: StateFlow<UiState<List<PublicProfile>>> = repo.observeAllProfilesAdmin(currentUserId)
        .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            Log.w("AdminVM", "Users error", fs ?: error)
            emit(UiState.Error((fs ?: error).message ?: "Failed to load users"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val postsState: StateFlow<UiState<List<Post>>> = repo.observeAllPostsAdmin(currentUserId)
        .map<List<Post>, UiState<List<Post>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load posts"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storiesState: StateFlow<UiState<List<Story>>> = repo.observeAllStoriesAdmin(currentUserId)
        .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load stories"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reportsState: StateFlow<UiState<List<UserReport>>> = repo.observeAllReportsAdmin(currentUserId)
        .map<List<UserReport>, UiState<List<UserReport>>> { UiState.Success(it) }
        .catch { error ->
            val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fs == null && error is CancellationException) throw error
            emit(UiState.Error((fs ?: error).message ?: "Failed to load reports"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun toggleSuspendUser(profile: PublicProfile) {
        viewModelScope.launch {
            _busy.value = true
            val res = repo.setUserSuspended(profile.uid, !profile.suspended)
            _busy.value = false
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteUser(profile: PublicProfile) {
        viewModelScope.launch {
            _busy.value = true
            val res = repo.adminDeleteUser(profile)
            _busy.value = false
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val res = repo.adminDeletePost(postId)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            val res = repo.adminDeleteStory(storyId)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun dismissReport(reportId: String) {
        viewModelScope.launch {
            val res = repo.adminDismissReport(reportId)
            if (res.isFailure) _feedback.value = res.exceptionOrNull()?.localizedMessage
        }
    }
}
