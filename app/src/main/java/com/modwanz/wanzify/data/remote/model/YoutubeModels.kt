package com.modwanz.wanzify.data.remote.model

import com.google.gson.annotations.SerializedName

data class YoutubeSearchResponse(
    @SerializedName("items") val items: List<YoutubeSearchItem>? = null
)

data class YoutubeSearchItem(
    @SerializedName("id") val id: YoutubeVideoId? = null,
    @SerializedName("snippet") val snippet: YoutubeSnippet? = null
)

data class YoutubeVideoId(
    @SerializedName("videoId") val videoId: String? = null
)

data class YoutubeVideosResponse(
    @SerializedName("items") val items: List<YoutubeVideoItem>? = null
)

data class YoutubeVideoItem(
    @SerializedName("id") val id: String? = null,
    @SerializedName("snippet") val snippet: YoutubeSnippet? = null,
    @SerializedName("contentDetails") val contentDetails: YoutubeContentDetails? = null,
    @SerializedName("status") val status: YoutubeVideoStatus? = null
)

data class YoutubeVideoStatus(
    @SerializedName("embeddable") val embeddable: Boolean? = true
)

data class YoutubeSnippet(
    @SerializedName("title") val title: String? = null,
    @SerializedName("channelTitle") val channelTitle: String? = null,
    @SerializedName("thumbnails") val thumbnails: YoutubeThumbnails? = null
)

data class YoutubeThumbnails(
    @SerializedName("high") val high: YoutubeThumbnail? = null,
    @SerializedName("medium") val medium: YoutubeThumbnail? = null,
    @SerializedName("default") val default: YoutubeThumbnail? = null
) {
    fun bestUrl(): String = high?.url ?: medium?.url ?: default?.url.orEmpty()
}

data class YoutubeThumbnail(
    @SerializedName("url") val url: String? = null
)

data class YoutubeContentDetails(
    @SerializedName("duration") val duration: String? = null
)
