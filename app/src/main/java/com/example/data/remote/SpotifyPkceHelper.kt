package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

class SpotifyPkceHelper(private val context: Context) {
  private val prefs = context.getSharedPreferences("alun_spotify_auth", Context.MODE_PRIVATE)

  companion object {
    const val REDIRECT_URI = "alunmusic://spotify-callback"
    private const val SCOPES = "user-library-read user-top-read user-read-private"
    private const val KEY_VERIFIER = "pkce_verifier"
    private const val KEY_STATE = "pkce_state"
    private const val KEY_USER_TOKEN = "user_access_token"
    private const val KEY_REFRESH_TOKEN = "user_refresh_token"
    private const val KEY_EXPIRES_AT = "user_expires_at"
    private const val KEY_USER_NAME = "user_display_name"
    private const val KEY_CUSTOM_CLIENT_ID = "custom_spotify_client_id"
  }

  fun saveCustomClientId(clientId: String) {
    val clean = clientId.trim()
    if (clean.isBlank()) {
      prefs.edit().remove(KEY_CUSTOM_CLIENT_ID).apply()
    } else {
      prefs.edit().putString(KEY_CUSTOM_CLIENT_ID, clean).apply()
    }
  }

  fun getCustomClientId(): String? =
    prefs.getString(KEY_CUSTOM_CLIENT_ID, null)?.trim()?.takeIf { it.isNotBlank() }

  fun createAuthorizeIntent(clientId: String): Intent {
    val verifier = generateCodeVerifier()
    val challenge = generateCodeChallenge(verifier)
    val state = generateCodeVerifier().take(24)
    prefs.edit().putString(KEY_VERIFIER, verifier).putString(KEY_STATE, state).apply()

    val uri =
      Uri.parse("https://accounts.spotify.com/authorize")
        .buildUpon()
        .appendQueryParameter("client_id", clientId)
        .appendQueryParameter("response_type", "code")
        .appendQueryParameter("redirect_uri", REDIRECT_URI)
        .appendQueryParameter("code_challenge_method", "S256")
        .appendQueryParameter("code_challenge", challenge)
        .appendQueryParameter("state", state)
        .appendQueryParameter("scope", SCOPES)
        .build()

    return Intent(Intent.ACTION_VIEW, uri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  }

  fun getStoredVerifier(): String? = prefs.getString(KEY_VERIFIER, null)

  fun isValidCallbackState(returnedState: String?): Boolean {
    val expected = prefs.getString(KEY_STATE, null) ?: return true
    return returnedState != null && returnedState == expected
  }

  fun saveUserTokens(
    accessToken: String,
    refreshToken: String?,
    expiresInSec: Long,
    displayName: String? = null,
  ) {
    val expiresAt = System.currentTimeMillis() + (expiresInSec - 30L) * 1000L
    prefs
      .edit()
      .putString(KEY_USER_TOKEN, accessToken)
      .apply {
        if (!refreshToken.isNullOrBlank()) putString(KEY_REFRESH_TOKEN, refreshToken)
        if (!displayName.isNullOrBlank()) putString(KEY_USER_NAME, displayName)
      }
      .putLong(KEY_EXPIRES_AT, expiresAt)
      .apply()
  }

  fun saveUserDisplayName(name: String) {
    prefs.edit().putString(KEY_USER_NAME, name).apply()
  }

  fun getUserAccessToken(): String? {
    val token = prefs.getString(KEY_USER_TOKEN, null) ?: return null
    val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
    return if (System.currentTimeMillis() < expiresAt) token else null
  }

  fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

  fun getUserDisplayName(): String? = prefs.getString(KEY_USER_NAME, null)

  fun hasUserSession(): Boolean =
    !prefs.getString(KEY_USER_TOKEN, null).isNullOrBlank() ||
      !prefs.getString(KEY_REFRESH_TOKEN, null).isNullOrBlank()

  fun clearSession() {
    prefs
      .edit()
      .remove(KEY_VERIFIER)
      .remove(KEY_STATE)
      .remove(KEY_USER_TOKEN)
      .remove(KEY_REFRESH_TOKEN)
      .remove(KEY_EXPIRES_AT)
      .remove(KEY_USER_NAME)
      .apply()
  }

  private fun generateCodeVerifier(): String {
    val bytes = ByteArray(64)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
  }

  private fun generateCodeChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
    return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
  }
}
