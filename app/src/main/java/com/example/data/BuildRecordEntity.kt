package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "build_records")
data class BuildRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
    val sourceLabel: String,
    val filePath: String,
    val fileName: String,
    val sizeBytes: Long,
    val entryCount: Int,
    val sha256Hex: String,
    val createdAtMillis: Long
)
