package com.example.core.config

import com.example.BuildConfig

object AppConfig {
  const val OAUTH_REDIRECT_URI = "zipexplorer://oauth/callback"
  const val GITHUB_AUTHORIZE_URL = "https://github.com/login/oauth/authorize"
  const val GITHUB_API_BASE_URL = "https://api.github.com/"
  const val GITHUB_SCOPES = "repo read:user"

  val githubClientId: String
    get() = BuildConfig.GITHUB_CLIENT_ID.trim()

  val oauthBackendBaseUrl: String
    get() {
      val raw = BuildConfig.OAUTH_BACKEND_URL.trim()
      return if (raw.endsWith("/")) raw else "$raw/"
    }

  fun isOAuthConfigured(): Boolean {
    val clientId = githubClientId
    val backend = BuildConfig.OAUTH_BACKEND_URL.trim()
    val hasValidClientId =
      clientId.isNotBlank() &&
        !clientId.startsWith("YOUR_") &&
        clientId != "MY_GITHUB_CLIENT_ID"
    val hasValidBackend =
      backend.startsWith("https://") &&
        !backend.contains("your-oauth-backend.example.com")
    return hasValidClientId && hasValidBackend
  }

  private val validRepoNameRegex = Regex("^[A-Za-z0-9._-]{1,100}\$")

  fun validateRepositoryName(name: String): String? {
    val trimmed = name.trim()
    return when {
      trimmed.isEmpty() -> "Repository name is required."
      trimmed == "." || trimmed == ".." -> "Repository name cannot be '.' or '..'."
      trimmed.endsWith(".git") -> "Repository name cannot end with '.git'."
      !validRepoNameRegex.matches(trimmed) ->
        "Use only letters, numbers, hyphens (-), underscores (_), and periods (.)."
      else -> null
    }
  }
}
