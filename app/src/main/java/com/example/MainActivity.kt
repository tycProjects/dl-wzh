package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.navigation.ZipExplorerAuthenticatedShell
import com.example.ui.screens.GitHubLoginScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ZipExplorerTheme
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

  private val mainViewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIncomingOAuthIntent(intent)

    setContent {
      ZipExplorerTheme {
        val authState by mainViewModel.authState.collectAsStateWithLifecycle()
        val authBusy by mainViewModel.authBusy.collectAsStateWithLifecycle()
        val authError by mainViewModel.authError.collectAsStateWithLifecycle()
        val totalPendingChanges by mainViewModel.totalPendingChanges.collectAsStateWithLifecycle()

        LaunchedEffect(Unit) {
          mainViewModel.launchBrowserEvents.collect { authorizeUri ->
            launchOAuthInBrowser(authorizeUri)
          }
        }

        when (val state = authState) {
          AuthUiState.CheckingSession -> SplashScreen()
          AuthUiState.Unauthenticated ->
            GitHubLoginScreen(
              isOAuthConfigured = mainViewModel.isOAuthConfigured,
              isBusy = authBusy,
              errorMessage = authError,
              onContinueWithGitHub = mainViewModel::startGitHubLogin,
              onDismissError = mainViewModel::clearError,
            )
          is AuthUiState.Authenticated ->
            ZipExplorerAuthenticatedShell(
              session = state.session,
              totalPendingChanges = totalPendingChanges,
              onChangeGitHubAccount = mainViewModel::switchGitHubAccount,
              onSignOut = mainViewModel::signOut,
            )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingOAuthIntent(intent)
  }

  private fun handleIncomingOAuthIntent(intent: Intent?) {
    val data = intent?.data ?: return
    if (data.scheme == "zipexplorer" && data.host == "oauth") {
      mainViewModel.handleOAuthCallback(data)
      intent.data = null
    }
  }

  private fun launchOAuthInBrowser(uri: Uri) {
    val customTabsIntent = CustomTabsIntent.Builder().setShowTitle(true).build()
    runCatching { customTabsIntent.launchUrl(this, uri) }
      .onFailure {
        val fallback = Intent(Intent.ACTION_VIEW, uri)
        startActivity(fallback)
      }
  }
}
