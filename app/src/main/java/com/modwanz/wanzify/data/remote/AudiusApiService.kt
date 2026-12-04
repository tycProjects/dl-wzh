package com.modwanz.wanzify.data.remote

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.modwanz.wanzify.data.model.DownloadOption
import com.modwanz.wanzify.data.model.MediaType
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class AudiusHostsResponse(
    @SerializedName("data") val data: List<String>? = null
)

data class AudiusTracksResponse(
    @SerializedName("data") val data: List<AudiusTrackDto>? = null
)

data class AudiusTrackDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("duration") val duration: Long? = null,
    @SerializedName("genre") val genre: String? = null,
    @SerializedName("mood") val mood: String? = null,
    @SerializedName("artwork") val artwork: AudiusArtworkDto? = null,
    @SerializedName("user") val user: AudiusUserDto? = null
)

data class AudiusArtworkDto(
    @SerializedName("150x150") val small: String? = null,
    @SerializedName("480x480") val medium: String? = null,
    @SerializedName("1000x1000") val large: String? = null
) {
    fun bestUrl(): String = medium ?: large ?: small ?: ""
}

data class AudiusUserDto(
    @SerializedName("name") val name: String? = null,
    @SerializedName("handle") val handle: String? = null
)

/**
 * Legal, open-access Audius REST API client (no API key required).
 * Dynamically selects a healthy Audius discovery node and provides direct MP3 streaming
 * and in-app MP3 downloading for millions of tracks.
 */
object AudiusApiClient {

    private const val APP_NAME = "WANZIFY"
    private const val DEFAULT_HOST = "https://discoveryprovider.audius.co"
    private const val HOSTS_ENDPOINT = "https://api.audius.co"

    @Volatile
    private var cachedHost: String? = null

    private val gson = Gson()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun resolveDiscoveryHost(): String {
        cachedHost?.let { return it }
        val resolved = runCatching {
            val req = Request.Builder()
                .url(HOSTS_ENDPOINT)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val parsed = gson.fromJson(body, AudiusHostsResponse::class.java)
                    parsed?.data?.firstOrNull { it.startsWith("https://") }?.trimEnd('/')
                } else null
            }
        }.getOrNull() ?: DEFAULT_HOST
        cachedHost = resolved
        return resolved
    }

    fun searchTracks(query: String, limit: Int = 25): Result<List<Track>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return fetchTrendingTracks(limit)

        return runCatching {
            val host = resolveDiscoveryHost()
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "$host/v1/tracks/search?query=$encoded&limit=$limit&app_name=$APP_NAME"
            fetchTrackList(host, url)
        }.recoverCatching {
            // Reset cached host and retry once on default discovery node
            cachedHost = DEFAULT_HOST
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "$DEFAULT_HOST/v1/tracks/search?query=$encoded&limit=$limit&app_name=$APP_NAME"
            fetchTrackList(DEFAULT_HOST, url)
        }
    }

    fun fetchTrendingTracks(limit: Int = 20): Result<List<Track>> {
        return runCatching {
            val host = resolveDiscoveryHost()
            val url = "$host/v1/tracks/trending?limit=$limit&app_name=$APP_NAME"
            fetchTrackList(host, url)
        }.recoverCatching {
            cachedHost = DEFAULT_HOST
            val url = "$DEFAULT_HOST/v1/tracks/trending?limit=$limit&app_name=$APP_NAME"
            fetchTrackList(DEFAULT_HOST, url)
        }
    }

    private fun fetchTrackList(host: String, url: String): List<Track> {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "WANZIFY/1.9.0 (Android)")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Audius API HTTP ${resp.code}")
            }
            val body = resp.body?.string().orEmpty()
            val parsed = gson.fromJson(body, AudiusTracksResponse::class.java)
            return parsed?.data.orEmpty().mapNotNull { dto -> mapDtoToTrack(host, dto) }
        }
    }

    private fun mapDtoToTrack(host: String, dto: AudiusTrackDto): Track? {
        val id = dto.id?.takeIf { it.isNotBlank() } ?: return null
        val title = dto.title?.takeIf { it.isNotBlank() } ?: return null
        val artist = dto.user?.name?.takeIf { it.isNotBlank() }
            ?: dto.user?.handle?.takeIf { it.isNotBlank() }
            ?: "Audius Artist"
        val streamUrl = "$host/v1/tracks/$id/stream?app_name=$APP_NAME"
        val durationMs = (dto.duration ?: 0L) * 1000L
        val albumLabel = listOfNotNull(
            dto.genre?.takeIf { it.isNotBlank() },
            "Audius"
        ).joinToString(" • ")

        return Track(
            id = "audius_$id",
            title = title,
            artist = artist,
            album = albumLabel,
            durationMs = durationMs,
            artworkUrl = dto.artwork?.bestUrl().orEmpty(),
            mediaUri = streamUrl,
            source = TrackSource.FREE_STREAM,
            mediaType = MediaType.AUDIO,
            isDownloadPermitted = true,
            availableDownloads = listOf(
                DownloadOption(
                    format = "MP3",
                    quality = "320 kbps (Audius Stream)",
                    mediaType = MediaType.AUDIO,
                    downloadUrl = streamUrl
                )
            )
        )
    }
}
