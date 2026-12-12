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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RepoVisibilityFilter {
  ALL,
  PUBLIC,
  PRIVATE,
}

@HiltViewModel
class ProjectsViewModel
@Inject
constructor(
  private val authRepository: AuthRepository,
  private val projectRepository: GitHubProjectRepository,
  private val pendingChangesRepository: PendingChangesRepository,
) : ViewModel() {

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _visibilityFilter = MutableStateFlow(RepoVisibilityFilter.ALL)
  val visibilityFilter: StateFlow<RepoVisibilityFilter> = _visibilityFilter.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  private val _errorMessage = MutableStateFlow<String?>(null)
  val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  private val rawProjects =
    authRepository.sessionFlow.flatMapLatest { session ->
      if (session == null) flowOf(emptyList())
      else projectRepository.observeCachedProjects(session.user.login)
    }

  @OptIn(ExperimentalCoroutinesApi::class)
  val pendingCountByRepo: StateFlow<Map<String, Int>> =
    authRepository.sessionFlow
      .flatMapLatest { session ->
        if (session == null) flowOf(emptyMap())
        else
          pendingChangesRepository.observeAccountChanges(session.user.login).let { flow ->
            flow.combine(flowOf(Unit)) { list, _ ->
              list.groupingBy { it.repoFullName }.eachCount()
            }
          }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val filteredProjects: StateFlow<List<GitHubRepository>> =
    combine(rawProjects, _searchQuery, _visibilityFilter) { projects, query, filter ->
        projects.filter { repo ->
          val matchesQuery =
            query.isBlank() ||
              repo.name.contains(query, ignoreCase = true) ||
              (repo.description?.contains(query, ignoreCase = true) == true)
          val matchesVis =
            when (filter) {
              RepoVisibilityFilter.ALL -> true
              RepoVisibilityFilter.PUBLIC -> !repo.isPrivate
              RepoVisibilityFilter.PRIVATE -> repo.isPrivate
            }
          matchesQuery && matchesVis
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    refresh()
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun updateVisibilityFilter(filter: RepoVisibilityFilter) {
    _visibilityFilter.value = filter
  }

  fun refresh() {
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      _isLoading.value = true
      _errorMessage.value = null
      projectRepository.refreshRepositories(session.user.login).onFailure { err ->
        _errorMessage.value = GitHubErrorMapper.map(err).userMessage
      }
      _isLoading.value = false
    }
  }
}
