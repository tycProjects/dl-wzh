package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.GitHubErrorMapper
import com.example.domain.model.GitHubRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.GitHubProjectRepository
import com.example.domain.repository.PendingChangesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel
@Inject
constructor(
  private val authRepository: AuthRepository,
  private val projectRepository: GitHubProjectRepository,
  private val pendingChangesRepository: PendingChangesRepository,
) : ViewModel() {

  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

  private val _errorMessage = MutableStateFlow<String?>(null)
  val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  val recentProjects: StateFlow<List<GitHubRepository>> =
    authRepository.sessionFlow
      .flatMapLatest { session ->
        if (session == null) flowOf(emptyList())
        else projectRepository.observeRecentProjects(session.user.login, limit = 5)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  @OptIn(ExperimentalCoroutinesApi::class)
  val totalProjectCount: StateFlow<Int> =
    authRepository.sessionFlow
      .flatMapLatest { session ->
        if (session == null) flowOf(0)
        else projectRepository.observeCachedProjects(session.user.login).map { it.size }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  @OptIn(ExperimentalCoroutinesApi::class)
  val pendingChangesCount: StateFlow<Int> =
    authRepository.sessionFlow
      .flatMapLatest { session ->
        if (session == null) flowOf(0)
        else pendingChangesRepository.observePendingCount(session.user.login)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  init {
    refresh()
  }

  fun refresh() {
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      _isRefreshing.value = true
      _errorMessage.value = null
      projectRepository.refreshRepositories(session.user.login).onFailure { err ->
        _errorMessage.value = GitHubErrorMapper.map(err).userMessage
      }
      _isRefreshing.value = false
    }
  }
}
