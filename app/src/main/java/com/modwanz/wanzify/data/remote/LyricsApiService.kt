package com.modwanz.wanzify.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class LrcLibResponse(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

interface LyricsApiService {
    @GET("api/search")
    suspend fun searchLyrics(
        @Query("q") query: String
    ): List<LrcLibResponse>
}

object LyricsApiClient {
    private const val BASE_URL = "https://lrclib.net/"

    val service: LyricsApiService by lazy {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "WANZIFY/1.2.0 (Android)")
                    .build()
                chain.proceed(req)
            }
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LyricsApiService::class.java)
    }

    /**
     * Cleans common YouTube / remix noise from track titles to improve lyrics match accuracy.
     */
    fun cleanQuery(title: String, artist: String): String {
        val cleanedTitle = title
            .replace(Regex(""\[\[.*?\]\]""), " ")
            .replace(Regex(""\(\(.*?\)\)""), " ")
            .replace(Regex("""(?i)(official\s+music\s+video|official\s+video|official\s+audio|lyrics|lirik|hd|4k|mv|ft\.|feat\.)"""), " ")
            .replace("|", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val cleanedArtist = artist
            .replace(Regex("""(?i)(vevo|official|topic|music|channel)"""), "")
            .trim()

        return if (cleanedArtist.isNotBlank() && !cleanedTitle.contains(cleanedArtist, ignoreCase = true)) {
            "$cleanedTitle $cleanedArtist"
        } else {
            cleanedTitle
        }
    }

    /**
     * Strips [mm:ss.xx] timestamps from synced LRC text when rendering full lyrics view.
     */
    fun stripTimestamps(syncedLrc: String): String {
        return syncedLrc
            .lineSequence()
            .map { it.replace(Regex(""\[\[\d{2}:\d{2}\.\d{2,3}\]\]""), "").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
}