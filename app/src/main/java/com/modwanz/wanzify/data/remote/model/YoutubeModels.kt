package com.modwanz.wanzify.data.remote.model

data class YoutubeSearchResponse(
    val items: List<YoutubeSearchItem> = emptyList()
)

data class YoutubeSearchItem(
    val id: YoutubeVideoId?,
    val snippet: YoutubeSnippet?
)

data class YoutubeVideoId(
    val videoId: String?
)

data class YoutubeVideosResponse(
    val items: List<YoutubeVideoItem> = emptyList()
)

data class YoutubeVideoItem(
    val id: String?,
    val snippet: YoutubeSnippet?,
    val contentDetails: YoutubeContentDetails?,
    val status: YoutubeVideoStatus? = null
)

data class YoutubeVideoStatus(
    val embeddable: Boolean? = true
)

data class YoutubeSnippet(
    val title: String?,
    val channelTitle: String?,
    val thumbnails: YoutubeThumbnails?
)

data class YoutubeThumbnails(
    val high: YoutubeThumbnail?,
    val medium: YoutubeThumbnail?,
    val default: YoutubeThumbnail?
) {
    fun bestUrl(): String = high?.url ?: medium?.url ?: default?.url.orEmpty()
}

data class YoutubeThumbnail(
    val url: String?
)

data class YoutubeContentDetails(
    val duration: String?
)
