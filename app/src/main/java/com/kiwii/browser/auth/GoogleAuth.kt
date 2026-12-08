package com.kiwii.browser.auth

import android.app.Activity
import android.content.Context
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.kiwii.browser.BuildConfig
import org.json.JSONObject

data class GoogleUser(
    val sub: String,
    val email: String,
    val name: String,
    val photoUrl: String?,
)

sealed interface AuthResult {
    data class Ok(val user: GoogleUser) : AuthResult
    data class Failed(val message: String, val cancelled: Boolean = false) : AuthResult
}

/**
 * "Continue with Google" through Android's Credential Manager.
 *
 *  - silent = true  -> only accounts that already authorised KiWii, auto-selected: zero taps.
 *  - silent = false -> the standard Google account sheet, so you can add any account on the device.
 *
 * No password is ever typed or stored. We keep just the name, email, avatar URL and Google's stable user id.
 */
class GoogleAuth(private val context: Context) {

    private val manager = CredentialManager.create(context)

    val isConfigured: Boolean
        get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.let { it.isNotBlank() && !it.startsWith("YOUR_WEB_CLIENT_ID") }

    suspend fun signIn(activity: Activity, silent: Boolean): AuthResult {
        if (!isConfigured) {
            return AuthResult.Failed(
                "Google sign-in isn't configured yet. Add kiwii.googleWebClientId to local.properties (see README)."
            )
        }
        val option = if (silent) {
            GetGoogleIdOption.Builder()
                .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
        } else {
            GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        }
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = manager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val g = GoogleIdTokenCredential.createFrom(credential.data)
                AuthResult.Ok(
                    GoogleUser(
                        sub = subjectOf(g.idToken) ?: g.id,
                        email = g.id,
                        name = g.displayName ?: g.id.substringBefore('@'),
                        photoUrl = g.profilePictureUri?.toString(),
                    )
                )
            } else {
                AuthResult.Failed("Unexpected credential type.")
            }
        } catch (e: GetCredentialCancellationException) {
            AuthResult.Failed("Cancelled", cancelled = true)
        } catch (e: NoCredentialException) {
            AuthResult.Failed(
                if (silent) "No previously used Google account." else "No Google account found on this device. Add one in Android Settings first.",
                cancelled = silent,
            )
        } catch (e: GetCredentialException) {
            AuthResult.Failed(e.message ?: "Google sign-in failed.")
        } catch (e: GoogleIdTokenParsingException) {
            AuthResult.Failed("Couldn't read the Google response.")
        }
    }

    /** Tells Credential Manager to forget the signed-in state so auto-select doesn't re-pick this account. */
    suspend fun signOut() {
        runCatching { manager.clearCredentialState(ClearCredentialStateRequest()) }
    }

    private fun subjectOf(idToken: String): String? = runCatching {
        val payload = idToken.split('.')[1]
        val json = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
        JSONObject(json).optString("sub").ifBlank { null }
    }.getOrNull()
}
