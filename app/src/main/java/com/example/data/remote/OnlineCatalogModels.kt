package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AudiusArtworkDto(
  @Json(name = "150x150") val small: String? = null,
  @Json(name = "480x480") val medium: String? = null,
  @Json(name = "1000x1000") val large: String? = null,
) {
  fun bestUrl(): String? =
    listOfNotNull(large, medium, small)
      .firstOrNull { CloudNetworkGuard.isSafeHttpUrl(it) }
}

@JsonClass(generateAdapter = true)
data class AudiusUserDto(
  @Json(name = "id") val id: String = "",
  @Json(name = "name") val name: String? = null,
  @Json(name = "handle") val handle: String? = null,
  @Json(name = "follower_count") val followerCount: Int? = null,
  @Json(name = "track_count") val trackCount: Int? = null,
  @Json(name = "profile_picture") val profilePicture: AudiusArtworkDto? = null,
)

@JsonClass(generateAdapter = true)
data class AudiusTrackDto(
  @Json(name = "id") val id: String = "",
  @Json(name = "title") val title: String? = null,
  @Json(name = "genre") val genre: String? = null,
  @Json(name = "mood") val mood: String? = null,
  @Json(name = "duration") val durationSeconds: Double? = null,
  @Json(name = "is_streamable") val isStreamable: Boolean? = true,
  @Json(name = "play_count") val playCount: Long? = null,
  @Json(name = "artwork") val artwork: AudiusArtworkDto? = null,
  @Json(name = "user") val user: AudiusUserDto? = null,
)

