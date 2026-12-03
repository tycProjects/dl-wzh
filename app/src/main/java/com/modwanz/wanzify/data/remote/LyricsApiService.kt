package com.modwanz.wanzify.data.remote

import androidx.core.text.HtmlCompat
import com.google.gson.annotations.SerializedName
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

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val rawText: String
) {
    /**
     * Binary search for the active lyric line index at [positionMs].
     * Returns -1 if not synced or before the first timestamp.
     */
    fun findActiveIndex(positionMs: Long): Int {
        if (!isSynced || lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }
}

data class LrcLibResponse(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("trackName") val trackName: String? = null,
    @SerializedName("artistName") val artistName: String? = null,
    @SerializedName("albumName") val albumName: String? = null,
    @SerializedName("plainLyrics") val plainLyrics: String? = null,
    @SerializedName("syncedLyrics") val syncedLyrics: String? = null
)

data class LyricsOvhResponse(
    @SerializedName("lyrics") val lyrics: String? = null
)

data class LyristResponse(
    @SerializedName("lyrics") val lyrics: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("artist") val artist: String? = null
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

interface LyristService {
    @GET("api/{query}")
    suspend fun getLyricsByQuery(
        @Path("query") query: String
    ): LyristResponse
}

data class ParsedSongInfo(
    val artist: String,
    val track: String,
    val cleanQuery: String,
    val fallbackQueries: List<String>
)

object LyricsApiClient {
    private const val LRCLIB_URL = "https://lrclib.net/"
    private const val LYRICS_OVH_URL = "https://api.lyrics.ovh/"
    private const val LYRIST_URL = "https://lyrist.vercel.app/"

    private val cache = ConcurrentHashMap<String, LyricsResult>()
    private val lrcLineRegex = Regex("\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\](.*)")

    private val sharedClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "WANZIFY/1.5.0 (Android)")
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

    private val lyristService: LyristService by lazy {
        Retrofit.Builder()
            .baseUrl(LYRIST_URL)
            .client(sharedClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LyristService::class.java)
    }

    fun getCached(trackId: String): LyricsResult? = cache[trackId]

    private fun stripNoise(input: String): String {
        return input
            .replace(Regex("\[.*?\]"), " ")
            .replace(Regex("\(.*?\)"), " ")
            .replace(
                Regex(
                    "(?i)\b(official\s+music\s+video|official\s+video|official\s+audio|official\s+lyric\s+video|lyric\s+video|lyrics|lirik\s+lagu|lirik|full\s+album|full\s+song|full\s+bass|slow\s+bass|slow\s+remix|viral\s+tiktok|tiktok\s+viral|yang\s+kalian\s+cari|terbaru|trending|breakbeat|mashup|remix|rmx|dj|v1|v2|v3|hd|4k|mv|audio|video|sound|viral|tiktok|2024|2025|2026|koplo|cover|live|acoustic|sped\s+up|speed\s+up|nightcore)\b"
                ),
                " "
            )
            .replace(Regex("[!@#\$%^*+=~`🎵🎶🔥✨🎧]+"), " ")
            .replace(Regex("\s+"), " ")
            .trim()
    }

    fun parseTrackInfo(rawTitle: String, rawArtist: String): ParsedSongInfo {
        val decodedTitle = HtmlCompat.fromHtml(rawTitle, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        val decodedArtist = HtmlCompat.fromHtml(rawArtist, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

        val primarySegment = decodedTitle
            .split(Regex("\s*(?:\|\||//|\|)\s*"))
            .firstOrNull { it.isNotBlank() }
            ?: decodedTitle

        val cleanedSegment = stripNoise(primarySegment)

        val dashParts = cleanedSegment
            .split(Regex("\s+[-–—]\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var parsedArtist = ""
        var parsedTrack = cleanedSegment

        if (dashParts.size >= 2) {
            parsedArtist = dashParts[0]
                .replace(Regex("(?i)\s+(ft\.|feat\.|x)\s+.*"), "")
                .trim()
            parsedTrack = dashParts[1]
                .replace(Regex("(?i)\s+(ft\.|feat\.)\s+.*"), "")
                .trim()
        } else {
            val cleanChannel = decodedArtist
                .replace(Regex("(?i)(vevo|official|topic|music|channel|records|uncaged|7clouds|vibes|lyrics|rmx|remix|dj|sound)"), "")
                .trim()
            if (cleanChannel.isNotBlank() &&
                !cleanChannel.equals("Unknown Artist", ignoreCase = true) &&
                !decodedTitle.contains("DJ", ignoreCase = true) &&
                !decodedTitle.contains("RMX", ignoreCase = true) &&
                !decodedTitle.contains("REMIX", ignoreCase = true)
            ) {
                parsedArtist = cleanChannel
            }
            parsedTrack = cleanedSegment
                .replace(Regex("(?i)\s+(ft\.|feat\.)\s+.*"), "")
                .trim()
        }

        val cleanQuery = if (parsedArtist.isNotBlank() && !parsedTrack.contains(parsedArtist, ignoreCase = true)) {
            "$parsedArtist - $parsedTrack".trim()
        } else {
            parsedTrack
        }

        val fallbacks = linkedSetOf<String>()
        if (parsedArtist.isNotBlank() && parsedTrack.isNotBlank()) {
            fallbacks.add("$parsedArtist $parsedTrack")
        }
        if (parsedTrack.isNotBlank()) fallbacks.add(parsedTrack)

        val words = parsedTrack.split(" ").filter { it.length > 1 }
        if (words.size >= 4) {
            fallbacks.add(words.drop(1).joinToString(" "))
            fallbacks.add(words.takeLast(4).joinToString(" "))
            fallbacks.add(words.take(4).joinToString(" "))
        } else if (words.size == 3) {
            fallbacks.add(words.drop(1).joinToString(" "))
        }

        return ParsedSongInfo(
            artist = parsedArtist,
            track = parsedTrack,
            cleanQuery = cleanQuery.ifBlank { decodedTitle.take(45) },
            fallbackQueries = fallbacks.toList()
        )
    }

    fun cleanQuery(title: String, artist: String): String = parseTrackInfo(title, artist).cleanQuery

    fun parseLrc(syncedLrc: String): LyricsResult? {
        val parsed = mutableListOf<LyricLine>()
        syncedLrc.lineSequence().forEach { line ->
            val match = lrcLineRegex.find(line.trim())
            if (match != null) {
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> fracRaw.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val text = match.groupValues[4].trim()
                if (text.isNotEmpty()) {
                    parsed.add(LyricLine((min * 60 + sec) * 1000L + millis, text))
                }
            }
        }
        if (parsed.isEmpty()) return null
        parsed.sortBy { it.timeMs }
        val raw = parsed.joinToString("
") { it.text }
        return LyricsResult(lines = parsed, isSynced = true, rawText = raw)
    }

    fun fromPlainText(plainText: String): LyricsResult? {
        val lines = plainText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { LyricLine(-1L, it) }
            .toList()
        if (lines.isEmpty()) return null
        return LyricsResult(lines = lines, isSynced = false, rawText = lines.joinToString("
") { it.text })
    }

    suspend fun fetchAutomaticLyrics(track: Track): LyricsResult? {
        cache[track.id]?.let { return it }

        // 1. Local .lrc sidecar file
        if (track.mediaUri.startsWith("/")) {
            val lrcFile = File(track.mediaUri.substringBeforeLast('.') + ".lrc")
            if (lrcFile.exists()) {
                val raw = runCatching { lrcFile.readText() }.getOrNull().orEmpty()
                val res = parseLrc(raw) ?: fromPlainText(raw)
                if (res != null) {
                    cache[track.id] = res
                    return res
                }
            }
        }

        val info = parseTrackInfo(track.title, track.artist)
        val found = searchMultiStage(info.artist, info.track, info.fallbackQueries)
        if (found != null) {
            cache[track.id] = found
        }
        return found
    }

    suspend fun fetchByManualQuery(query: String): LyricsResult? {
        val info = parseTrackInfo(query, "")
        val list = linkedSetOf(query.trim()).apply { addAll(info.fallbackQueries) }.filter { it.isNotBlank() }
        return searchMultiStage(info.artist, info.track, list)
    }

    private suspend fun searchMultiStage(
        artist: String,
        trackName: String,
        fallbackQueries: List<String>
    ): LyricsResult? {
        // Stage 1: LRCLIB Exact Match (preferring synced lyrics!)
        if (artist.isNotBlank() && trackName.isNotBlank()) {
            val exact = runCatching { service.getExactLyrics(artist, trackName) }.getOrNull()
            extractResult(exact)?.let { return it }
        }

        // Stage 2: LRCLIB Structured Search (prefer synced item over plain item)
        if (trackName.isNotBlank()) {
            val structured = runCatching {
                service.searchStructured(trackName, artist.ifBlank { null })
            }.getOrNull().orEmpty()
            pickBestFromList(structured)?.let { return it }
        }

        // Stage 3: LRCLIB Free-Text Search
        for (q in fallbackQueries.take(4)) {
            val results = runCatching { service.searchLyrics(q) }.getOrNull().orEmpty()
            pickBestFromList(results)?.let { return it }
        }

        // Stage 4: Lyrics.ovh Fallback (Plain lyrics)
        if (artist.isNotBlank() && trackName.isNotBlank()) {
            val ovh = runCatching { ovhService.getLyrics(artist, trackName) }.getOrNull()
            ovh?.lyrics?.let { fromPlainText(it) }?.let { return it }
        }

        // Stage 5: Lyrist Fallback (Plain lyrics)
        for (q in fallbackQueries.take(2)) {
            val lyrist = runCatching { lyristService.getLyricsByQuery(q) }.getOrNull()
            lyrist?.lyrics?.let { fromPlainText(it) }?.let { return it }
        }

        return null
    }

    private fun pickBestFromList(list: List<LrcLibResponse>): LyricsResult? {
        // Prefer synced lyrics first for Spotify-style animation!
        list.firstNotNullOfOrNull { item ->
            item.syncedLyrics?.takeIf { it.isNotBlank() }?.let { parseLrc(it) }
        }?.let { return it }

        return list.firstNotNullOfOrNull { extractResult(it) }
    }

    private fun extractResult(item: LrcLibResponse?): LyricsResult? {
        if (item == null) return null
        item.syncedLyrics?.takeIf { it.isNotBlank() }?.let { parseLrc(it) }?.let { return it }
        item.plainLyrics?.takeIf { it.isNotBlank() }?.let { fromPlainText(it) }?.let { return it }
        return null
    }
}
