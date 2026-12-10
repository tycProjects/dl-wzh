package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.local.ActiveAccountSession
import com.example.data.local.LocalAccountStore
import com.example.data.local.LocalAuthResult
import com.example.ui.theme.AlunStrings
import com.example.ui.theme.IndonesianStrings
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class GoogleAccountSession(
  val uid: String,
  val displayName: String,
  val email: String?,
  val photoUrl: String?,
  val providerId: String,
  val isFirebaseBacked: Boolean = true,
) {
  fun toActiveAccountSession(): ActiveAccountSession =
    ActiveAccountSession(
      uid = uid,
      displayName = displayName,
      email = email,
      photoUrl = photoUrl,
      providerId = providerId,
      isFirebaseBacked = isFirebaseBacked,
    )
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

private tailrec fun Context.findActivityContext(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityContext()
    else -> null
  }

private fun FirebaseUser.toAccountSession(
  fallbackName: String? = null,
  fallbackEmail: String? = null,
  fallbackPhoto: String? = null,
): GoogleAccountSession =
  GoogleAccountSession(
    uid = uid,
    displayName =
      displayName?.takeIf { it.isNotBlank() }
        ?: fallbackName?.takeIf { it.isNotBlank() }
        ?: "Pendengar Wavely",
    email = email ?: fallbackEmail,
    photoUrl = photoUrl?.toString() ?: fallbackPhoto,
    providerId = providerId,
    isFirebaseBacked = true,
  )

object AuthHelper {
  private const val TAG = "Auth"

  // App-scoped supervisor so UI recomposition or sheet dismissal never cancels an in-flight auth callback
  private val authScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
  private val interactiveSignInRunning = AtomicBoolean(false)
  private var autoSignInJob: Job? = null

  fun isValidEmail(email: String): Boolean {
    val clean = email.trim()
    return clean.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(clean).matches()
  }

  fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    onAccountReceived: (GoogleAccountSession) -> Unit = {},
  ) {
    val existingUser = Firebase.auth.currentUser
    if (existingUser != null) {
      onAccountReceived(existingUser.toAccountSession())
      onAuthSuccess()
      return
    }
    if (interactiveSignInRunning.get() || !CloudNetworkGuard.isOnline(context)) {
      onUnauthenticated()
      return
    }
    val activity = context.findActivityContext()
    if (activity == null || activity.isFinishing || activity.isDestroyed) {
      onUnauthenticated()
      return
    }
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        onUnauthenticated()
        return
      }
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()

    autoSignInJob?.cancel()
    autoSignInJob =
      scope.launch {
        try {
          val cred = credentialManager.getCredential(activity, request).credential
          val googleCred = extractGoogleIdCredential(cred)
          if (googleCred != null) {
            val authResult =
              Firebase.auth
                .signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null))
                .await()
            val signedInUser = authResult.user ?: Firebase.auth.currentUser
            if (signedInUser != null) {
              onAccountReceived(
                signedInUser.toAccountSession(
                  fallbackName = googleCred.displayName,
                  fallbackEmail = googleCred.id,
                  fallbackPhoto = googleCred.profilePictureUri?.toString(),
                )
              )
              onAuthSuccess()
            } else {
              onUnauthenticated()
            }
          } else {
            onUnauthenticated()
          }
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          onUnauthenticated()
        }
      }
  }

  private inline fun safeNotify(crossinline block: () -> Unit) {
    try {
      block()
    } catch (t: Throwable) {
      Log.e(TAG, "Auth UI callback threw safely-caught error: ${t.javaClass.simpleName}", t)
    }
  }

  fun mapGoogleCredentialError(
    error: Throwable,
    strings: AlunStrings,
  ): String =
    when (error) {
      is GetCredentialInterruptedException -> strings.authNetworkError
      is GetCredentialProviderConfigurationException -> strings.authGoogleWebViewOrSdkHint
      is NoCredentialException -> strings.authGoogleUnavailableHint
      is GoogleIdTokenParsingException -> strings.authUnrecognizedCredential
      is GetCredentialException ->
        if (error.type.contains("NO_CREDENTIAL", ignoreCase = true)) strings.authGoogleUnavailableHint
        else strings.authGoogleWebViewOrSdkHint
      is UnsupportedOperationException, is SecurityException, is LinkageError ->
        strings.authGoogleWebViewOrSdkHint
      is Exception -> mapFirebaseAuthError(error, strings, fallback = strings.authGoogleFailedFallback)
      else -> strings.authGoogleFailedFallback
    }

  fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    strings: AlunStrings = IndonesianStrings,
    onStatusChanged: (String) -> Unit = {},
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
    onAccountReceived: (GoogleAccountSession) -> Unit = {},
  ) {
    if (credentialManager == null) {
      safeNotify { onAuthError(strings.authGoogleWebViewOrSdkHint) }
      return
    }

    if (!CloudNetworkGuard.isOnline(context)) {
      safeNotify { onAuthError(strings.authNetworkError) }
      return
    }

    val activity = context.findActivityContext()
    if (activity == null || activity.isFinishing || activity.isDestroyed) {
      safeNotify { onAuthError(strings.authGoogleWebViewOrSdkHint) }
      return
    }

    val clientId =
      try {
        context.getString(R.string.default_web_client_id).trim()
      } catch (_: Exception) {
        ""
      }
    if (clientId.isBlank() || clientId.contains("REPLACE_WITH", ignoreCase = true)) {
      safeNotify { onAuthError(strings.authMissingGoogleConfig) }
      return
    }

    if (!interactiveSignInRunning.compareAndSet(false, true)) {
      safeNotify { onStatusChanged(strings.authGoogleStatusOpening) }
      return
    }

    // Cancel any background auto-sign-in attempt so CredentialManager handles only this user action
    autoSignInJob?.cancel()
    autoSignInJob = null
    safeNotify { onStatusChanged(strings.authGoogleStatusOpening) }

    authScope.launch {
      try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        val cred =
          try {
            credentialManager.getCredential(activity, request).credential
          } catch (primaryErr: GetCredentialException) {
            if (primaryErr is GetCredentialCancellationException) throw primaryErr
            val fallbackOption =
              GetGoogleIdOption.Builder()
                .setServerClientId(clientId)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
            credentialManager.getCredential(activity, fallbackRequest).credential
          }

        val googleCred = extractGoogleIdCredential(cred)
        if (googleCred == null) {
          safeNotify { onAuthError(strings.authUnrecognizedCredential) }
          return@launch
        }

        val chosenLabel =
          googleCred.displayName?.takeIf { it.isNotBlank() }
            ?: googleCred.id.takeIf { it.isNotBlank() }
            ?: "Google"
        safeNotify { onStatusChanged(strings.authGoogleStatusSelected(chosenLabel)) }

        val authResult =
          Firebase.auth
            .signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null))
            .await()
        val signedInUser = authResult.user ?: Firebase.auth.currentUser
        if (signedInUser != null) {
          runCatching { LocalAccountStore(context.applicationContext).clearActiveSession() }
          val session =
            signedInUser.toAccountSession(
              fallbackName = googleCred.displayName,
              fallbackEmail = googleCred.id,
              fallbackPhoto = googleCred.profilePictureUri?.toString(),
            )
          safeNotify { onAccountReceived(session) }
          safeNotify { onAuthSuccess() }
        } else {
          safeNotify { onAuthError(strings.authUnrecognizedCredential) }
        }
      } catch (e: CancellationException) {
        withContext(NonCancellable) { safeNotify { onAuthCancelled() } }
        throw e
      } catch (_: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In cancelled or dismissed")
        safeNotify { onAuthCancelled() }
      } catch (t: Throwable) {
        Log.e(TAG, "Google Sign-In failed: ${t.javaClass.simpleName} (${t.localizedMessage})")
        safeNotify { onAuthError(mapGoogleCredentialError(t, strings)) }
      } finally {
        interactiveSignInRunning.set(false)
      }
    }
  }

  private fun extractGoogleIdCredential(cred: androidx.credentials.Credential): GoogleIdTokenCredential? =
    when {
      cred is GoogleIdTokenCredential -> cred
      cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ->
        GoogleIdTokenCredential.createFrom(cred.data)
      else -> null
    }

  fun signInWithEmail(
    context: Context,
    email: String,
    password: String,
    scope: CoroutineScope,
    strings: AlunStrings,
    onSuccess: (GoogleAccountSession, String) -> Unit,
    onError: (String) -> Unit,
  ) {
    val cleanEmail = email.trim()
    if (!isValidEmail(cleanEmail)) {
      onError(strings.authErrorInvalidEmail)
      return
    }
    if (password.length < 6) {
      onError(strings.authInvalidCredentials)
      return
    }

    authScope.launch {
      val localStore = LocalAccountStore(context.applicationContext)
      if (CloudNetworkGuard.isOnline(context)) {
        try {
          val result = Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
          val user = result.user ?: Firebase.auth.currentUser
          if (user != null) {
            localStore.clearActiveSession()
            val session = user.toAccountSession(fallbackEmail = cleanEmail)
            onSuccess(session, strings.authLoginSuccess(session.displayName))
            return@launch
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w(TAG, "Firebase email sign-in fallback check: ${e.javaClass.simpleName}")
          val shouldCheckLocal =
            (e is FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED") ||
              e is FirebaseAuthInvalidUserException ||
              e is FirebaseAuthInvalidCredentialsException ||
              e is FirebaseNetworkException ||
              e is IOException
          if (!shouldCheckLocal) {
            onError(mapFirebaseAuthError(e, strings, fallback = strings.authInvalidCredentials))
            return@launch
          }
          // Try locally registered account store before returning error
          when (val localRes = localStore.signInAccount(cleanEmail, password)) {
            is LocalAuthResult.Success -> {
              val s = localRes.session
              onSuccess(
                GoogleAccountSession(
                  uid = s.uid,
                  displayName = s.displayName,
                  email = s.email,
                  photoUrl = s.photoUrl,
                  providerId = s.providerId,
                  isFirebaseBacked = false,
                ),
                strings.authLoginSuccess(s.displayName),
              )
              return@launch
            }
            is LocalAuthResult.InvalidPassword -> {
              onError(strings.authInvalidCredentials)
              return@launch
            }
            is LocalAuthResult.AccountNotFound -> {
              val msg =
                if (e is FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED") {
                  strings.authUserNotFound
                } else {
                  mapFirebaseAuthError(e, strings, fallback = strings.authInvalidCredentials)
                }
              onError(msg)
              return@launch
            }
            else -> Unit
          }
        }
      } else {
        // Offline sign-in against locally stored PBKDF2 account
        when (val localRes = localStore.signInAccount(cleanEmail, password)) {
          is LocalAuthResult.Success -> {
            val s = localRes.session
            onSuccess(
              GoogleAccountSession(
                uid = s.uid,
                displayName = s.displayName,
                email = s.email,
                photoUrl = s.photoUrl,
                providerId = s.providerId,
                isFirebaseBacked = false,
              ),
              strings.authLoginSuccess(s.displayName),
            )
          }
          is LocalAuthResult.InvalidPassword -> onError(strings.authInvalidCredentials)
          is LocalAuthResult.AccountNotFound -> onError(strings.authUserNotFound)
          else -> onError(strings.authNetworkError)
        }
      }
    }
  }

  fun registerWithEmail(
    context: Context,
    displayName: String,
    email: String,
    password: String,
    scope: CoroutineScope,
    strings: AlunStrings,
    onSuccess: (GoogleAccountSession, String) -> Unit,
    onError: (String) -> Unit,
  ) {
    val cleanName = displayName.trim()
    val cleanEmail = email.trim()
    if (cleanName.isBlank()) {
      onError(strings.authErrorBlankName)
      return
    }
    if (!isValidEmail(cleanEmail)) {
      onError(strings.authErrorInvalidEmail)
      return
    }
    if (password.length < 8) {
      onError(strings.authErrorShortPassword)
      return
    }

    authScope.launch {
      val localStore = LocalAccountStore(context.applicationContext)
      if (CloudNetworkGuard.isOnline(context)) {
        try {
          val result = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
          val user = result.user
          if (user != null) {
            runCatching {
              user.updateProfile(userProfileChangeRequest { this.displayName = cleanName }).await()
            }
            localStore.clearActiveSession()
            val session = user.toAccountSession(fallbackName = cleanName, fallbackEmail = cleanEmail)
            onSuccess(session, strings.authRegisterSuccess(cleanName))
            return@launch
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w(TAG, "Firebase email registration fallback check: ${e.javaClass.simpleName}")
          val allowLocalFallback =
            (e is FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED") ||
              e is FirebaseNetworkException ||
              e is IOException
          if (!allowLocalFallback) {
            onError(mapFirebaseAuthError(e, strings, fallback = strings.authGoogleFailedFallback))
            return@launch
          }
        }
      }

      when (val localRes = localStore.registerAccount(cleanName, cleanEmail, password)) {
        is LocalAuthResult.Success -> {
          val s = localRes.session
          onSuccess(
            GoogleAccountSession(
              uid = s.uid,
              displayName = s.displayName,
              email = s.email,
              photoUrl = s.photoUrl,
              providerId = s.providerId,
              isFirebaseBacked = false,
            ),
            strings.authRegisterSuccess(s.displayName),
          )
        }
        is LocalAuthResult.EmailAlreadyRegistered -> onError(strings.authEmailInUse)
        else -> onError(strings.authGoogleFailedFallback)
      }
    }
  }

  fun sendPasswordReset(
    context: Context,
    email: String,
    scope: CoroutineScope,
    strings: AlunStrings,
    onSent: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    val cleanEmail = email.trim()
    if (!isValidEmail(cleanEmail)) {
      onError(strings.authErrorInvalidEmail)
      return
    }
    if (!CloudNetworkGuard.isOnline(context)) {
      onError(strings.authNetworkError)
      return
    }
    authScope.launch {
      try {
        Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
        onSent(strings.authResetSent)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Password reset failed: ${e.javaClass.simpleName}")
        onError(mapFirebaseAuthError(e, strings, fallback = strings.authNetworkError))
      }
    }
  }

  private fun mapFirebaseAuthError(
    e: Exception,
    strings: AlunStrings,
    fallback: String,
  ): String =
    when {
      e is FirebaseAuthUserCollisionException -> strings.authEmailInUse
      e is FirebaseAuthWeakPasswordException -> strings.authWeakPassword
      e is FirebaseAuthInvalidUserException -> strings.authUserNotFound
      e is FirebaseAuthInvalidCredentialsException -> strings.authInvalidCredentials
      e is FirebaseNetworkException || e is IOException -> strings.authNetworkError
      e is FirebaseTooManyRequestsException -> strings.authTooManyRequests
      e is FirebaseAuthException ->
        when (e.errorCode) {
          "ERROR_OPERATION_NOT_ALLOWED" -> strings.authEmailProviderDisabled
          "ERROR_EMAIL_ALREADY_IN_USE" -> strings.authEmailInUse
          "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> strings.authInvalidCredentials
          "ERROR_USER_NOT_FOUND" -> strings.authUserNotFound
          "ERROR_WEAK_PASSWORD" -> strings.authWeakPassword
          "ERROR_NETWORK_REQUEST_FAILED" -> strings.authNetworkError
          else -> e.localizedMessage ?: fallback
        }
      else -> e.localizedMessage ?: fallback
    }

  fun signOut(
    context: Context,
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
  ) {
    authScope.launch {
      withContext(NonCancellable) {
        try {
          LocalAccountStore(context.applicationContext).clearActiveSession()
        } catch (_: Exception) {
        }
        try {
          credentialManager?.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
          Log.w(TAG, "Failed to clear credential state")
        } finally {
          runCatching { Firebase.auth.signOut() }
          safeNotify { onSignOutComplete() }
        }
      }
    }
  }
}
