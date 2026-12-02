package com.modwanz.wanzify.data.remote

import androidx.core.text.HtmlCompat
import com.modwanz.wanzify.data.model.Track
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class LrcLibResponse(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

data class LyricsOvhResponse(
    val lyrics: String? = null
)

interface LyricsApiService {
    @GET("api/get")
    suspend fun getExactLyrics(
        @Query("artist_name") artistName: String,
        @Query("track_name") trackName: String
    ): LrcLibResponse

    @GET("api/search")
    suspend fun searchStructured(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String? = null
    ): List<LrcLibResponse>

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("q") query: String
    ): List<LrcLibResponse>
}

interface LyricsOvhService {
    @GET("v1/{artist}/{title}")
    suspend fun getLyrics(
        @Path("artist") artist: String,
        @Path("title") title: String
    ): LyricsOvhResponse
}

data class ParsedSongInfo(
    val artist: String,
    val track: String,
    val cleanQuery: String
)

object LyricsApiClient {
    private const val LRCLIB_URL = "https://lrclib.net/"
    private const val LYRICS_OVH_URL = "https://api.lyrics.ovh/"

    private val cache = ConcurrentHashMap<String, String>()

    private val sharedClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "WANZIFY/1.3.0 (Android)")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    val service: LyricsApiService by lazy {
        Retrofit.Builder()
            .baseUrl(LRCLIB_URL)
            .client(sharedClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LyricsApiService::class.java)
    }

    private val ovhService: LyricsOvhService by lazy {
        Retrofit.Builder()
            .baseUrl(LYRICS_OVH_URL)
            .client(sharedClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LyricsOvhService::class.java)
    }

    fun getCached(trackId: String): String? = cache[trackId]

    /**
     * Parses YouTube / local track titles like "Ruth B. - Dandelions (Lyrics)"
     * into accurate (artist, track) pairs, ignoring YouTube uploader channels like "7clouds".
     */
    fun parseTrackInfo(rawTitle: String, rawArtist: String): ParsedSongInfo {
        val decodedTitle = HtmlCompat.fromHtml(rawTitle, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        val decodedArtist = HtmlCompat.fromHtml(rawArtist, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

        var title = decodedTitle
            .replace(Regex("\[.*?\]"), " ")
            .replace(Regex("\(.*?\)"), " ")
            .replace(Regex("(?i)(official\s+music\s+video|official\s+video|official\s+audio|official\s+lyric\s+video|lyric\s+video|lyrics|lirik\s+lagu|lirik|full\s+album|audio|hd|4k|mv)"), " ")
            .replace(Regex("[🎵🎶🔥✨🎧]+"), " ")
            .replace(Regex("\s+"), " ")
            .trim()

        // Split "Artist - Song Title" if present (very common on YouTube)
        val dashRegex = Regex("\s+[-–—|]\s+")
        val parts = title.split(dashRegex).map { it.trim() }.filter { it.isNotEmpty() }

        val parsedArtist: String
        val parsedTrack: String

        if (parts.size >= 2) {
            parsedArtist = parts[0]
                .replace(Regex("(?i)\s+(ft\.|feat\.|x)\s+.*"), "")
                .trim()
            parsedTrack = parts[1]
                .replace(Regex("(?i)\s+(ft\.|feat\.)\s+.*"), "")
                .trim()
        } else {
            val cleanChannel = decodedArtist
                .replace(Regex("(?i)(vevo|official|topic|music|channel|records|uncaged|7clouds|vibes|lyrics)"), "")
                .trim()
            parsedArtist = if (cleanChannel.equals("Unknown Artist", ignoreCase = true)) "" else cleanChannel
            parsedTrack = title
                .replace(Regex("(?i)\s+(ft\.|feat\.)\s+.*"), "")
                .trim()
        }

        val query = if (parsedArtist.isNotBlank()) "$parsedArtist $parsedTrack" else parsedTrack
        return ParsedSongInfo(parsedArtist, parsedTrack, query.trim())
    }

    fun cleanQuery(title: String, artist: String): String = parseTrackInfo(title, artist).cleanQuery

    /**
     * Multi-stage automatic lyrics fetcher:
     * 1) In-memory cache
     * 2) Local .lrc sidecar file
     * 3) LRCLIB exact match (/api/get)
     * 4) LRCLIB structured search (/api/search?track_name=...&artist_name=...)
     * 5) LRCLIB free-text search (title only, avoiding channel pollution)
     * 6) Lyrics.ovh fallback (/v1/{artist}/{title})
     */
    suspend fun fetchAutomaticLyrics(track: Track): String? {
        cache[track.id]?.let { return it }

        // Stage 1: Local .lrc file
        if (track.mediaUri.startsWith("/")) {
            val lrcFile = File(track.mediaUri.substringBeforeLast('.') + ".lrc")
            if (lrcFile.exists()) {
                val text = stripTimestamps(lrcFile.readText())
                if (text.isNotBlank()) {
                    cache[track.id] = text
                    return text
                }
            }
        }

        val info = parseTrackInfo(track.title, track.artist)
        val found = searchMultiStage(info.artist, info.track, info.cleanQuery)
        if (!found.isNullOrBlank()) {
            cache[track.id] = found
        }
        return found
    }

    suspend fun fetchByManualQuery(query: String): String? {
        val info = parseTrackInfo(query, "")
        return searchMultiStage(info.artist, info.track, query.trim())
    }

    private suspend fun searchMultiStage(artist: String, trackName: String, fullQuery: String): String? {
        // Stage 2: Exact LRCLIB get
        if (artist.isNotBlank() && trackName.isNotBlank()) {
            val exact = runCatching { service.getExactLyrics(artist, trackName) }.getOrNull()
            extractLyrics(exact)?.let { return it }
        }

        // Stage 3: Structured LRCLIB search
        if (trackName.isNotBlank()) {
            val structured = runCatching {
                service.searchStructured(trackName, artist.ifBlank { null })
            }.getOrNull()
            structured?.firstNotNullOfOrNull { extractLyrics(it) }?.let { return it }
        }

        // Stage 4: Free-text LRCLIB search (full query, then trackName only)
        val queriesToTry = linkedSetOf(fullQuery, trackName).filter { it.isNotBlank() }
        for (q in queriesToTry) {
            val results = runCatching { service.searchLyrics(q) }.getOrNull()
            results?.firstNotNullOfOrNull { extractLyrics(it) }?.let { return it }
        }

        // Stage 5: Secondary provider fallback (Lyrics.ovh)
        if (artist.isNotBlank() && trackName.isNotBlank()) {
            val ovh = runCatching { ovhService.getLyrics(artist, trackName) }.getOrNull()
            val ovhText = ovh?.lyrics?.trim()
            if (!ovhText.isNullOrBlank()) {
                return ovhText
            }
        }

        return null
    }

    private fun extractLyrics(item: LrcLibResponse?): String? {
        if (item == null) return null
        return when {
            !item.plainLyrics.isNullOrBlank() -> item.plainLyrics.trim()
            !item.syncedLyrics.isNullOrBlank() -> stripTimestamps(item.syncedLyrics)
            else -> null
        }
    }

    fun stripTimestamps(syncedLrc: String): String {
        return syncedLrc
            .lineSequence()
            .map { it.replace(Regex("\[\d{2}:\d{2}\.\d{2,3}\]"), "").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
}