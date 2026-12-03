package com.modwanz.wanzify.data.remote

import com.modwanz.wanzify.data.remote.model.YoutubeSearchResponse
import com.modwanz.wanzify.data.remote.model.YoutubeVideosResponse
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

interface YoutubeApiService {

    @GET("youtube/v3/search")
    suspend fun searchMusic(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("videoCategoryId") categoryId: String = "10", // Music
        @Query("videoEmbeddable") videoEmbeddable: String = "true",
        @Query("maxResults") maxResults: Int = 20,
        @Query("q") query: String,
        @Query("key") apiKey: String
    ): YoutubeSearchResponse

    @GET("youtube/v3/videos")
    suspend fun getPopularMusicVideos(
        @Query("part") part: String = "snippet,contentDetails,status",
        @Query("chart") chart: String = "mostPopular",
        @Query("videoCategoryId") categoryId: String = "10",
        @Query("regionCode") regionCode: String = "ID",
        @Query("maxResults") maxResults: Int = 20,
        @Query("key") apiKey: String
    ): YoutubeVideosResponse

    @GET("youtube/v3/videos")
    suspend fun getVideoDetails(
        @Query("part") part: String = "contentDetails",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YoutubeVideosResponse
}

object YoutubeApiClient {
    private const val BASE_URL = "https://www.googleapis.com/"

    val service: YoutubeApiService by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(YoutubeApiService::class.java)
    }
}
