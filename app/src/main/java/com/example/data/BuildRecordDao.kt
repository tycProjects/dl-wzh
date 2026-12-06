package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BuildRecordDao {
    @Query("SELECT * FROM build_records ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<BuildRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BuildRecordEntity): Long

    @Delete
    suspend fun delete(record: BuildRecordEntity)
}
