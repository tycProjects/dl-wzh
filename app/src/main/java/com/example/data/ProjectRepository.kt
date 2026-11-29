package com.example.data

import com.example.model.AspectRatioOption
import com.example.model.ColorGrading
import com.example.model.EffectType
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.FilterPreset
import com.example.model.StickerOverlay
import com.example.model.StudioTemplate
import com.example.model.TextAnimationType
import com.example.model.TextFontOption
import com.example.model.TextOverlay
import com.example.model.TimelineDocument
import com.example.model.TimelineSerializer
import com.example.model.TransitionType
import com.example.model.VideoClip
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val exportHistoryDao: ExportHistoryDao,
    private val mediaAssetDao: MediaAssetDao
) {
    val projects: Flow<List<ProjectEntity>> = projectDao.observeAllProjects()
    val exports: Flow<List<ExportHistoryEntity>> = exportHistoryDao.observeExports()
    val mediaAssets: Flow<List<MediaAssetEntity>> = mediaAssetDao.observeMediaAssets()

    suspend fun getProject(id: String): ProjectEntity? = projectDao.getProjectById(id)

    suspend fun saveProject(
        id: String = UUID.randomUUID().toString(),
        title: String,
        document: TimelineDocument,
        createdAt: Long = System.currentTimeMillis()
    ): ProjectEntity {
        val firstClip = document.videoClips.firstOrNull()
        val thumbUri = firstClip?.thumbnailPaths?.firstOrNull() ?: firstClip?.uri?.takeIf { it.isNotBlank() }
        val entity = ProjectEntity(
            id = id,
            title = title,
            aspectRatio = document.aspectRatio.label,
            resolution = document.resolution.label,
            fps = document.fps.value,
            durationMs = document.totalDurationMs,
            clipCount = document.videoClips.size,
            thumbnailUri = thumbUri,
            drawableCoverName = firstClip?.drawableResName,
            timelineJson = TimelineSerializer.toJson(document),
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis(),
            isDraft = true
        )
        projectDao.upsertProject(entity)
        return entity
    }

    suspend fun duplicateProject(projectId: String): ProjectEntity? {
        val existing = projectDao.getProjectById(projectId) ?: return null
        val copy = existing.copy(
            id = UUID.randomUUID().toString(),
            title = "${existing.title} Copy",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.upsertProject(copy)
        return copy
    }

    suspend fun renameProject(projectId: String, newTitle: String) {
        projectDao.renameProject(projectId, newTitle.trim().ifBlank { "Untitled Edit" })
    }

    suspend fun deleteProject(projectId: String) {
        projectDao.deleteProjectById(projectId)
    }

    suspend fun recordExport(entity: ExportHistoryEntity) {
        exportHistoryDao.insertExport(entity)
    }

    suspend fun deleteExport(id: String) {
        exportHistoryDao.deleteExport(id)
    }

    suspend fun recordMediaAsset(asset: MediaAssetEntity) {
        mediaAssetDao.upsertAsset(asset)
    }

    fun getOfflineTemplates(): List<StudioTemplate> = listOf(
        StudioTemplate(
            id = "tpl_cinematic_night",
            title = "Midnight Anamorphic",
            category = "Cinematic",
            durationLabel = "00:12",
            aspectRatio = AspectRatioOption.LANDSCAPE_16_9,
            drawableResName = "img_template_cinematic_1795951740608",
            description = "Teal & orange film color grade, vignette atmosphere, and bold cinema titles.",
            document = TimelineDocument(
                aspectRatio = AspectRatioOption.LANDSCAPE_16_9,
                resolution = ExportResolution.FHD_1080P,
                fps = ExportFps.FPS_24,
                videoClips = listOf(
                    VideoClip(
                        uri = "",
                        displayName = "Midnight Rain Opening",
                        isImage = true,
                        drawableResName = "img_template_cinematic_1795951740608",
                        sourceDurationMs = 6000L,
                        trimStartMs = 0L,
                        trimEndMs = 6000L,
                        colorGrading = ColorGrading(
                            filterPreset = FilterPreset.TEAL_ORANGE,
                            contrast = 0.15f,
                            saturation = 0.1f
                        ),
                        effectType = EffectType.VIGNETTE,
                        effectIntensity = 0.55f,
                        transitionIn = TransitionType.DIP_BLACK
                    ),
                    VideoClip(
                        uri = "",
                        displayName = "Neon City Pulse",
                        isImage = true,
                        drawableResName = "img_template_neon_1795951741006",
                        sourceDurationMs = 6000L,
                        trimStartMs = 0L,
                        trimEndMs = 6000L,
                        colorGrading = ColorGrading(filterPreset = FilterPreset.CYBER_NEON),
                        effectType = EffectType.CHROMATIC,
                        effectIntensity = 0.4f,
                        transitionIn = TransitionType.DISSOLVE
                    )
                ),
                textOverlays = listOf(
                    TextOverlay(
                        text = "AFTER MIDNIGHT",
                        timelineStartMs = 500L,
                        durationMs = 4500L,
                        font = TextFontOption.BEBAS_NEUE,
                        fontSizeSp = 36f,
                        colorArgb = 0xFFFFFFFFL,
                        backgroundColorArgb = 0x00000000L,
                        posX = 0.5f,
                        posY = 0.45f,
                        animation = TextAnimationType.FADE
                    ),
                    TextOverlay(
                        text = "SHOT & GRADED OFFLINE",
                        timelineStartMs = 6400L,
                        durationMs = 4500L,
                        font = TextFontOption.JETBRAINS_MONO,
                        fontSizeSp = 18f,
                        colorArgb = 0xFF00E5FFL,
                        backgroundColorArgb = 0xAA0A0D12L,
                        posX = 0.5f,
                        posY = 0.80f,
                        animation = TextAnimationType.SLIDE_UP,
                        isSubtitle = true
                    )
                )
            )
        ),
        StudioTemplate(
            id = "tpl_highland_vlog",
            title = "Highland Golden Vlog",
            category = "Vlog",
            durationLabel = "00:10",
            aspectRatio = AspectRatioOption.PORTRAIT_9_16,
            drawableResName = "img_template_vlog_1795951740566",
            description = "Warm golden hour LUT, vlog script typography, and clean travel pacing for Reels & Shorts.",
            document = TimelineDocument(
                aspectRatio = AspectRatioOption.PORTRAIT_9_16,
                resolution = ExportResolution.FHD_1080P,
                fps = ExportFps.FPS_30,
                videoClips = listOf(
                    VideoClip(
                        uri = "",
                        displayName = "Highland Sunrise",
                        isImage = true,
                        drawableResName = "img_template_vlog_1795951740566",
                        sourceDurationMs = 5500L,
                        trimStartMs = 0L,
                        trimEndMs = 5500L,
                        colorGrading = ColorGrading(
                            filterPreset = FilterPreset.WARM_GOLDEN,
                            brightness = 0.06f,
                            temperature = 0.2f
                        ),
                        effectType = EffectType.LIGHT_LEAK,
                        effectIntensity = 0.35f,
                        transitionIn = TransitionType.DISSOLVE
                    ),
                    VideoClip(
                        uri = "",
                        displayName = "City Dusk Cut",
                        isImage = true,
                        drawableResName = "img_template_cinematic_1795951740608",
                        sourceDurationMs = 4500L,
                        trimStartMs = 0L,
                        trimEndMs = 4500L,
                        colorGrading = ColorGrading(filterPreset = FilterPreset.FADE_FILM),
                        transitionIn = TransitionType.SLIDE_LEFT
                    )
                ),
                textOverlays = listOf(
                    TextOverlay(
                        text = "Golden Horizons",
                        timelineStartMs = 300L,
                        durationMs = 4800L,
                        font = TextFontOption.PACIFICO,
                        fontSizeSp = 34f,
                        colorArgb = 0xFFFFE082L,
                        backgroundColorArgb = 0x550A0D12L,
                        posX = 0.5f,
                        posY = 0.26f,
                        animation = TextAnimationType.POP
                    )
                ),
                stickerOverlays = listOf(
                    StickerOverlay(
                        symbol = "✨",
                        label = "Spark",
                        timelineStartMs = 600L,
                        durationMs = 4000L,
                        posX = 0.78f,
                        posY = 0.22f,
                        scale = 1.15f
                    )
                )
            )
        ),
        StudioTemplate(
            id = "tpl_neon_beats",
            title = "Neon Beat Sync",
            category = "Beat Sync",
            durationLabel = "00:09",
            aspectRatio = AspectRatioOption.PORTRAIT_9_16,
            drawableResName = "img_template_neon_1795951741006",
            description = "High-energy cyber prism visuals with punchy flash cuts and kinetic headlines.",
            document = TimelineDocument(
                aspectRatio = AspectRatioOption.PORTRAIT_9_16,
                resolution = ExportResolution.FHD_1080P,
                fps = ExportFps.FPS_60,
                videoClips = listOf(
                    VideoClip(
                        uri = "",
                        displayName = "Prism Intro",
                        isImage = true,
                        drawableResName = "img_template_neon_1795951741006",
                        sourceDurationMs = 3000L,
                        trimStartMs = 0L,
                        trimEndMs = 3000L,
                        colorGrading = ColorGrading(filterPreset = FilterPreset.CYBER_NEON),
                        effectType = EffectType.GLITCH,
                        effectIntensity = 0.5f,
                        transitionIn = TransitionType.ZOOM_IN
                    ),
                    VideoClip(
                        uri = "",
                        displayName = "Street Drop",
                        isImage = true,
                        drawableResName = "img_template_cinematic_1795951740608",
                        sourceDurationMs = 3000L,
                        trimStartMs = 0L,
                        trimEndMs = 3000L,
                        colorGrading = ColorGrading(filterPreset = FilterPreset.TEAL_ORANGE),
                        effectType = EffectType.CHROMATIC,
                        effectIntensity = 0.45f,
                        transitionIn = TransitionType.GLITCH_CUT
                    ),
                    VideoClip(
                        uri = "",
                        displayName = "Peak Outro",
                        isImage = true,
                        drawableResName = "img_template_vlog_1795951740566",
                        sourceDurationMs = 3000L,
                        trimStartMs = 0L,
                        trimEndMs = 3000L,
                        colorGrading = ColorGrading(filterPreset = FilterPreset.WARM_GOLDEN),
                        transitionIn = TransitionType.ZOOM_IN
                    )
                ),
                textOverlays = listOf(
                    TextOverlay(
                        text = "DROP THE BEAT",
                        timelineStartMs = 200L,
                        durationMs = 2600L,
                        font = TextFontOption.BEBAS_NEUE,
                        fontSizeSp = 38f,
                        colorArgb = 0xFF00E5FFL,
                        backgroundColorArgb = 0xAA0A0D12L,
                        posX = 0.5f,
                        posY = 0.50f,
                        animation = TextAnimationType.BOUNCE
                    )
                )
            )
        )
    )
}
