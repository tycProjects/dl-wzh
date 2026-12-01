package com.example.ytlist.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class VideoListResponse(val items: List<VideoItem>?)

data class VideoItem(
    val id: String,
    val snippet: Snippet,
    val statistics: Statistics?,
)

data class Snippet(
    val title: String,
    val channelTitle: String,
    val thumbnails: Thumbnails?,
)

data class Thumbnails(
    val medium: Thumb?,
    val high: Thumb?,
)

data class Thumb(val url: String?)

data class Statistics(
    val viewCount: String?,
    val likeCount: String?,
)

interface YouTubeService {
    @GET("youtube/v3/videos")
    suspend fun mostPopular(
        @Query("part") part: String,
        @Query("chart") chart: String,
        @Query("regionCode") regionCode: String,
        @Query("maxResults") maxResults: Int,
        @Query("key") key: String,
    ): VideoListResponse
}

object YouTubeApi {
    fun create(): YouTubeService = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(YouTubeService::class.java)
}
