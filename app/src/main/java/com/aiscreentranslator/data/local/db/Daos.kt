package com.aiscreentranslator.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslationHistoryDao {

    @Query("SELECT * FROM translation_history ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<TranslationHistoryEntity>>

    @Query("SELECT * FROM translation_history ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 6): Flow<List<TranslationHistoryEntity>>

    @Query("SELECT * FROM translation_history WHERE isFavorite = 1 ORDER BY timestampMs DESC")
    fun observeFavorites(): Flow<List<TranslationHistoryEntity>>

    @Query(
        """
        SELECT * FROM translation_history
        WHERE originalText LIKE '%' || :query || '%'
           OR translatedText LIKE '%' || :query || '%'
        ORDER BY timestampMs DESC
        """
    )
    fun search(query: String): Flow<List<TranslationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TranslationHistoryEntity): Long

    @Query("UPDATE translation_history SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM translation_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM translation_history")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM translation_history")
    suspend fun count(): Int
}

@Dao
interface GlossaryDao {

    @Query("SELECT * FROM gaming_glossary ORDER BY encounterCount DESC, sourceTerm ASC")
    fun observeAll(): Flow<List<GlossaryEntity>>

    @Query("SELECT * FROM gaming_glossary ORDER BY encounterCount DESC")
    suspend fun getAllOnce(): List<GlossaryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: GlossaryEntity): Long

    @Query("UPDATE gaming_glossary SET encounterCount = encounterCount + 1 WHERE sourceTerm = :term")
    suspend fun incrementEncounter(term: String)

    @Query("DELETE FROM gaming_glossary WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM gaming_glossary")
    suspend fun deleteAll()
}
