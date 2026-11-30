package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDraftDao {
    @Query("SELECT * FROM video_drafts WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeDrafts(userId: String): Flow<List<VideoDraftEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraft(draft: VideoDraftEntity): Long

    @Query("DELETE FROM video_drafts WHERE id = :draftId AND userId = :userId")
    suspend fun deleteDraft(draftId: Long, userId: String)
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history WHERE userId = :userId ORDER BY watchedAtMs DESC LIMIT 200")
    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatch(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE userId = :userId")
    suspend fun clearHistory(userId: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history WHERE userId = :userId ORDER BY searchedAtMs DESC LIMIT 15")
    fun observeRecentSearches(userId: String): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearch(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE userId = :userId")
    suspend fun clearSearches(userId: String)
}
