package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_drafts")
data class VideoDraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val localVideoUri: String,
    val caption: String,
    val hashtagsCsv: String,
    val category: String,
    val language: String,
    val soundId: String,
    val soundTitle: String,
    val filterName: String,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val durationSec: Long,
    val resolution: String,
    val visibility: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val userId: String,
    val creatorId: String,
    val category: String,
    val language: String,
    val hashtagsCsv: String,
    val watchDurationMs: Long,
    val totalDurationMs: Long,
    val watchedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val userId: String,
    val searchedAtMs: Long = System.currentTimeMillis(),
)
