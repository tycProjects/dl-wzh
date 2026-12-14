package com.aiscreentranslator.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "translation_history",
    indices = [
        Index(value = ["timestampMs"]),
        Index(value = ["isFavorite"])
    ]
)
data class TranslationHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val originalText: String,
    val translatedText: String,
    val alternativesJson: String = "[]",
    val sourceLanguage: String,
    val translationStyle: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val providerName: String = "",
    val isDemo: Boolean = false
)

@Entity(
    tableName = "gaming_glossary",
    indices = [Index(value = ["sourceTerm"], unique = true)]
)
data class GlossaryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sourceTerm: String,
    val targetTerm: String,
    val category: String = "Gaming",
    val gameTitle: String = "",
    val encounterCount: Int = 1
)
