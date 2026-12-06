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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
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
)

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

private fun FirebaseUser.toAccountSession(): GoogleAccountSession =
  GoogleAccountSession(
    uid = uid,
    displayName = displayName?.takeIf { it.isNotBlank() } ?: "Pendengar Alun",
    email = email,
    photoUrl = photoUrl?.toString(),
    providerId = providerId,
  )

object AuthHelper {
  private const val TAG = "Auth"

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
    if (!CloudNetworkGuard.isOnline(context)) {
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
    scope.launch {
      try {
        val cred = credentialManager.getCredential(activity, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
          val authResult =
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
          val signedInUser = authResult.user ?: Firebase.auth.currentUser
          if (signedInUser != null) {
            onAccountReceived(signedInUser.toAccountSession())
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

  fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    strings: AlunStrings = IndonesianStrings,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
    onAccountReceived: (GoogleAccountSession) -> Unit = {},
  ) {
    if (!CloudNetworkGuard.isOnline(context)) {
      onAuthError(strings.authNetworkError)
      return
    }

    val activity = context.findActivityContext()
    if (activity == null || activity.isFinishing || activity.isDestroyed) {
      onAuthError(strings.authGoogleFailedFallback)
      return
    }

    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        onAuthError(strings.authMissingGoogleConfig)
        return
      }

    scope.launch {
      try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        val cred =
          try {
            credentialManager.getCredential(activity, request).credential
          } catch (primaryErr: GetCredentialException) {
            if (primaryErr is GetCredentialCancellationException) throw primaryErr
            // Single-option fallback for devices/emulators that reject GetSignInWithGoogleOption
            val fallbackOption =
              GetGoogleIdOption.Builder()
                .setServerClientId(clientId)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
            credentialManager.getCredential(activity, fallbackRequest).credential
          }

        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
          val authResult =
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
          val signedInUser = authResult.user ?: Firebase.auth.currentUser
          if (signedInUser != null) {
            onAccountReceived(signedInUser.toAccountSession())
            onAuthSuccess()
          } else {
            onAuthError(strings.authUnrecognizedCredential)
          }
        } else {
          onAuthError(strings.authUnrecognizedCredential)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In cancelled or dismissed")
        onAuthCancelled()
      } catch (e: GetCredentialInterruptedException) {
        Log.w(TAG, "Google Sign-In interrupted: ${e.type}")
        onAuthError(strings.authNetworkError)
      } catch (e: GetCredentialProviderConfigurationException) {
        Log.w(TAG, "Credential provider configuration mismatch: ${e.type}")
        onAuthError(strings.authMissingGoogleConfig)
      } catch (e: NoCredentialException) {
        Log.w(TAG, "No Google credential available on device: ${e.type}")
        onAuthError(strings.authGoogleUnavailableHint)
      } catch (e: GoogleIdTokenParsingException) {
        Log.w(TAG, "Failed to parse Google ID token")
        onAuthError(strings.authUnrecognizedCredential)
      } catch (e: GetCredentialException) {
        Log.w(TAG, "CredentialManager error: ${e.type}")
        onAuthError(strings.authGoogleUnavailableHint)
      } catch (e: Exception) {
        Log.e(TAG, "Google Sign-In failed: ${e.javaClass.simpleName}")
        onAuthError(mapFirebaseAuthError(e, strings, fallback = strings.authGoogleFailedFallback))
      }
    }
  }

  fun signInWithEmail(
    email: String,
    password: String,
    scope: CoroutineScope,
    strings: AlunStrings,
    onSuccess: () -> Unit,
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
    scope.launch {
      try {
        Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
        onSuccess()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Email sign-in failed: ${e.javaClass.simpleName}")
        onError(mapFirebaseAuthError(e, strings, fallback = strings.authInvalidCredentials))
      }
    }
  }

  fun registerWithEmail(
    displayName: String,
    email: String,
    password: String,
    scope: CoroutineScope,
    strings: AlunStrings,
    onSuccess: () -> Unit,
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
    scope.launch {
      try {
        val result = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
        val user = result.user
        if (user != null) {
          try {
            user.updateProfile(userProfileChangeRequest { this.displayName = cleanName }).await()
          } catch (_: Exception) {
            // Non-fatal if display name update lags; user is already authenticated
          }
        }
        onSuccess()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Email registration failed: ${e.javaClass.simpleName}")
        onError(mapFirebaseAuthError(e, strings, fallback = strings.authGoogleFailedFallback))
      }
    }
  }

  fun sendPasswordReset(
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
    scope.launch {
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
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
  ) {
    scope.launch {
      withContext(NonCancellable) {
        try {
          credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
          Log.w(TAG, "Failed to clear credential state")
        } finally {
          Firebase.auth.signOut()
          onSignOutComplete()
        }
      }
    }
  }
}
