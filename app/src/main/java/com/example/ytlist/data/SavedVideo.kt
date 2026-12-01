package com.example.ytlist.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_videos")
data class SavedVideo(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val viewCount: Long,
    val likeCount: Long,
    val addedAt: Long,
)
