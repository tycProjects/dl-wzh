package com.example.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AuthSession
import com.example.domain.model.GitHubUser
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "zipexplorer_secure_prefs")

interface TokenStorage {
  val sessionFlow: Flow<AuthSession?>

  suspend fun getAccessToken(): String?

  suspend fun getCurrentSession(): AuthSession?

  suspend fun saveSession(session: AuthSession)

  suspend fun clearSession()

  suspend fun savePendingOAuthAttempt(state: String, codeVerifier: String)

  suspend fun consumePendingOAuthAttempt(): Pair<String, String>?

  suspend fun saveLastSelectedBranch(repoFullName: String, branch: String)

  suspend fun getLastSelectedBranch(repoFullName: String): String?
}

@Singleton
class SecureTokenStorage
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val cryptoManager: CryptoManager,
) : TokenStorage {

  private object Keys {
    val ENCRYPTED_ACCESS_TOKEN = stringPreferencesKey("enc_access_token")
    val TOKEN_TYPE = stringPreferencesKey("token_type")
    val SCOPE = stringPreferencesKey("scope")
    val EXPIRES_AT_MS = longPreferencesKey("expires_at_ms")
    val USER_ID = longPreferencesKey("user_id")
    val USER_LOGIN = stringPreferencesKey("user_login")
    val USER_NAME = stringPreferencesKey("user_name")
    val USER_AVATAR_URL = stringPreferencesKey("user_avatar_url")
    val USER_HTML_URL = stringPreferencesKey("user_html_url")
    val USER_EMAIL = stringPreferencesKey("user_email")

    val OAUTH_PENDING_STATE = stringPreferencesKey("oauth_pending_state")
    val OAUTH_PENDING_VERIFIER = stringPreferencesKey("oauth_pending_verifier")
  }

  override val sessionFlow: Flow<AuthSession?> =
    context.sessionDataStore.data.map { prefs -> prefs.toSession() }

  override suspend fun getAccessToken(): String? {
    val prefs = context.sessionDataStore.data.first()
    val encrypted = prefs[Keys.ENCRYPTED_ACCESS_TOKEN] ?: return null
    val expiresAt = prefs[Keys.EXPIRES_AT_MS] ?: 0L
    if (expiresAt > 0L && System.currentTimeMillis() > expiresAt) {
      return null
    }
    return cryptoManager.decrypt(encrypted)
  }

  override suspend fun getCurrentSession(): AuthSession? {
    return context.sessionDataStore.data.first().toSession()
  }

  override suspend fun saveSession(session: AuthSession) {
    val encryptedToken = cryptoManager.encrypt(session.accessToken)
    context.sessionDataStore.edit { prefs ->
      prefs[Keys.ENCRYPTED_ACCESS_TOKEN] = encryptedToken
      prefs[Keys.TOKEN_TYPE] = session.tokenType
      prefs[Keys.SCOPE] = session.scope
      prefs[Keys.EXPIRES_AT_MS] = session.expiresAtMs
      prefs[Keys.USER_ID] = session.user.id
      prefs[Keys.USER_LOGIN] = session.user.login
      prefs[Keys.USER_NAME] = session.user.name ?: ""
      prefs[Keys.USER_AVATAR_URL] = session.user.avatarUrl
      prefs[Keys.USER_HTML_URL] = session.user.htmlUrl
      prefs[Keys.USER_EMAIL] = session.user.email ?: ""
    }
  }

  override suspend fun clearSession() {
    context.sessionDataStore.edit { prefs ->
      prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
      prefs.remove(Keys.TOKEN_TYPE)
      prefs.remove(Keys.SCOPE)
      prefs.remove(Keys.EXPIRES_AT_MS)
      prefs.remove(Keys.USER_ID)
      prefs.remove(Keys.USER_LOGIN)
      prefs.remove(Keys.USER_NAME)
      prefs.remove(Keys.USER_AVATAR_URL)
      prefs.remove(Keys.USER_HTML_URL)
      prefs.remove(Keys.USER_EMAIL)
      prefs.remove(Keys.OAUTH_PENDING_STATE)
      prefs.remove(Keys.OAUTH_PENDING_VERIFIER)
    }
  }

  override suspend fun savePendingOAuthAttempt(state: String, codeVerifier: String) {
    val encState = cryptoManager.encrypt(state)
    val encVerifier = cryptoManager.encrypt(codeVerifier)
    context.sessionDataStore.edit { prefs ->
      prefs[Keys.OAUTH_PENDING_STATE] = encState
      prefs[Keys.OAUTH_PENDING_VERIFIER] = encVerifier
    }
  }

  override suspend fun consumePendingOAuthAttempt(): Pair<String, String>? {
    val prefs = context.sessionDataStore.data.first()
    val encState = prefs[Keys.OAUTH_PENDING_STATE] ?: return null
    val encVerifier = prefs[Keys.OAUTH_PENDING_VERIFIER] ?: return null
    context.sessionDataStore.edit { editPrefs ->
      editPrefs.remove(Keys.OAUTH_PENDING_STATE)
      editPrefs.remove(Keys.OAUTH_PENDING_VERIFIER)
    }
    val state = cryptoManager.decrypt(encState) ?: return null
    val verifier = cryptoManager.decrypt(encVerifier) ?: return null
    return state to verifier
  }

  override suspend fun saveLastSelectedBranch(repoFullName: String, branch: String) {
    val key = stringPreferencesKey("branch_$repoFullName")
    context.sessionDataStore.edit { prefs -> prefs[key] = branch }
  }

  override suspend fun getLastSelectedBranch(repoFullName: String): String? {
    val key = stringPreferencesKey("branch_$repoFullName")
    return context.sessionDataStore.data.first()[key]
  }

  private fun Preferences.toSession(): AuthSession? {
    val encToken = this[Keys.ENCRYPTED_ACCESS_TOKEN] ?: return null
    val token = cryptoManager.decrypt(encToken) ?: return null
    val login = this[Keys.USER_LOGIN] ?: return null
    val id = this[Keys.USER_ID] ?: return null
    val expiresAt = this[Keys.EXPIRES_AT_MS] ?: 0L
    if (expiresAt > 0L && System.currentTimeMillis() > expiresAt) return null
    return AuthSession(
      accessToken = token,
      tokenType = this[Keys.TOKEN_TYPE] ?: "bearer",
      scope = this[Keys.SCOPE] ?: "",
      expiresAtMs = expiresAt,
      user =
        GitHubUser(
          id = id,
          login = login,
          name = this[Keys.USER_NAME]?.takeIf { it.isNotBlank() },
          avatarUrl = this[Keys.USER_AVATAR_URL] ?: "",
          htmlUrl = this[Keys.USER_HTML_URL] ?: "https://github.com/$login",
          email = this[Keys.USER_EMAIL]?.takeIf { it.isNotBlank() },
        ),
    )
  }
}
