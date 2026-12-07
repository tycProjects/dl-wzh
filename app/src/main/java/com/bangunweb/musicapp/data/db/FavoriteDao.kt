package com.bangunweb.musicapp.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Query("SELECT * FROM favorites ORDER BY likedAt DESC")
    fun getAll(): Flow<List<FavoriteSong>>

    @Query("SELECT * FROM favorites WHERE songId = :id")
    suspend fun getById(id: Long): FavoriteSong?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(fav: FavoriteSong)

    @Query("DELETE FROM favorites WHERE songId = :id")
    suspend fun remove(id: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE songId = :id)")
    fun isLiked(id: Long): Flow<Boolean>

    @Query("SELECT COUNT(*) FROM favorites")
    fun getCount(): Flow<Int>

    @Query("SELECT SUM(duration) FROM favorites")
    fun getTotalDuration(): Flow<Long?>

    @Query("UPDATE favorites SET playCount = playCount + 1 WHERE songId = :id")
    suspend fun incrementPlayCount(id: Long)
}
