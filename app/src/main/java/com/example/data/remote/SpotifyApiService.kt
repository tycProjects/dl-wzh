package com.example.data.remote

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface SpotifyAuthApi {
  @FormUrlEncoded
  @POST("api/token")
  suspend fun getClientCredentialsToken(
    @Header("Authorization") basicAuthHeader: String,
    @Field("grant_type") grantType: String = "client_credentials",
  ): SpotifyTokenResponse

  @FormUrlEncoded
  @POST("api/token")
  suspend fun exchangeAuthorizationCode(
    @Field("client_id") clientId: String,
    @Field("grant_type") grantType: String = "authorization_code",
    @Field("code") code: String,
    @Field("redirect_uri") redirectUri: String,
    @Field("code_verifier") codeVerifier: String,
  ): SpotifyTokenResponse

  @FormUrlEncoded
  @POST("api/token")
  suspend fun refreshPkceToken(
    @Field("client_id") clientId: String,
    @Field("grant_type") grantType: String = "refresh_token",
    @Field("refresh_token") refreshToken: String,
  ): SpotifyTokenResponse
}

interface SpotifyWebApi {
  @GET("v1/search")
  suspend fun searchTracks(
    @Header("Authorization") bearerAuth: String,
    @Query("q") query: String,
    @Query("type") type: String = "track,artist",
    @Query("market") market: String? = null,
    @Query("limit") limit: Int = 50,
    @Query("offset") offset: Int = 0,
  ): SpotifySearchResponse

  @GET("v1/me")
  suspend fun getCurrentUser(
    @Header("Authorization") bearerAuth: String,
  ): SpotifyUserProfile

  @GET("v1/me/tracks")
  suspend fun getSavedTracks(
    @Header("Authorization") bearerAuth: String,
    @Query("limit") limit: Int = 25,
  ): SpotifySavedTracksResponse

  @GET("v1/me/top/tracks")
  suspend fun getTopTracks(
    @Header("Authorization") bearerAuth: String,
    @Query("limit") limit: Int = 25,
    @Query("time_range") timeRange: String = "short_term",
  ): SpotifyTopTracksResponse
}

interface LrcLibApi {
  @GET("api/get")
  suspend fun getLyrics(
    @Query("track_name") trackName: String,
    @Query("artist_name") artistName: String,
    @Query("album_name") albumName: String,
    @Query("duration") durationSeconds: Int,
  ): LrcLibResponse

  @GET("api/search")
  suspend fun searchLyrics(
    @Query("q") query: String,
  ): List<LrcLibSearchItem>
}
