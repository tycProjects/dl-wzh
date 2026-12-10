package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class CatalogRegion {
  ALL_WORLD,
  INDONESIA,
  INTERNATIONAL,
}

@JsonClass(generateAdapter = true)
data class SpotifyTokenResponse(
  @Json(name = "access_token") val accessToken: String,
  @Json(name = "token_type") val tokenType: String,
  @Json(name = "expires_in") val expiresIn: Long,
  @Json(name = "refresh_token") val refreshToken: String? = null,
)

@JsonClass(generateAdapter = true)
data class SpotifySearchResponse(
  @Json(name = "tracks") val tracks: SpotifyTracksPage? = null,
  @Json(name = "artists") val artists: SpotifyArtistsPage? = null,
)

@JsonClass(generateAdapter = true)
data class SpotifyTracksPage(
  @Json(name = "items") val items: List<SpotifyTrack> = emptyList(),
  @Json(name = "total") val total: Int = 0,
  @Json(name = "offset") val offset: Int = 0,
  @Json(name = "limit") val limit: Int = 50,
  @Json(name = "next") val next: String? = null,
)

@JsonClass(generateAdapter = true)
data class SpotifyArtistsPage(
  @Json(name = "items") val items: List<SpotifyArtist> = emptyList(),
  @Json(name = "total") val total: Int = 0,
  @Json(name = "offset") val offset: Int = 0,
  @Json(name = "limit") val limit: Int = 20,
)

@JsonClass(generateAdapter = true)
data class SpotifySavedTracksResponse(
  @Json(name = "items") val items: List<SpotifySavedTrackItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SpotifySavedTrackItem(
  @Json(name = "track") val track: SpotifyTrack? = null
)

@JsonClass(generateAdapter = true)
data class SpotifyTopTracksResponse(
  @Json(name = "items") val items: List<SpotifyTrack> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SpotifyTrack(
  @Json(name = "id") val id: String,
  @Json(name = "name") val name: String,
  @Json(name = "artists") val artists: List<SpotifyArtist> = emptyList(),
  @Json(name = "album") val album: SpotifyAlbum? = null,
  @Json(name = "duration_ms") val durationMs: Long = 0L,
  @Json(name = "preview_url") val previewUrl: String? = null,
  @Json(name = "external_urls") val externalUrls: SpotifyExternalUrls? = null,
)

@JsonClass(generateAdapter = true)
data class SpotifyFollowers(
  @Json(name = "total") val total: Int = 0,
)

@JsonClass(generateAdapter = true)
data class SpotifyArtist(
  @Json(name = "id") val id: String = "",
  @Json(name = "name") val name: String = "",
  @Json(name = "genres") val genres: List<String> = emptyList(),
  @Json(name = "images") val images: List<SpotifyImage> = emptyList(),
  @Json(name = "followers") val followers: SpotifyFollowers? = null,
  @Json(name = "external_urls") val externalUrls: SpotifyExternalUrls? = null,
)

@JsonClass(generateAdapter = true)
data class SpotifyAlbum(
  @Json(name = "id") val id: String = "",
  @Json(name = "name") val name: String = "",
  @Json(name = "images") val images: List<SpotifyImage> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SpotifyImage(
  @Json(name = "url") val url: String = "",
  @Json(name = "width") val width: Int? = null,
  @Json(name = "height") val height: Int? = null,
)

@JsonClass(generateAdapter = true)
data class SpotifyExternalUrls(
  @Json(name = "spotify") val spotify: String? = null
)

@JsonClass(generateAdapter = true)
data class SpotifyUserProfile(
  @Json(name = "id") val id: String,
  @Json(name = "display_name") val displayName: String? = null,
)

@JsonClass(generateAdapter = true)
data class LrcLibResponse(
  @Json(name = "syncedLyrics") val syncedLyrics: String? = null,
  @Json(name = "plainLyrics") val plainLyrics: String? = null,
)

@JsonClass(generateAdapter = true)
data class LrcLibSearchItem(
  @Json(name = "id") val id: Long = 0L,
  @Json(name = "trackName") val trackName: String? = null,
  @Json(name = "artistName") val artistName: String? = null,
  @Json(name = "albumName") val albumName: String? = null,
  @Json(name = "duration") val durationSeconds: Double? = null,
  @Json(name = "instrumental") val instrumental: Boolean? = null,
  @Json(name = "syncedLyrics") val syncedLyrics: String? = null,
  @Json(name = "plainLyrics") val plainLyrics: String? = null,
)

data class SpotifyTrackUi(
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val coverUrl: String?,
  val previewUrl: String?,
  val spotifyUrl: String?,
  val lyrics: String? = null,
  val fullAudioUrl: String? = null,
  val isPreviewOnly: Boolean = false,
  val catalogDurationMs: Long = durationMs,
)

data class SpotifyArtistUi(
  val id: String,
  val name: String,
  val genre: String,
  val followersCount: Int,
  val imageUrl: String?,
  val spotifyUrl: String?,
)

data class SpotifyPagedResult(
  val tracks: List<SpotifyTrackUi>,
  val artists: List<SpotifyArtistUi> = emptyList(),
  val totalMatches: Int,
  val totalArtistMatches: Int = 0,
  val hasMore: Boolean,
  val nextOffset: Int,
)

fun SpotifyTrack.toUi(): SpotifyTrackUi =
  SpotifyTrackUi(
    id = id,
    title = name,
    artist = artists.joinToString(", ") { it.name }.ifBlank { "Artis Spotify" },
    album = album?.name?.ifBlank { "Single" } ?: "Single",
    durationMs = durationMs,
    coverUrl = album?.images?.firstOrNull()?.url,
    previewUrl = null,
    spotifyUrl = externalUrls?.spotify ?: "https://open.spotify.com/track/$id",
  )

fun SpotifyArtist.toUi(): SpotifyArtistUi =
  SpotifyArtistUi(
    id = id,
    name = name,
    genre = genres.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: "Artist",
    followersCount = followers?.total ?: 0,
    imageUrl = images.firstOrNull()?.url,
    spotifyUrl = externalUrls?.spotify ?: "https://open.spotify.com/artist/$id",
  )
