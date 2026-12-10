package com.example.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface AudiusApi {
  @GET("v1/tracks/trending")
  suspend fun getTrendingTracks(
    @Query("app_name") appName: String = "Alun",
    @Query("genre") genre: String? = null,
    @Query("time") time: String? = "week",
    @Query("offset") offset: Int = 0,
    @Query("limit") limit: Int = 40,
  ): AudiusTracksResponse

  @GET("v1/tracks/search")
  suspend fun searchTracks(
    @Query("query") query: String,
    @Query("app_name") appName: String = "Alun",
    @Query("offset") offset: Int = 0,
    @Query("limit") limit: Int = 40,
  ): AudiusTracksResponse

  @GET("v1/users/search")
  suspend fun searchUsers(
    @Query("query") query: String,
    @Query("app_name") appName: String = "Alun",
    @Query("limit") limit: Int = 20,
  ): AudiusUsersResponse

  @GET("v1/tracks/{trackId}")
  suspend fun getTrackById(
    @Path("trackId") trackId: String,
    @Query("app_name") appName: String = "Alun",
  ): AudiusSingleTrackResponse
}

interface RadioBrowserApi {
  @GET("json/stations/search")
  suspend fun searchStations(
    @Query("countrycode") countryCode: String? = null,
    @Query("tag") tag: String? = null,
    @Query("order") order: String = "clickcount",
    @Query("reverse") reverse: Boolean = true,
    @Query("hidebroken") hideBroken: Boolean = true,
    @Query("limit") limit: Int = 25,
  ): List<RadioStationDto>
}

interface ItunesSearchApi {
  @GET("search")
  suspend fun search(
    @Query("term") term: String,
    @Query("country") country: String = "id",
    @Query("media") media: String = "music",
    @Query("entity") entity: String = "song",
    @Query("attribute") attribute: String? = null,
    @Query("limit") limit: Int = 35,
    @Query("offset") offset: Int = 0,
  ): ItunesSearchResponse

  @GET("lookup")
  suspend fun lookup(
    @Query("id") id: Long,
    @Query("entity") entity: String = "song",
    @Query("country") country: String = "us",
    @Query("limit") limit: Int = 40,
  ): ItunesSearchResponse
}

interface DeezerSearchApi {
  @GET("search")
  suspend fun search(
    @Query("q") query: String,
    @Query("index") index: Int = 0,
    @Query("limit") limit: Int = 35,
  ): DeezerSearchResponse
}