@JsonClass(generateAdapter = true)
data class AudiusTracksResponse(
  @Json(name = "data") val data: List<AudiusTrackDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AudiusSingleTrackResponse(
  @Json(name = "data") val data: AudiusTrackDto? = null,
)

@JsonClass(generateAdapter = true)
data class AudiusUsersResponse(
  @Json(name = "data") val data: List<AudiusUserDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RadioStationDto(
  @Json(name = "stationuuid") val stationUuid: String = "",
  @Json(name = "name") val name: String = "",
  @Json(name = "url_resolved") val urlResolved: String? = null,
  @Json(name = "url") val url: String? = null,
  @Json(name = "favicon") val favicon: String? = null,
  @Json(name = "tags") val tags: String? = null,
  @Json(name = "country") val country: String? = null,
  @Json(name = "bitrate") val bitrate: Int? = null,
)

data class RadioStationUi(
  val id: String,
  val name: String,
  val streamUrl: String,
  val genre: String,
  val country: String,
  val artworkUrl: String? = null,
  val bitrateKbps: Int = 128,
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
  val fullAudioUrl: String? = null,
  val catalogDurationMs: Long = durationMs,
  val lyrics: String? = null,
  val itunesArtistId: Long? = null,
  val countryCode: String = "US",
)

data class OnlineArtistUi(
  val id: String,
  val name: String,
  val handle: String,
  val followerCount: Int,
  val trackCount: Int,
  val avatarUrl: String?,
  val itunesArtistId: Long? = null,
)

data class OnlinePagedResult(
  val tracks: List<OnlineTrackUi>,
  val artists: List<OnlineArtistUi> = emptyList(),
  val hasMore: Boolean,
  val nextOffset: Int,
)

@JsonClass(generateAdapter = true)
data class ItunesSearchResponse(
  @Json(name = "resultCount") val resultCount: Int = 0,
  @Json(name = "results") val results: List<ItunesResultDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ItunesResultDto(
  @Json(name = "wrapperType") val wrapperType: String? = null,
  @Json(name = "kind") val kind: String? = null,
  @Json(name = "artistId") val artistId: Long? = null,
  @Json(name = "collectionId") val collectionId: Long? = null,
  @Json(name = "trackId") val trackId: Long? = null,
  @Json(name = "artistName") val artistName: String? = null,
  @Json(name = "collectionName") val collectionName: String? = null,
  @Json(name = "trackName") val trackName: String? = null,
  @Json(name = "primaryGenreName") val primaryGenreName: String? = null,
  @Json(name = "artworkUrl100") val artworkUrl100: String? = null,
  @Json(name = "artworkUrl60") val artworkUrl60: String? = null,
  @Json(name = "previewUrl") val previewUrl: String? = null,
  @Json(name = "trackTimeMillis") val trackTimeMillis: Long? = null,
  @Json(name = "trackCount") val trackCount: Int? = null,
  @Json(name = "releaseDate") val releaseDate: String? = null,
) {
  fun upscaleArtwork600(): String? {
    val raw = artworkUrl100?.takeIf { it.isNotBlank() } ?: artworkUrl60?.takeIf { it.isNotBlank() } ?: return null
    val upgraded =
      raw
        .replace("100x100bb", "600x600bb")
        .replace("100x100-", "600x600-")
        .replace("60x60bb", "600x600bb")
        .replace("60x60-", "600x600-")
        .replace("http://", "https://")
    return upgraded.takeIf { CloudNetworkGuard.isSafeHttpUrl(it) }
  }
}

@JsonClass(generateAdapter = true)
data class DeezerArtistDto(
  @Json(name = "id") val id: Long? = null,
  @Json(name = "name") val name: String? = null,
  @Json(name = "picture_big") val pictureBig: String? = null,
  @Json(name = "picture_medium") val pictureMedium: String? = null,
)

@JsonClass(generateAdapter = true)
data class DeezerAlbumDto(
  @Json(name = "id") val id: Long? = null,
  @Json(name = "title") val title: String? = null,
  @Json(name = "cover_xl") val coverXl: String? = null,
  @Json(name = "cover_big") val coverBig: String? = null,
  @Json(name = "cover_medium") val coverMedium: String? = null,
)

@JsonClass(generateAdapter = true)
data class DeezerTrackDto(
  @Json(name = "id") val id: Long? = null,
  @Json(name = "title") val title: String? = null,
  @Json(name = "duration") val durationSeconds: Long? = null,
  @Json(name = "preview") val preview: String? = null,
  @Json(name = "artist") val artist: DeezerArtistDto? = null,
  @Json(name = "album") val album: DeezerAlbumDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeezerSearchResponse(
  @Json(name = "data") val data: List<DeezerTrackDto> = emptyList(),
  @Json(name = "total") val total: Int = 0,
  @Json(name = "next") val next: String? = null,
)

enum class ItunesMarket(val code: String, val labelId: String, val labelEn: String) {
  INDONESIA("id", "ID • Indonesia", "ID • Indonesia"),
  UNITED_STATES("us", "US • Global / US", "US • Global / US"),
  SOUTH_KOREA("kr", "KR • Korea", "KR • Korea"),
  JAPAN("jp", "JP • Jepang", "JP • Japan"),
  UNITED_KINGDOM("gb", "GB • Inggris", "GB • UK"),
}

enum class ItunesSearchFilter(val attributeParam: String?, val labelId: String, val labelEn: String) {
  ALL(null, "Semua", "All"),
  SONG("songTerm", "Judul Lagu", "Song Title"),
  ARTIST("artistTerm", "Artis", "Artist"),
  ALBUM("albumTerm", "Album", "Album"),
}

data class CatalogShelfSpec(
  val id: String,
  val title: String,
  val subtitle: String,
  val query: String,
  val countryCode: String,
  val limit: Int = 35,
)

data class CatalogShelfUi(
  val id: String,
  val title: String,
  val subtitle: String,
  val query: String,
  val countryCode: String,
  val tracks: List<OnlineTrackUi>,
  val nextOffset: Int,
  val hasMore: Boolean,
  val isLoadingMore: Boolean = false,
)

data class AlbumBriefUi(
  val id: String,
  val title: String,
  val artistName: String,
  val coverUrl: String?,
  val releaseYear: String,
  val genre: String,
  val trackCount: Int,
)

data class ArtistDetailUi(
  val artistName: String,
  val artistId: Long? = null,
  val genre: String = "Music",
  val avatarUrl: String? = null,
  val popularTracks: List<OnlineTrackUi> = emptyList(),
  val albums: List<AlbumBriefUi> = emptyList(),
  val relatedArtists: List<OnlineArtistUi> = emptyList(),
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
)

@JsonClass(generateAdapter = true)
data class CustomSongJsonDto(
  @Json(name = "id") val id: String = "",
  @Json(name = "title") val title: String = "",
  @Json(name = "artist") val artist: String = "",
  @Json(name = "album") val album: String? = null,
  @Json(name = "genre") val genre: String? = null,
  @Json(name = "coverUrl") val coverUrl: String? = null,
  @Json(name = "audioUrl") val audioUrl: String? = null,
  @Json(name = "previewUrl") val previewUrl: String? = null,
  @Json(name = "durationMs") val durationMs: Long? = null,
  @Json(name = "lyrics") val lyrics: String? = null,
) {
  fun toSongEntity(): com.example.data.local.SongEntity? {
    val cleanTitle = title.trim()
    val cleanArtist = artist.trim()
    if (cleanTitle.isBlank() || cleanArtist.isBlank()) return null
    val resolvedAudio =
      com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(
        fullAudioUrl = audioUrl,
        previewUrl = previewUrl,
      ) ?: return null
    val isPreview = com.example.player.AudioSourcePolicy.isKnownPreviewUrl(resolvedAudio)
    val effectiveDuration =
      com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = resolvedAudio,
        catalogDurationMs = durationMs ?: 0L,
        isExplicitPreview = isPreview,
      )
    return com.example.data.local.SongEntity(
      title = cleanTitle,
      artist = cleanArtist,
      album = album?.takeIf { it.isNotBlank() } ?: "Single",
      genre = genre?.takeIf { it.isNotBlank() } ?: "Audius",
      durationMs = effectiveDuration,
      audioUri = resolvedAudio,
      coverUri = coverUrl?.takeIf { it.isNotBlank() },
      lyrics = lyrics.orEmpty(),
      spotifyId = id.takeIf { it.isNotBlank() },
    )
  }

  fun toOnlineTrackUi(): OnlineTrackUi? {
    val song = toSongEntity() ?: return null
    return OnlineTrackUi(
      externalKey = id.ifBlank { "custom_${song.title.hashCode()}_${song.artist.hashCode()}" },
      title = song.title,
      artist = song.artist,
      album = song.album,
      genre = song.genre,
      durationMs = song.durationMs,
      coverUrl = song.coverUri,
      previewUrl = song.audioUri,
      sourceLabel = "songs.json",
      isFullLength = !com.example.player.AudioSourcePolicy.isKnownPreviewUrl(song.audioUri),
      fullAudioUrl = song.audioUri,
      catalogDurationMs = song.durationMs,
      lyrics = song.lyrics.takeIf { it.isNotBlank() },
    )
  }
}

object CustomCatalogJsonParser {
  private val moshi =
    com.squareup.moshi.Moshi.Builder()
      .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
      .build()

  fun parseSongs(rawJson: String): List<com.example.data.local.SongEntity> {
    if (rawJson.isBlank()) return emptyList()
    val type =
      com.squareup.moshi.Types.newParameterizedType(
        List::class.java,
        CustomSongJsonDto::class.java,
      )
    val adapter = moshi.adapter<List<CustomSongJsonDto>>(type)
    val dtos = runCatching { adapter.fromJson(rawJson) }.getOrNull().orEmpty()
    return dtos.mapNotNull { it.toSongEntity() }
  }

  fun parseOnlineTracks(rawJson: String): List<OnlineTrackUi> {
    if (rawJson.isBlank()) return emptyList()
    val type =
      com.squareup.moshi.Types.newParameterizedType(
        List::class.java,
        CustomSongJsonDto::class.java,
      )
    val adapter = moshi.adapter<List<CustomSongJsonDto>>(type)
    val dtos = runCatching { adapter.fromJson(rawJson) }.getOrNull().orEmpty()
    return dtos.mapNotNull { it.toOnlineTrackUi() }
  }
}
