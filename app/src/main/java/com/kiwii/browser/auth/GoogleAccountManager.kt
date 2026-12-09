package com.kiwii.browser.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.kiwii.browser.R
import com.kiwii.browser.data.model.GoogleAccountProfile
import java.security.SecureRandom
import java.util.Base64

sealed class GoogleAuthResult {
    data class Success(val profile: GoogleAccountProfile) : GoogleAuthResult()
    data class Error(val message: String, val isConfigMissing: Boolean = false) : GoogleAuthResult()
}

class GoogleAccountManager(private val context: Context) {

    private val credentialManager = CredentialManager.create(context)

    suspend fun signInWithGoogle(activityContext: Context): GoogleAuthResult {
        val webClientId = context.getString(R.string.google_web_client_id)
        if (webClientId.startsWith("YOUR_WEB_CLIENT_ID")) {
            return GoogleAuthResult.Error(
                message = "Configure your Google OAuth Web Client ID in res/values/strings.xml to enable live Google Sign-In, or use Local Profile below.",
                isConfigMissing = true
            )
        }

        val nonce = generateNonce()
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId)
            .setNonce(nonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            when (val cred = result.credential) {
                is CustomCredential -> {
                    if (cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val googleIdCred = GoogleIdTokenCredential.createFrom(cred.data)
                        GoogleAuthResult.Success(
                            GoogleAccountProfile(
                                id = googleIdCred.id,
                                email = googleIdCred.id,
                                displayName = googleIdCred.displayName ?: googleIdCred.id,
                                givenName = googleIdCred.givenName,
                                familyName = googleIdCred.familyName,
                                photoUrl = googleIdCred.profilePictureUri?.toString(),
                                idTokenPreview = googleIdCred.idToken.take(18) + "..."
                            )
                        )
                    } else {
                        GoogleAuthResult.Error("Unsupported credential type: ${cred.type}")
                    }
                }
                else -> GoogleAuthResult.Error("Unexpected credential response")
            }
        } catch (e: GetCredentialException) {
            Log.w("KiWiiAuth", "Google Sign-In failed", e)
            tryOneTapFallback(activityContext, webClientId, nonce)
                ?: GoogleAuthResult.Error(e.localizedMessage ?: "Google Sign-In cancelled")
        }
    }

    private suspend fun tryOneTapFallback(
        activityContext: Context,
        webClientId: String,
        nonce: String
    ): GoogleAuthResult? {
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .setNonce(nonce)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activityContext, request)
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdCred = GoogleIdTokenCredential.createFrom(cred.data)
                GoogleAuthResult.Success(
                    GoogleAccountProfile(
                        id = googleIdCred.id,
                        email = googleIdCred.id,
                        displayName = googleIdCred.displayName ?: googleIdCred.id,
                        givenName = googleIdCred.givenName,
                        familyName = googleIdCred.familyName,
                        photoUrl = googleIdCred.profilePictureUri?.toString(),
                        idTokenPreview = googleIdCred.idToken.take(18) + "..."
                    )
                )
            } else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signOut() {
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private fun generateNonce(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
