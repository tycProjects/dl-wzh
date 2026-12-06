package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.GeminiAiService
import com.example.data.PrimeFamilyRepository
import com.example.data.PrivacyPreferences
import com.example.data.PrivacyPreferencesStore
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.data.signOutFromFamilyVault
import com.example.ui.components.launchBiometricPrompt
import com.example.ui.screens.AppLockOverlayScreen
import com.example.ui.screens.AuthVaultScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PrimeHubScaffold
import com.example.ui.screens.SplashScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.HubStreamState
import com.example.ui.state.PrimeFamilyUiState
import com.example.ui.state.PrimeFamilyViewModel
import com.example.ui.state.PrimeHubViewModel
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PrimeFamilyTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : FragmentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    setContent {
      PrimeFamilyTheme {
        Surface(
          modifier = Modifier.fillMaxSize().background(ObsidianBlack),
          color = ObsidianBlack,
        ) {
          PrimeFamilyApp(activity = this)
        }
      }
    }
  }
}

@Composable
fun PrimeFamilyApp(
  activity: FragmentActivity,
  loginViewModel: PrimeFamilyViewModel = viewModel(),
) {
  val loginState by loginViewModel.uiState.collectAsStateWithLifecycle()

  AnimatedContent(
    targetState = loginState.destination,
    transitionSpec = {
      fadeIn(animationSpec = tween(320)) togetherWith fadeOut(animationSpec = tween(240))
    },
    label = "prime_family_navigation",
  ) { destination ->
    when (destination) {
      AppDestination.Splash -> {
        SplashScreen(
          onSplashComplete = loginViewModel::onSplashFinished,
        )
      }

      AppDestination.Login -> {
        LoginScreen(
          uiState = loginState,
          onPhoneNumberChanged = loginViewModel::onPhoneNumberChanged,
          onClearPhone = loginViewModel::onClearPhone,
          onCountrySelected = loginViewModel::onCountrySelected,
          onNextClicked = loginViewModel::onNextClicked,
        )
      }

      AppDestination.MemberPass -> {
        MemberVaultContainer(
          activity = activity,
          loginState = loginState,
          onReturnToLogin = loginViewModel::onReturnToLogin,
        )
      }
    }
  }
}

@Composable
private fun MemberVaultContainer(
  activity: FragmentActivity,
  loginState: PrimeFamilyUiState,
  onReturnToLogin: () -> Unit,
) {
  val context = LocalContext.current
  val appContext = context.applicationContext
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val privacyStore = remember(appContext) { PrivacyPreferencesStore(appContext) }
  val repository = remember(appContext) { PrimeFamilyRepository(appContext) }
  val aiService = remember { GeminiAiService() }

  val currentUser by remember { Firebase.auth.authStateFlow() }
    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
  val privacyPrefs by privacyStore.preferencesFlow
    .collectAsStateWithLifecycle(initialValue = PrivacyPreferences())

  var biometricUnlockedInSession by remember(currentUser?.uid) { mutableStateOf(false) }
  var biometricError by remember { mutableStateOf<String?>(null) }

  val activeUser = currentUser
  if (activeUser == null) {
    LaunchedEffect(privacyPrefs.screenshotBlockEnabled) {
      syncSecureFlag(activity, privacyPrefs.screenshotBlockEnabled)
    }

    val fullPhone = "${loginState.selectedCountry.dialCode} ${loginState.phoneNumber}".trim()
    AuthVaultScreen(
      phoneNumberDisplay = fullPhone,
      onAuthSuccess = {},
      onEditPhone = onReturnToLogin,
    )
  } else {
    val requiresLock =
      (privacyPrefs.appLockEnabled ||
        privacyPrefs.faceLockEnabled ||
        privacyPrefs.fingerprintLockEnabled) && !biometricUnlockedInSession

    if (requiresLock) {
      LaunchedEffect(activeUser.uid, requiresLock) {
        launchBiometricPrompt(
          activity = activity,
          title = "Unlock PRIME FAMILY",
          subtitle = "Verify Face or Fingerprint to open your encrypted family vault",
          onSuccess = {
            biometricError = null
            biometricUnlockedInSession = true
          },
          onError = { err -> biometricError = err },
        )
      }

      AppLockOverlayScreen(
        onUnlockClicked = {
          launchBiometricPrompt(
            activity = activity,
            title = "Unlock PRIME FAMILY",
            subtitle = "Verify Face or Fingerprint to open your encrypted family vault",
            onSuccess = {
              biometricError = null
              biometricUnlockedInSession = true
            },
            onError = { err -> biometricError = err },
          )
        },
        errorText = biometricError,
      )
    } else {
      key(activeUser.uid) {
        val formattedPhone =
          "${loginState.selectedCountry.dialCode} ${loginState.phoneNumber}".trim()
        val hubViewModel: PrimeHubViewModel =
          viewModel(
            key = activeUser.uid,
            factory =
              PrimeHubViewModel.provideFactory(
                repository = repository,
                aiService = aiService,
                privacyStore = privacyStore,
                currentUserId = activeUser.uid,
                initialPhoneNumber = formattedPhone,
              ),
          )

        val activeChatId by hubViewModel.activeChatId.collectAsStateWithLifecycle()
        val chatsState by hubViewModel.chatsState.collectAsStateWithLifecycle()
        val activeChat =
          (chatsState as? HubStreamState.Success)?.data?.firstOrNull { it.id == activeChatId }
        val shouldSecureWindow =
          privacyPrefs.screenshotBlockEnabled || (activeChat?.secretMode == true)

        LaunchedEffect(shouldSecureWindow) {
          syncSecureFlag(activity, shouldSecureWindow)
        }

        PrimeHubScaffold(
          viewModel = hubViewModel,
          onSignOut = {
            signOutFromFamilyVault(
              credentialManager = credentialManager,
              scope = scope,
              onSignOutComplete = {
                biometricUnlockedInSession = false
                onReturnToLogin()
              },
            )
          },
        )
      }
    }
  }
}

private fun syncSecureFlag(activity: FragmentActivity, shouldSecure: Boolean) {
  val currentlySecure =
    (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
  if (shouldSecure && !currentlySecure) {
    activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  } else if (!shouldSecure && currentlySecure) {
    activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SplashPreview() {
  PrimeFamilyTheme {
    SplashScreen(onSplashComplete = {})
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun LoginPreview() {
  PrimeFamilyTheme {
    LoginScreen(
      uiState = PrimeFamilyUiState(destination = AppDestination.Login),
      onPhoneNumberChanged = {},
      onClearPhone = {},
      onCountrySelected = {},
      onNextClicked = {},
    )
  }
}
