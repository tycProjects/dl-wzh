package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AudiusDiscoveryResponse(
  @Json(name = "data") val data: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AudiusTracksResponse(
  @Json(name = "data") val data: List<AudiusTrackDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AudiusUsersResponse(
  @Json(name = "data") val data: List<AudiusUserDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AudiusTrackDto(
  @Json(name = "id") val id: String = "",
  @Json(name = "title") val title: String? = null,
  @Json(name = "duration") val durationSeconds: Int? = null,
  @Json(name = "genre") val genre: String? = null,
  @Json(name = "is_streamable") val isStreamable: Boolean? = null,
  @Json(name = "user") val user: AudiusUserDto? = null,
  @Json(name = "artwork") val artwork: AudiusArtworkDto? = null,
)

@JsonClass(generateAdapter = true)
data class AudiusUserDto(
  @Json(name = "id") val id: String? = null,
  @Json(name = "name") val name: String? = null,
  @Json(name = "handle") val handle: String? = null,
  @Json(name = "follower_count") val followerCount: Int? = null,
  @Json(name = "track_count") val trackCount: Int? = null,
  @Json(name = "profile_picture") val profilePicture: AudiusArtworkDto? = null,
)

@JsonClass(generateAdapter = true)
data class AudiusArtworkDto(
  @Json(name = "150x150") val small: String? = null,
  @Json(name = "480x480") val medium: String? = null,
  @Json(name = "1000x1000") val large: String? = null,
)

data class OnlineTrackUi(
  val externalKey: String,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val durationMs: Long,
  val coverUrl: String?,
  val previewUrl: String?,
  val sourceLabel: String,
  val isFullLength: Boolean = true,
)

data class OnlineArtistUi(
  val id: String,
  val name: String,
  val handle: String,
  val followerCount: Int,
  val trackCount: Int,
  val avatarUrl: String?,
)

data class OnlinePagedResult(
  val tracks: List<OnlineTrackUi>,
  val artists: List<OnlineArtistUi> = emptyList(),
  val hasMore: Boolean,
  val nextOffset: Int,
)
