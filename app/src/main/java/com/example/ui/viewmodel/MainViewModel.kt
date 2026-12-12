package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.AppConfig
import com.example.data.remote.GitHubErrorMapper
import com.example.domain.model.AuthSession
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.PendingChangesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AuthUiState {
  data object CheckingSession : AuthUiState

  data object Unauthenticated : AuthUiState

  data class Authenticated(val session: AuthSession) : AuthUiState
}

@HiltViewModel
class MainViewModel
@Inject
constructor(
  private val authRepository: AuthRepository,
  private val pendingChangesRepository: PendingChangesRepository,
) : ViewModel() {

  private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.CheckingSession)
  val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

  private val _authBusy = MutableStateFlow(false)
  val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

  private val _authError = MutableStateFlow<String?>(null)
  val authError: StateFlow<String?> = _authError.asStateFlow()

  private val _launchBrowserEvents = MutableSharedFlow<Uri>(extraBufferCapacity = 4)
  val launchBrowserEvents: SharedFlow<Uri> = _launchBrowserEvents.asSharedFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  val totalPendingChanges: StateFlow<Int> =
    authRepository.sessionFlow
      .flatMapLatest { session ->
        if (session == null) flowOf(0)
        else pendingChangesRepository.observePendingCount(session.user.login)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val isOAuthConfigured: Boolean
    get() = AppConfig.isOAuthConfigured()

  init {
    verifySessionOnLaunch()
    viewModelScope.launch {
      authRepository.sessionFlow.collect { session ->
        if (_authState.value !is AuthUiState.CheckingSession) {
          _authState.value =
            if (session != null) AuthUiState.Authenticated(session)
            else AuthUiState.Unauthenticated
        }
      }
    }
  }

  private fun verifySessionOnLaunch() {
    viewModelScope.launch {
      val cached = authRepository.getCurrentSession()
      if (cached == null) {
        _authState.value = AuthUiState.Unauthenticated
        return@launch
      }
      val validated = authRepository.validateActiveSession()
      validated.fold(
        onSuccess = { session ->
          _authState.value =
            if (session != null) AuthUiState.Authenticated(session)
            else AuthUiState.Unauthenticated
        },
        onFailure = { throwable ->
          val err = GitHubErrorMapper.map(throwable)
          // Keep cached session if network is simply offline so user can view cached/staged work,
          // otherwise require re-auth
          _authState.value = AuthUiState.Authenticated(cached)
          _authError.value = err.userMessage
        },
      )
    }
  }

  fun startGitHubLogin() {
    viewModelScope.launch {
      _authError.value = null
      _authBusy.value = true
      authRepository.prepareOAuthAuthorizeUrl().fold(
        onSuccess = { uri ->
          _authBusy.value = false
          _launchBrowserEvents.tryEmit(uri)
        },
        onFailure = { err ->
          _authBusy.value = false
          _authError.value = GitHubErrorMapper.map(err).userMessage
        },
      )
    }
  }

  fun handleOAuthCallback(uri: Uri) {
    viewModelScope.launch {
      _authError.value = null
      _authBusy.value = true
      authRepository.handleOAuthCallback(uri).fold(
        onSuccess = { session ->
          _authBusy.value = false
          _authState.value = AuthUiState.Authenticated(session)
        },
        onFailure = { err ->
          _authBusy.value = false
          _authError.value = GitHubErrorMapper.map(err).userMessage
          if (_authState.value is AuthUiState.CheckingSession) {
            _authState.value = AuthUiState.Unauthenticated
          }
        },
      )
    }
  }

  fun switchGitHubAccount() {
    viewModelScope.launch {
      _authError.value = null
      _authBusy.value = true
      authRepository.prepareAccountSwitch().fold(
        onSuccess = { uri ->
          _authBusy.value = false
          _authState.value = AuthUiState.Unauthenticated
          _launchBrowserEvents.tryEmit(uri)
        },
        onFailure = { err ->
          _authBusy.value = false
          _authState.value = AuthUiState.Unauthenticated
          _authError.value = GitHubErrorMapper.map(err).userMessage
        },
      )
    }
  }

  fun signOut() {
    viewModelScope.launch {
      _authBusy.value = true
      authRepository.signOut()
      _authBusy.value = false
      _authState.value = AuthUiState.Unauthenticated
    }
  }

  fun clearError() {
    _authError.value = null
  }
}
