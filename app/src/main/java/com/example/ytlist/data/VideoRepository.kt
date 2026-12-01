package com.example.ytlist.data

import com.example.ytlist.BuildConfig
import com.example.ytlist.network.VideoItem
import com.example.ytlist.network.YouTubeService
import kotlinx.coroutines.flow.Flow

class VideoRepository(
    private val api: YouTubeService,
    private val dao: SavedVideoDao,
) {
    fun savedVideos(): Flow<List<SavedVideo>> = dao.observeAll()

    fun stats(): Flow<StatsRow> = dao.observeStats()

    suspend fun trending(regionCode: String = "RU"): List<VideoItem> =
        api.mostPopular(
            part = "snippet,statistics",
            chart = "mostPopular",
            regionCode = regionCode,
            maxResults = 25,
            key = BuildConfig.YOUTUBE_API_KEY,
        ).items.orEmpty()

    suspend fun save(item: VideoItem) = dao.insert(item.toSaved())

    suspend fun removeById(videoId: String) = dao.deleteById(videoId)
}

private fun VideoItem.toSaved(): SavedVideo = SavedVideo(
    videoId = id,
    title = snippet.title,
    channelTitle = snippet.channelTitle,
    thumbnailUrl = (snippet.thumbnails?.medium ?: snippet.thumbnails?.high)?.url ?: "",
    viewCount = statistics?.viewCount?.toLongOrNull() ?: 0L,
    likeCount = statistics?.likeCount?.toLongOrNull() ?: 0L,
    addedAt = System.currentTimeMillis(),
)
