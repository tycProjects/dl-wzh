package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val aspectRatio: String,
    val resolution: String,
    val fps: Int,
    val durationMs: Long,
    val clipCount: Int,
    val thumbnailUri: String?,
    val drawableCoverName: String?,
    val timelineJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDraft: Boolean = true
)

@Entity(tableName = "export_history")
data class ExportHistoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val title: String,
    val outputUri: String,
    val filePath: String,
    val resolutionLabel: String,
    val fps: Int,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val exportedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "media_assets")
data class MediaAssetEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val mediaType: String, // VIDEO, IMAGE, AUDIO
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
    val importedAt: Long = System.currentTimeMillis()
)
