package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.util.Base64
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class SpotifyRepository(context: Context) {
  private val pkceHelper = SpotifyPkceHelper(context.applicationContext)

  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val okHttp =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .addInterceptor(
        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
      )
      .build()

  private val authApi: SpotifyAuthApi =
    Retrofit.Builder()
      .baseUrl("https://accounts.spotify.com/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(SpotifyAuthApi::class.java)

  private val webApi: SpotifyWebApi =
    Retrofit.Builder()
      .baseUrl("https://api.spotify.com/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(SpotifyWebApi::class.java)

  private val lrcLibApi: LrcLibApi =
    Retrofit.Builder()
      .baseUrl("https://lrclib.net/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(LrcLibApi::class.java)

  private var cachedAppToken: String? = null
  private var cachedAppTokenExpiresAt: Long = 0L

  private fun resolveEffectiveClientId(): String? {
    val fromBuild = BuildConfig.SPOTIFY_CLIENT_ID.trim()
    if (fromBuild.isNotBlank() && fromBuild != "MY_SPOTIFY_CLIENT_ID") return fromBuild
    return pkceHelper.getCustomClientId()
  }

  fun isClientIdConfigured(): Boolean = resolveEffectiveClientId() != null

  fun setCustomClientId(clientId: String) {
    pkceHelper.saveCustomClientId(clientId)
  }

  fun isClientCredentialsConfigured(): Boolean {
    val buildId = BuildConfig.SPOTIFY_CLIENT_ID.trim()
    val secret = BuildConfig.SPOTIFY_CLIENT_SECRET.trim()
    return buildId.isNotBlank() &&
      buildId != "MY_SPOTIFY_CLIENT_ID" &&
      secret.isNotBlank() &&
      secret != "MY_SPOTIFY_CLIENT_SECRET"
  }

  fun isUserSignedIn(): Boolean = pkceHelper.hasUserSession()

  fun getUserDisplayName(): String? = pkceHelper.getUserDisplayName()

  fun isValidCallbackState(state: String?): Boolean = pkceHelper.isValidCallbackState(state)

  fun buildSignInIntent(): Intent? {
    val clientId = resolveEffectiveClientId() ?: return null
    return pkceHelper.createAuthorizeIntent(clientId)
  }

  fun signOut() {
    pkceHelper.clearSession()
  }

  suspend fun handleAuthCallback(code: String): Result<SpotifyUserProfile> =
    withContext(Dispatchers.IO) {
      runCatching {
        val clientId =
          resolveEffectiveClientId()
            ?: throw IllegalStateException("Client ID Spotify belum dikonfigurasi.")
        val verifier =
          pkceHelper.getStoredVerifier()
            ?: throw IllegalStateException("Sesi PKCE tidak ditemukan. Silakan coba login lagi.")
        val token =
          authApi.exchangeAuthorizationCode(
            clientId = clientId,
            code = code,
            redirectUri = SpotifyPkceHelper.REDIRECT_URI,
            codeVerifier = verifier,
          )
        pkceHelper.saveUserTokens(token.accessToken, token.refreshToken, token.expiresIn)
        val profile = webApi.getCurrentUser("Bearer ${token.accessToken}")
        profile.displayName?.let { pkceHelper.saveUserDisplayName(it) }
        profile
      }
    }

  private suspend fun resolveValidToken(requireUserToken: Boolean): String {
    val validUserToken = pkceHelper.getUserAccessToken()
    if (!validUserToken.isNullOrBlank()) return validUserToken

    val refreshToken = pkceHelper.getRefreshToken()
    val clientId = resolveEffectiveClientId()
    if (!refreshToken.isNullOrBlank() && clientId != null) {
      try {
        val refreshed =
          authApi.refreshPkceToken(
            clientId = clientId,
            refreshToken = refreshToken,
          )
        pkceHelper.saveUserTokens(refreshed.accessToken, refreshed.refreshToken, refreshed.expiresIn)
        return refreshed.accessToken
      } catch (_: Exception) {
        if (requireUserToken) pkceHelper.clearSession()
      }
    }

    if (requireUserToken) {
      throw IllegalStateException("Hubungkan akun Spotify terlebih dahulu untuk memuat lagu Anda.")
    }

    if (cachedAppToken != null && System.currentTimeMillis() < cachedAppTokenExpiresAt) {
      return cachedAppToken!!
    }

    if (!isClientCredentialsConfigured()) {
      throw IllegalStateException(
        "SPOTIFY_CLIENT_ID / SPOTIFY_CLIENT_SECRET belum dikonfigurasi di panel Secrets AI Studio."
      )
    }

    val rawPair = "${BuildConfig.SPOTIFY_CLIENT_ID}:${BuildConfig.SPOTIFY_CLIENT_SECRET}"
    val basic = "Basic " + Base64.encodeToString(rawPair.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    val tokenResp = authApi.getClientCredentialsToken(basic)
    cachedAppToken = tokenResp.accessToken
    cachedAppTokenExpiresAt = System.currentTimeMillis() + (tokenResp.expiresIn - 30L) * 1000L
    return tokenResp.accessToken
  }

  suspend fun searchTracks(query: String): Result<List<SpotifyTrackUi>> =
    searchTracksPaged(query, region = CatalogRegion.ALL_WORLD, offset = 0).map { it.tracks }

  suspend fun searchTracksPaged(
    query: String,
    region: CatalogRegion = CatalogRegion.ALL_WORLD,
    offset: Int = 0,
  ): Result<SpotifyPagedResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val defaultQuery =
          when (region) {
            CatalogRegion.INDONESIA -> "Pop Indonesia"
            CatalogRegion.INTERNATIONAL -> "Global Hits"
            CatalogRegion.ALL_WORLD -> "Pop"
          }
        val cleanQuery = query.trim().ifBlank { defaultQuery }
        val market =
          when (region) {
            CatalogRegion.INDONESIA -> "ID"
            CatalogRegion.INTERNATIONAL -> "US"
            CatalogRegion.ALL_WORLD -> null
          }
        val token = resolveValidToken(requireUserToken = false)
        val resp =
          webApi.searchTracks(
            bearerAuth = "Bearer $token",
            query = cleanQuery,
            type = "track,artist",
            market = market,
            limit = 50,
            offset = offset,
          )
        val page = resp.tracks
        val items = page?.items?.map { it.toUi() } ?: emptyList()
        val apiArtists = resp.artists?.items?.map { it.toUi() } ?: emptyList()
        val artistItems =
          (apiArtists + IndonesianArtists.matchingSpotifyArtists(cleanQuery, region))
            .distinctBy { it.name.lowercase().removePrefix(".") }
            .take(40)
        val total = page?.total ?: items.size
        val totalArtists = resp.artists?.total ?: artistItems.size
        val nextOffset = offset + items.size
        val hasMore = (page?.next != null || nextOffset < total) && items.isNotEmpty()
        SpotifyPagedResult(
          tracks = items,
          artists = artistItems,
          totalMatches = maxOf(total, items.size),
          totalArtistMatches = maxOf(totalArtists, artistItems.size),
          hasMore = hasMore,
          nextOffset = nextOffset,
        )
      }
    }

  suspend fun getUserSavedTracks(): Result<List<SpotifyTrackUi>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val token = resolveValidToken(requireUserToken = true)
        val saved = webApi.getSavedTracks("Bearer $token")
        val items = saved.items.mapNotNull { it.track?.toUi() }
        if (items.isNotEmpty()) items
        else webApi.getTopTracks("Bearer $token").items.map { it.toUi() }
      }
    }

  suspend fun fetchLyrics(
    title: String,
    artist: String,
    album: String,
    durationMs: Long,
  ): String =
    withContext(Dispatchers.IO) {
      try {
        val resp =
          lrcLibApi.getLyrics(
            trackName = title,
            artistName = artist.substringBefore(",").trim(),
            albumName = album,
            durationSeconds = maxOf(1, (durationMs / 1000L).toInt()),
          )
        resp.syncedLyrics?.takeIf { it.isNotBlank() }
          ?: resp.plainLyrics?.takeIf { it.isNotBlank() }
          ?: ""
      } catch (_: Exception) {
        ""
      }
    }
}
