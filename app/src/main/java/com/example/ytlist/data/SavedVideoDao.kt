package com.example.ytlist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class StatsRow(
    val count: Int,
    val totalViews: Long,
    val avgLikes: Double,
)

@Dao
interface SavedVideoDao {

    @Query("SELECT * FROM saved_videos ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<SavedVideo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(video: SavedVideo)

    @Query("DELETE FROM saved_videos WHERE videoId = :videoId")
    suspend fun deleteById(videoId: String)

    @Query(
        "SELECT COUNT(*) AS count, " +
            "COALESCE(SUM(viewCount), 0) AS totalViews, " +
            "COALESCE(AVG(likeCount), 0) AS avgLikes " +
            "FROM saved_videos"
    )
    fun observeStats(): Flow<StatsRow>
}
