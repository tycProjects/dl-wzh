package com.example.data.repository

import android.net.Uri
import com.example.core.config.AppConfig
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.TokenStorage
import com.example.data.remote.AppErrorException
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubErrorMapper
import com.example.data.remote.OAuthBackendService
import com.example.data.remote.OAuthExchangeRequestDto
import com.example.data.remote.OAuthRevokeRequestDto
import com.example.domain.model.AppError
import com.example.domain.model.AuthSession
import com.example.domain.model.GitHubUser
import com.example.domain.repository.AuthRepository
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class AuthRepositoryImpl
@Inject
constructor(
  private val tokenStorage: TokenStorage,
  private val cryptoManager: KeystoreCryptoManager,
  private val gitHubApi: GitHubApiService,
  private val oAuthBackend: OAuthBackendService,
) : AuthRepository {

  override val sessionFlow: Flow<AuthSession?> = tokenStorage.sessionFlow

  override suspend fun getCurrentSession(): AuthSession? = tokenStorage.getCurrentSession()

  override suspend fun validateActiveSession(): Result<AuthSession?> {
    val existing = tokenStorage.getCurrentSession() ?: return Result.success(null)
    return runCatching {
        val remoteUser = gitHubApi.getAuthenticatedUser()
        val refreshed =
          existing.copy(
            user =
              GitHubUser(
                id = remoteUser.id,
                login = remoteUser.login,
                name = remoteUser.name,
                avatarUrl = remoteUser.avatarUrl,
                htmlUrl = remoteUser.htmlUrl,
                email = remoteUser.email,
              )
          )
        tokenStorage.saveSession(refreshed)
        refreshed
      }
      .recoverCatching { throwable ->
        val mapped = GitHubErrorMapper.map(throwable)
        if (mapped is AppError.Unauthorized) {
          tokenStorage.clearSession()
          null
        } else {
          // Preserve offline/transient error or cached session only when network fails
          throw AppErrorException(mapped)
        }
      }
  }

  override suspend fun prepareOAuthAuthorizeUrl(): Result<Uri> {
    if (!AppConfig.isOAuthConfigured()) {
      return Result.failure(
        AppErrorException(
          AppError.BackendError(
            "GitHub OAuth is not configured. Set GITHUB_CLIENT_ID and OAUTH_BACKEND_URL in Secrets / .env."
          )
        )
      )
    }

    return runCatching {
      val state = cryptoManager.generateSecureRandomHex(24)
      val codeVerifier = cryptoManager.generateSecureRandomHex(32)
      val codeChallenge = computeS256CodeChallenge(codeVerifier)

      tokenStorage.savePendingOAuthAttempt(state = state, codeVerifier = codeVerifier)

      Uri.parse(AppConfig.GITHUB_AUTHORIZE_URL)
        .buildUpon()
        .appendQueryParameter("client_id", AppConfig.githubClientId)
        .appendQueryParameter("redirect_uri", AppConfig.OAUTH_REDIRECT_URI)
        .appendQueryParameter("scope", AppConfig.GITHUB_SCOPES)
        .appendQueryParameter("state", state)
        .appendQueryParameter("code_challenge", codeChallenge)
        .appendQueryParameter("code_challenge_method", "S256")
        .appendQueryParameter("allow_signup", "true")
        .build()
    }
  }

  override suspend fun handleOAuthCallback(callbackUri: Uri): Result<AuthSession> {
    val errorParam = callbackUri.getQueryParameter("error")
    if (!errorParam.isNullOrBlank()) {
      val desc = callbackUri.getQueryParameter("error_description") ?: errorParam
      return Result.failure(AppErrorException(AppError.Unauthorized("GitHub authorization canceled: $desc")))
    }

    val code = callbackUri.getQueryParameter("code")
    val returnedState = callbackUri.getQueryParameter("state")
    if (code.isNullOrBlank() || returnedState.isNullOrBlank()) {
      return Result.failure(
        AppErrorException(AppError.Unauthorized("Invalid OAuth callback parameters."))
      )
    }

    val pending = tokenStorage.consumePendingOAuthAttempt()
    if (pending == null || !constantTimeEquals(pending.first, returnedState)) {
      return Result.failure(
        AppErrorException(
          AppError.Unauthorized("OAuth state validation failed (CSRF protection). Please try signing in again.")
        )
      )
    }

    val codeVerifier = pending.second

    return runCatching {
        val exchangeResponse =
          oAuthBackend.exchangeAuthorizationCode(
            OAuthExchangeRequestDto(
              code = code,
              state = returnedState,
              codeVerifier = codeVerifier,
              redirectUri = AppConfig.OAUTH_REDIRECT_URI,
            )
          )

        val expiresAtMs =
          exchangeResponse.expiresIn?.let { System.currentTimeMillis() + it * 1000L } ?: 0L

        val initialUser =
          exchangeResponse.user?.let {
            GitHubUser(
              id = it.id,
              login = it.login,
              name = it.name,
              avatarUrl = it.avatarUrl,
              htmlUrl = it.htmlUrl,
              email = it.email,
            )
          }

        // Save temporary session so GitHubAuthInterceptor can call GET /user if backend didn't bundle user
        val tempUser =
          initialUser
            ?: GitHubUser(id = 0L, login = "", name = null, avatarUrl = "", htmlUrl = "")
        tokenStorage.saveSession(
          AuthSession(
            accessToken = exchangeResponse.accessToken,
            tokenType = exchangeResponse.tokenType,
            scope = exchangeResponse.scope,
            expiresAtMs = expiresAtMs,
            user = tempUser,
          )
        )

        val verifiedUserDto = gitHubApi.getAuthenticatedUser()
        val verifiedSession =
          AuthSession(
            accessToken = exchangeResponse.accessToken,
            tokenType = exchangeResponse.tokenType,
            scope = exchangeResponse.scope,
            expiresAtMs = expiresAtMs,
            user =
              GitHubUser(
                id = verifiedUserDto.id,
                login = verifiedUserDto.login,
                name = verifiedUserDto.name,
                avatarUrl = verifiedUserDto.avatarUrl,
                htmlUrl = verifiedUserDto.htmlUrl,
                email = verifiedUserDto.email,
              ),
          )
        tokenStorage.saveSession(verifiedSession)
        verifiedSession
      }
      .recoverCatching { throwable ->
        tokenStorage.clearSession()
        throw AppErrorException(GitHubErrorMapper.map(throwable))
      }
  }

  override suspend fun signOut(): Result<Unit> {
    return runCatching {
      val token = tokenStorage.getAccessToken()
      if (!token.isNullOrBlank() && AppConfig.isOAuthConfigured()) {
        runCatching { oAuthBackend.revokeToken(OAuthRevokeRequestDto(token)) }
      }
      tokenStorage.clearSession()
    }
  }

  override suspend fun prepareAccountSwitch(): Result<Uri> {
    val token = tokenStorage.getAccessToken()
    if (!token.isNullOrBlank() && AppConfig.isOAuthConfigured()) {
      runCatching { oAuthBackend.revokeToken(OAuthRevokeRequestDto(token)) }
    }
    tokenStorage.clearSession()
    return prepareOAuthAuthorizeUrl()
  }

  private fun computeS256CodeChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
    return android.util.Base64.encodeToString(
      digest,
      android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
    )
  }

  private fun constantTimeEquals(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var result = 0
    for (i in a.indices) {
      result = result or (a[i].code xor b[i].code)
    }
    return result == 0
  }
}
