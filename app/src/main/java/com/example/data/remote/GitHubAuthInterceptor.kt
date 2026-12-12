package com.example.data.remote

import com.example.core.security.TokenStorage
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

@Singleton
class GitHubAuthInterceptor
@Inject
constructor(
  private val tokenStorage: TokenStorage,
) : Interceptor {

  override fun intercept(chain: Interceptor.Chain): Response {
    val original = chain.request()
    val token = runBlocking { tokenStorage.getAccessToken() }

    val builder =
      original
        .newBuilder()
        .header("Accept", "application/vnd.github+json")
        .header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "ZipExplorer-Android/1.0")

    if (!token.isNullOrBlank()) {
      builder.header("Authorization", "Bearer $token")
    }

    return chain.proceed(builder.build())
  }
}
