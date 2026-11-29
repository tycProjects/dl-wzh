package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.data.ExportHistoryEntity
import com.example.data.ProjectEntity
import com.example.data.ProjectRepository
import com.example.data.StudioPreferences
import com.example.data.StudioSettings
import com.example.data.VeloCutDatabase
import com.example.engine.MediaProcessor
import com.example.model.AspectRatioOption
import com.example.model.ColorGrading
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.FilterPreset
import com.example.model.StudioTemplate
import com.example.model.TextAnimationType
import com.example.model.TextFontOption
import com.example.model.TextOverlay
import com.example.model.TimelineDocument
import com.example.model.TransitionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val db = VeloCutDatabase.getInstance(application)
    val repository = ProjectRepository(db.projectDao(), db.exportHistoryDao(), db.mediaAssetDao())
    val mediaProcessor = MediaProcessor(application)
    private val preferences = StudioPreferences(application)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isCreatingProject = MutableStateFlow(false)
    val isCreatingProject: StateFlow<Boolean> = _isCreatingProject.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(mediaProcessor.getCacheSizeBytes())
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    val settings: StateFlow<StudioSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StudioSettings()
    )

    val projects: StateFlow<List<ProjectEntity>> = combine(
        repository.projects,
        _searchQuery
    ) { list, query ->
        if (query.isBlank()) list
        else list.filter { it.title.contains(query, ignoreCase = true) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val exports: StateFlow<List<ExportHistoryEntity>> = repository.exports.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val templates: List<StudioTemplate> = repository.getOfflineTemplates()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun createProjectFromUris(
        uris: List<Uri>,
        autoCutStyle: Boolean = false,
        onCreated: (String) -> Unit
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isCreatingProject.value = true
            try {
                val clips = uris.mapIndexed { idx, uri ->
                    val imported = mediaProcessor.importVisualMedia(uri)
                    if (autoCutStyle) {
                        imported.copy(
                            trimEndMs = minOf(imported.sourceDurationMs, 3500L).coerceAtLeast(1000L),
                            colorGrading = ColorGrading(filterPreset = FilterPreset.TEAL_ORANGE),
                            transitionIn = if (idx == 0) TransitionType.DIP_BLACK else TransitionType.DISSOLVE
                        )
                    } else imported
                }
                val stamp = SimpleDateFormat("MMM dd HH:mm", Locale.US).format(Date())
                val title = if (autoCutStyle) "AutoCut $stamp" else "Edit $stamp"
                val curSettings = settings.value
                val doc = TimelineDocument(
                    aspectRatio = AspectRatioOption.PORTRAIT_9_16,
                    resolution = curSettings.defaultResolution,
                    fps = curSettings.defaultFps,
                    videoClips = clips,
                    textOverlays = if (autoCutStyle) listOf(
                        TextOverlay(
                            text = "MY STORY",
                            timelineStartMs = 300L,
                            durationMs = 2600L,
                            font = TextFontOption.BEBAS_NEUE,
                            fontSizeSp = 34f,
                            animation = TextAnimationType.POP
                        )
                    ) else emptyList()
                )
                val saved = repository.saveProject(title = title, document = doc)
                refreshCacheSize()
                onCreated(saved.id)
            } finally {
                _isCreatingProject.value = false
            }
        }
    }

    fun createProjectFromTemplate(template: StudioTemplate, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _isCreatingProject.value = true
            try {
                val saved = repository.saveProject(
                    title = template.title,
                    document = template.document
                )
                onCreated(saved.id)
            } finally {
                _isCreatingProject.value = false
            }
        }
    }

    fun createBlankProject(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val stamp = SimpleDateFormat("MMM dd HH:mm", Locale.US).format(Date())
            val saved = repository.saveProject(
                title = "Studio $stamp",
                document = TimelineDocument(
                    resolution = settings.value.defaultResolution,
                    fps = settings.value.defaultFps
                )
            )
            onCreated(saved.id)
        }
    }

    fun duplicateProject(id: String) {
        viewModelScope.launch { repository.duplicateProject(id) }
    }

    fun renameProject(id: String, title: String) {
        viewModelScope.launch { repository.renameProject(id, title) }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { repository.deleteProject(id) }
    }

    fun deleteExport(id: String) {
        viewModelScope.launch { repository.deleteExport(id) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { preferences.setLanguage(lang) }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { preferences.setDarkTheme(dark) }
    }

    fun setDefaultResolution(res: ExportResolution) {
        viewModelScope.launch { preferences.setDefaultResolution(res) }
    }

    fun setDefaultFps(fps: ExportFps) {
        viewModelScope.launch { preferences.setDefaultFps(fps) }
    }

    fun clearCache() {
        mediaProcessor.clearThumbnailCache()
        refreshCacheSize()
    }

    fun refreshCacheSize() {
        _cacheSizeBytes.value = mediaProcessor.getCacheSizeBytes()
    }
}
