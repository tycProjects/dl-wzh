package com.example.data.remote

import retrofit2.http.GET
import retrofit2.http.Url

interface AudiusCatalogApi {
  @GET
  suspend fun getDiscoveryNodes(@Url url: String = "https://api.audius.co"): AudiusDiscoveryResponse

  @GET
  suspend fun searchTracks(@Url url: String): AudiusTracksResponse

  @GET
  suspend fun trendingTracks(@Url url: String): AudiusTracksResponse

  @GET
  suspend fun searchUsers(@Url url: String): AudiusUsersResponse
}
