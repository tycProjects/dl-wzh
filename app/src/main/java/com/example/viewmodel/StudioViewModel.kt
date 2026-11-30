package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.CompositionPlayer
import com.example.data.AppDatabase
import com.example.data.MediaStorageHelper
import com.example.data.ProjectRepository
import com.example.media.CharacterCutoutProcessor
import com.example.media.ExportManager
import com.example.media.PlayerSessionManager
import com.example.media.VoiceOverRecorder
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackItem
import com.example.model.CanvasBackgroundMode
import com.example.model.ClipAnimation
import com.example.model.ColorFilterPreset
import com.example.model.ExportBitrate
import com.example.model.ExportFrameRate
import com.example.model.ExportResolution
import com.example.model.OverlayAnimation
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.PipShape
import com.example.model.StickerKind
import com.example.model.VideoClip
import com.example.model.VideoEffectPreset
import com.example.model.VideoProject
import com.example.model.VideoTemplatePreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class EditorToolTab(val labelBn: String, val labelEn: String) {
    MEDIA("মিডিয়া", "Media"),
    AUDIO("অডিও", "Audio"),
    TEXT("টেক্সট", "Text"),
    STICKER("স্টিকার", "Sticker"),
    EFFECT("ইফেক্ট", "Effect"),
    ANIMATION("ট্রানজিশন", "Motion"),
    FILTER("ফিল্টার", "Filter"),
    CUTOUT("কাটআউট", "Cutout"),
    PIP("PIP", "PIP"),
    SETTING("সেটিং", "Settings")
}

sealed class ExportState {
    data object Idle : ExportState()
    data class Exporting(val progressPercent: Int) : ExportState()
    data class Success(
        val outputPath: String,
        val galleryUriString: String?,
        val fileSizeBytes: Long
    ) : ExportState()
    data class Error(val message: String) : ExportState()
}

data class AppSettingsState(
    val isDarkTheme: Boolean = true,
    val isBanglaLanguage: Boolean = true,
    val autoSaveEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val storageBytes: Long = 0L
)

data class EditorUiState(
    val project: VideoProject = VideoProject(),
    val selectedClipId: String? = null,
    val selectedAudioId: String? = null,
    val selectedOverlayId: String? = null,
    val activeTab: EditorToolTab = EditorToolTab.MEDIA,
    val pendingTemplate: VideoTemplatePreset? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val isImporting: Boolean = false,
    val isProcessingCutout: Boolean = false,
    val isRecordingVoiceOver: Boolean = false,
    val voiceOverElapsedMs: Long = 0L,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val playerError: String? = null,
    val exportState: ExportState = ExportState.Idle,
    val statusMessage: String? = null
) {
    val selectedClip: VideoClip?
        get() = project.clips.firstOrNull { it.id == selectedClipId } ?: project.clips.firstOrNull()

    val selectedAudio: AudioTrackItem?
        get() = project.audioTracks.firstOrNull { it.id == selectedAudioId } ?: project.audioTracks.firstOrNull()

    val selectedOverlay: OverlayItem?
        get() = project.overlays.firstOrNull { it.id == selectedOverlayId }
}

@OptIn(UnstableApi::class)
class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("deshi_edit_prefs", Context.MODE_PRIVATE)
    private val db = AppDatabase.getInstance(application)
    private val repository = ProjectRepository(db.projectDao())
    val mediaHelper = MediaStorageHelper(application)
    private val voiceRecorder = VoiceOverRecorder(application)

    val allProjects: StateFlow<List<VideoProject>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _appSettings = MutableStateFlow(loadPersistedSettings())
    val appSettings: StateFlow<AppSettingsState> = _appSettings.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private var voiceTimerJob: Job? = null
    private val undoStack = ArrayDeque<VideoProject>()
    private val redoStack = ArrayDeque<VideoProject>()

    private val playerManager = PlayerSessionManager(
        context = application,
        scope = viewModelScope,
        onIsPlayingChanged = { playing -> _editorState.update { it.copy(isPlaying = playing) } },
        onPositionChanged = { pos -> _editorState.update { it.copy(currentPositionMs = pos) } },
        onError = { err -> _editorState.update { it.copy(playerError = err) } }
    )

    private val exportManager = ExportManager(
        context = application,
        mediaHelper = mediaHelper,
        scope = viewModelScope,
        onStateChanged = { st -> _editorState.update { it.copy(exportState = st) } },
        onExportCompleted = { path ->
            updateProject(rebuild = false, recordHistory = false) { it.copy(lastExportedPath = path) }
            refreshStorageUsage()
        }
    )

    init {
        refreshStorageUsage()
    }

    private fun loadPersistedSettings(): AppSettingsState = AppSettingsState(
        isDarkTheme = prefs.getBoolean("is_dark_theme", true),
        isBanglaLanguage = prefs.getBoolean("is_bangla", true),
        autoSaveEnabled = prefs.getBoolean("auto_save", true),
        notificationsEnabled = prefs.getBoolean("notifications", true)
    )

    private fun saveSettings(s: AppSettingsState) {
        prefs.edit()
            .putBoolean("is_dark_theme", s.isDarkTheme)
            .putBoolean("is_bangla", s.isBanglaLanguage)
            .putBoolean("auto_save", s.autoSaveEnabled)
            .putBoolean("notifications", s.notificationsEnabled)
            .apply()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            val bytes = mediaHelper.calculateStorageUsageBytes()
            _appSettings.update { it.copy(storageBytes = bytes) }
        }
    }

    fun toggleTheme() {
        _appSettings.update { it.copy(isDarkTheme = !it.isDarkTheme).also(::saveSettings) }
    }

    fun toggleLanguage() {
        _appSettings.update { it.copy(isBanglaLanguage = !it.isBanglaLanguage).also(::saveSettings) }
    }

    fun toggleAutoSave() {
        _appSettings.update { it.copy(autoSaveEnabled = !it.autoSaveEnabled).also(::saveSettings) }
    }

    fun toggleNotifications() {
        _appSettings.update { it.copy(notificationsEnabled = !it.notificationsEnabled).also(::saveSettings) }
    }

    fun clearExportCache() {
        viewModelScope.launch {
            val remaining = mediaHelper.clearExportCache()
            _appSettings.update { it.copy(storageBytes = remaining) }
        }
    }

    fun createNewProject(
        title: String = "নতুন প্রজেক্ট",
        aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
        initialTab: EditorToolTab = EditorToolTab.MEDIA,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            undoStack.clear(); redoStack.clear()
            val newProject = VideoProject(title = title.ifBlank { "নতুন প্রজেক্ট" }, aspectRatio = aspectRatio)
            repository.saveProject(newProject)
            _editorState.value = EditorUiState(project = newProject, activeTab = initialTab)
            onCreated(newProject.id)
        }
    }

    fun createProjectFromTemplate(template: VideoTemplatePreset, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            undoStack.clear(); redoStack.clear()
            val starterOverlay = OverlayItem(
                type = OverlayType.TEXT,
                text = template.starterText,
                textColorArgb = template.textColorArgb,
                backgroundColorArgb = template.bgColorArgb,
                fontSizeSp = 30f,
                startTimeMs = 0L,
                endTimeMs = 4000L,
                animation = template.overlayAnim
            )
            val newProject = VideoProject(
                title = template.titleBn,
                aspectRatio = template.aspectRatio,
                overlays = listOf(starterOverlay)
            )
            repository.saveProject(newProject)
            _editorState.value = EditorUiState(
                project = newProject,
                selectedOverlayId = starterOverlay.id,
                activeTab = EditorToolTab.MEDIA,
                pendingTemplate = template,
                statusMessage = "'${template.titleBn}' টেমপ্লেট তৈরি হয়েছে! এখন ভিডিও যোগ করুন"
            )
            onCreated(newProject.id)
        }
    }

    fun openProject(projectId: String, initialTab: EditorToolTab? = null) {
        viewModelScope.launch {
            val sameProject = _editorState.value.project.id == projectId
            if (!sameProject) { undoStack.clear(); redoStack.clear() }
            val loaded = repository.getProject(projectId) ?: VideoProject(id = projectId)
            _editorState.value = EditorUiState(
                project = loaded,
                selectedClipId = loaded.clips.firstOrNull()?.id,
                selectedAudioId = loaded.audioTracks.firstOrNull()?.id,
                selectedOverlayId = loaded.overlays.firstOrNull()?.id,
                activeTab = initialTab ?: _editorState.value.activeTab,
                pendingTemplate = if (sameProject) _editorState.value.pendingTemplate else null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
            playerManager.rebuild(loaded, 0L, autoPlay = false)
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            refreshStorageUsage()
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_editorState.value.project)
        _editorState.update {
            it.copy(
                project = prev,
                selectedClipId = prev.clips.firstOrNull()?.id,
                selectedAudioId = prev.audioTracks.firstOrNull()?.id,
                selectedOverlayId = prev.overlays.firstOrNull()?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        saveAndRebuild()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_editorState.value.project)
        _editorState.update {
            it.copy(
                project = next,
                selectedClipId = next.clips.firstOrNull()?.id,
                selectedAudioId = next.audioTracks.firstOrNull()?.id,
                selectedOverlayId = next.overlays.firstOrNull()?.id,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        saveAndRebuild()
    }

    fun ensurePlayer(): CompositionPlayer {
        val p = playerManager.ensurePlayer()
        playerManager.rebuild(_editorState.value.project, _editorState.value.currentPositionMs, autoPlay = false)
        return p
    }

    fun releasePlayer() {
        voiceTimerJob?.cancel()
        voiceRecorder.stopAndDiscard()
        playerManager.release()
    }

    fun togglePlayPause() = playerManager.togglePlayPause(_editorState.value.project, _editorState.value.currentPositionMs)
    fun pausePlayback() = playerManager.pause()
    fun seekTo(positionMs: Long) = playerManager.seekTo(positionMs, _editorState.value.project.totalDurationMs)
    fun setActiveTab(tab: EditorToolTab) { _editorState.update { it.copy(activeTab = tab) } }
    fun clearStatusMessage() { _editorState.update { it.copy(statusMessage = null, playerError = null) } }
    fun showMessage(msg: String) { _editorState.update { it.copy(statusMessage = msg) } }

    fun addVisualMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _editorState.update { it.copy(isImporting = true) }
            val importedRaw = uris.mapNotNull { mediaHelper.importVisualMedia(it) }
            if (importedRaw.isEmpty()) {
                _editorState.update { it.copy(isImporting = false, statusMessage = "ভিডিও বা ছবি ইম্পোর্ট করা যায়নি") }
                return@launch
            }
            val tpl = _editorState.value.pendingTemplate
            val imported = if (tpl != null) {
                importedRaw.map { it.copy(filter = tpl.filter, effect = tpl.effect, animation = tpl.animation) }
            } else importedRaw
            updateProject(rebuild = true) { proj -> proj.copy(clips = proj.clips + imported) }
            _editorState.update {
                it.copy(
                    isImporting = false,
                    pendingTemplate = null,
                    selectedClipId = imported.first().id,
                    statusMessage = "${imported.size}টি ক্লিপ যোগ করা হয়েছে"
                )
            }
            refreshStorageUsage()
        }
    }

    fun selectClip(clipId: String?) { _editorState.update { it.copy(selectedClipId = clipId) } }

    fun moveClip(clipId: String, delta: Int) {
        updateProject(rebuild = true) { proj ->
            val list = proj.clips.toMutableList()
            val idx = list.indexOfFirst { it.id == clipId }
            val target = idx + delta
            if (idx >= 0 && target in list.indices) list.add(target, list.removeAt(idx))
            proj.copy(clips = list)
        }
    }

    fun duplicateClip(clipId: String) {
        updateProject(rebuild = true) { proj ->
            val idx = proj.clips.indexOfFirst { it.id == clipId }
            if (idx < 0) return@updateProject proj
            val copyClip = proj.clips[idx].copy(id = UUID.randomUUID().toString())
            proj.copy(clips = proj.clips.toMutableList().apply { add(idx + 1, copyClip) })
        }
    }

    fun deleteClip(clipId: String) {
        updateProject(rebuild = true) { proj -> proj.copy(clips = proj.clips.filterNot { it.id == clipId }) }
        _editorState.update { st ->
            st.copy(selectedClipId = if (st.selectedClipId == clipId) st.project.clips.firstOrNull()?.id else st.selectedClipId)
        }
    }

    fun splitSelectedClipAtPlayhead() {
        val state = _editorState.value
        val playhead = state.currentPositionMs
        var acc = 0L; var targetIndex = -1; var offsetInClip = 0L
        for ((index, clip) in state.project.clips.withIndex()) {
            val dur = clip.effectiveDurationMs
            if (playhead >= acc && playhead < acc + dur) {
                targetIndex = index; offsetInClip = playhead - acc; break
            }
            acc += dur
        }
        if (targetIndex < 0) {
            showMessage("স্প্লিট করতে প্লেহেডটি কোনো ক্লিপের মাঝখানে রাখুন"); return
        }
        val clip = state.project.clips[targetIndex]
        val splitPointMs = clip.trimStartMs + (offsetInClip * clip.speed).toLong()
        if (splitPointMs - clip.trimStartMs < 350L || clip.trimEndMs - splitPointMs < 350L) {
            showMessage("ক্লিপের প্রান্ত থেকে অন্তত ০.৪ সেকেন্ড দূরে স্প্লিট করুন"); return
        }
        val firstHalf = clip.copy(trimEndMs = splitPointMs)
        val secondHalf = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = splitPointMs)
        updateProject(rebuild = true) { proj ->
            val updated = proj.clips.toMutableList()
            updated.removeAt(targetIndex)
            updated.add(targetIndex, firstHalf)
            updated.add(targetIndex + 1, secondHalf)
            proj.copy(clips = updated)
        }
        _editorState.update { it.copy(selectedClipId = secondHalf.id, statusMessage = "ক্লিপ সফলভাবে স্প্লিট হয়েছে") }
    }

    fun createFreezeFrameAtPlayhead() {
        val clip = _editorState.value.selectedClip ?: return
        if (clip.isImage) { duplicateClip(clip.id); return }
        viewModelScope.launch {
            val freeze = mediaHelper.captureFreezeFrame(clip.filePath, clip.trimStartMs + 500L, "ফ্রিজ ফ্রেম")
            if (freeze == null) {
                showMessage("ফ্রিজ ফ্রেম তৈরি করা যায়নি"); return@launch
            }
            updateProject(rebuild = true) { proj ->
                val idx = proj.clips.indexOfFirst { it.id == clip.id }.coerceAtLeast(0)
                val list = proj.clips.toMutableList().apply { add((idx + 1).coerceAtMost(size), freeze) }
                proj.copy(clips = list)
            }
            _editorState.update { it.copy(selectedClipId = freeze.id, statusMessage = "ফ্রিজ ফ্রেম ছবি যোগ হয়েছে") }
        }
    }

    fun extractAudioFromSelectedClip() {
        val clip = _editorState.value.selectedClip ?: return
        if (clip.isImage) { showMessage("ছবিতে অডিও নেই"); return }
        viewModelScope.launch {
            _editorState.update { it.copy(isImporting = true) }
            val extracted = mediaHelper.extractAudioFromVideo(clip.filePath, "${clip.displayName} (অডিও)")
            if (extracted == null) {
                _editorState.update { it.copy(isImporting = false, statusMessage = "এই ভিডিওতে অডিও ট্র্যাক নেই") }
                return@launch
            }
            updateProject(rebuild = true) { proj ->
                proj.copy(
                    clips = proj.clips.map { if (it.id == clip.id) it.copy(isMuted = true) else it },
                    audioTracks = proj.audioTracks + extracted
                )
            }
            _editorState.update {
                it.copy(isImporting = false, selectedAudioId = extracted.id, activeTab = EditorToolTab.AUDIO, statusMessage = "ভিডিও থেকে অডিও আলাদা করা হয়েছে")
            }
        }
    }

    fun updateClipTrim(clipId: String, trimStartMs: Long, trimEndMs: Long, rebuildNow: Boolean = true) {
        updateProject(rebuild = rebuildNow, recordHistory = rebuildNow) { proj ->
            proj.copy(
                clips = proj.clips.map { clip ->
                    if (clip.id == clipId) {
                        if (clip.isImage) {
                            val safeDur = trimEndMs.coerceIn(500L, 300_000L)
                            clip.copy(sourceDurationMs = safeDur, trimStartMs = 0L, trimEndMs = safeDur)
                        } else {
                            val safeStart = trimStartMs.coerceIn(0L, (clip.sourceDurationMs - 400L).coerceAtLeast(0L))
                            val safeEnd = trimEndMs.coerceIn(safeStart + 400L, clip.sourceDurationMs)
                            clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
                        }
                    } else clip
                }
            )
        }
    }

    fun updateClipOpacity(clipId: String, opacity: Float) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(opacity = opacity.coerceIn(0f, 1f)) else it })
        }
    }

    fun updateClipAdjustments(clipId: String, brightness: Float, contrast: Float, saturation: Float, vignette: Float) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map {
                    if (it.id == clipId) it.copy(
                        brightness = brightness.coerceIn(-0.45f, 0.45f),
                        contrast = contrast.coerceIn(0.45f, 1.8f),
                        saturation = saturation.coerceIn(0f, 2f),
                        vignette = vignette.coerceIn(0f, 1f)
                    ) else it
                }
            )
        }
    }

    fun toggleClipFlipH(clipId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(isFlippedH = !it.isFlippedH) else it })
        }
    }

    fun updateClipCutoutOrChroma(clipId: String, transform: (VideoClip) -> VideoClip) {
        val currentClip = _editorState.value.project.clips.firstOrNull { it.id == clipId } ?: return
        val updated = transform(currentClip)
        if (!updated.isImage) {
            updateProject(rebuild = true) { proj ->
                proj.copy(clips = proj.clips.map { if (it.id == clipId) updated else it })
            }
            return
        }
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessingCutout = true) }
            val processedPath = CharacterCutoutProcessor.processImageCutoutAndChroma(
                context = getApplication(),
                sourcePath = updated.filePath,
                chromaKeyEnabled = updated.chromaKeyEnabled,
                chromaKeyColorArgb = updated.chromaKeyColorArgb,
                chromaSimilarity = updated.chromaKeySimilarity,
                chromaSmoothness = updated.chromaKeySmoothness,
                cutoutEnabled = updated.cutoutEnabled,
                cutoutSensitivity = updated.cutoutSensitivity,
                bgMode = updated.cutoutBgMode,
                bgColor1Argb = updated.cutoutBgColorArgb,
                bgColor2Argb = updated.cutoutBgSecondaryColorArgb,
                bgImagePath = updated.cutoutBgImagePath
            )
            updateProject(rebuild = true) { proj ->
                proj.copy(clips = proj.clips.map { if (it.id == clipId) updated.copy(cutoutProcessedPath = processedPath) else it })
            }
            _editorState.update { it.copy(isProcessingCutout = false) }
        }
    }

    fun setClipCutoutBgImage(clipId: String, uri: Uri) {
        viewModelScope.launch {
            val path = mediaHelper.importOverlayImage(uri) ?: return@launch
            updateClipCutoutOrChroma(clipId) {
                it.copy(
                    cutoutEnabled = if (!it.chromaKeyEnabled) true else it.cutoutEnabled,
                    cutoutBgMode = com.example.model.CutoutBgMode.IMAGE,
                    cutoutBgImagePath = path
                )
            }
        }
    }

    fun updatePipCutoutOrChroma(overlayId: String, transform: (OverlayItem) -> OverlayItem) {
        val current = _editorState.value.project.overlays.firstOrNull { it.id == overlayId } ?: return
        val updated = transform(current)
        if (updated.type != OverlayType.IMAGE || updated.imagePath.isNullOrBlank()) {
            updateOverlay(overlayId) { updated }
            return
        }
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessingCutout = true) }
            val processed = CharacterCutoutProcessor.processImageCutoutAndChroma(
                context = getApplication(),
                sourcePath = updated.imagePath,
                chromaKeyEnabled = updated.chromaKeyEnabled,
                chromaKeyColorArgb = updated.chromaKeyColorArgb,
                chromaSimilarity = updated.chromaKeySimilarity,
                chromaSmoothness = updated.chromaKeySmoothness,
                cutoutEnabled = updated.cutoutEnabled,
                cutoutSensitivity = updated.cutoutSensitivity,
                bgMode = updated.cutoutBgMode,
                bgColor1Argb = updated.cutoutBgColorArgb,
                bgColor2Argb = updated.cutoutBgColorArgb,
                bgImagePath = null
            )
            updateOverlay(overlayId) { updated.copy(cutoutProcessedPath = processed) }
            _editorState.update { it.copy(isProcessingCutout = false) }
        }
    }

    fun updateClipVolume(clipId: String, volume: Float, isMuted: Boolean) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(volume = volume.coerceIn(0f, 1.5f), isMuted = isMuted) else it })
        }
    }

    fun toggleAllClipsMute() {
        val clips = _editorState.value.project.clips
        if (clips.isEmpty()) return
        val targetMute = !clips.all { it.isMuted }
        updateProject(rebuild = true) { proj -> proj.copy(clips = proj.clips.map { it.copy(isMuted = targetMute) }) }
        showMessage(if (targetMute) "সব ভিডিও ক্লিপ মিউট করা হয়েছে" else "ভিডিও সাউন্ড চালু করা হয়েছে")
    }

    fun updateClipSpeed(clipId: String, speed: Float) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(speed = speed.coerceIn(0.25f, 3.0f)) else it })
        }
    }

    fun rotateClip(clipId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f) else it })
        }
    }

    fun updateClipAnimation(clipId: String, animation: ClipAnimation) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(animation = animation) else it })
        }
    }

    fun updateClipEffect(clipId: String, effect: VideoEffectPreset) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(effect = effect) else it })
        }
    }

    fun applyEffectToAllClips(effect: VideoEffectPreset) {
        updateProject(rebuild = true) { proj -> proj.copy(clips = proj.clips.map { it.copy(effect = effect) }) }
        showMessage("সব ক্লিপে '${effect.labelBn}' ইফেক্ট প্রয়োগ হয়েছে")
    }

    fun updateClipFilter(clipId: String, filter: ColorFilterPreset) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(filter = filter) else it })
        }
    }

    fun applyFilterToAllClips(filter: ColorFilterPreset) {
        updateProject(rebuild = true) { proj -> proj.copy(clips = proj.clips.map { it.copy(filter = filter) }) }
        showMessage("সব ক্লিপে '${filter.labelBn}' ফিল্টার প্রয়োগ হয়েছে")
    }

    fun addAudioTrack(uri: Uri) {
        viewModelScope.launch {
            _editorState.update { it.copy(isImporting = true) }
            val imported = mediaHelper.importAudio(uri)
            if (imported == null) {
                _editorState.update { it.copy(isImporting = false, statusMessage = "অডিও ফাইল লোড করা যায়নি") }
                return@launch
            }
            updateProject(rebuild = true) { proj -> proj.copy(audioTracks = proj.audioTracks + imported) }
            _editorState.update {
                it.copy(isImporting = false, selectedAudioId = imported.id, activeTab = EditorToolTab.AUDIO, statusMessage = "অডিও ট্র্যাক যোগ করা হয়েছে")
            }
            refreshStorageUsage()
        }
    }

    fun startVoiceOverRecording() {
        pausePlayback()
        if (!voiceRecorder.startRecording()) {
            showMessage("মাইক্রোফোন রেকর্ডিং শুরু করা যায়নি"); return
        }
        _editorState.update { it.copy(isRecordingVoiceOver = true, voiceOverElapsedMs = 0L) }
        voiceTimerJob?.cancel()
        voiceTimerJob = viewModelScope.launch {
            val start = System.currentTimeMillis()
            while (isActive && _editorState.value.isRecordingVoiceOver) {
                _editorState.update { it.copy(voiceOverElapsedMs = System.currentTimeMillis() - start) }
                delay(100L)
            }
        }
    }

    fun stopAndAttachVoiceOver() {
        voiceTimerJob?.cancel(); voiceTimerJob = null
        val file = voiceRecorder.stopRecording()
        _editorState.update { it.copy(isRecordingVoiceOver = false, voiceOverElapsedMs = 0L) }
        if (file == null) { showMessage("ভয়েস ওভার সেভ করা যায়নি"); return }
        viewModelScope.launch {
            val track = mediaHelper.importLocalAudioFile(file, "ভয়েস ওভার ${_editorState.value.project.audioTracks.size + 1}")
            if (track != null) {
                updateProject(rebuild = true) { proj -> proj.copy(audioTracks = proj.audioTracks + track) }
                _editorState.update { it.copy(selectedAudioId = track.id, activeTab = EditorToolTab.AUDIO, statusMessage = "ভয়েস ওভার অডিও ট্র্যাকে যোগ হয়েছে") }
            }
        }
    }

    fun cancelVoiceOverRecording() {
        voiceTimerJob?.cancel(); voiceTimerJob = null
        voiceRecorder.stopAndDiscard()
        _editorState.update { it.copy(isRecordingVoiceOver = false, voiceOverElapsedMs = 0L) }
    }

    fun selectAudio(audioId: String?) { _editorState.update { it.copy(selectedAudioId = audioId) } }

    fun updateAudioTrim(audioId: String, trimStartMs: Long, trimEndMs: Long) {
        updateProject(rebuild = true) { proj ->
            proj.copy(audioTracks = proj.audioTracks.map { tr ->
                if (tr.id == audioId) {
                    val s = trimStartMs.coerceIn(0L, (tr.sourceDurationMs - 500L).coerceAtLeast(0L))
                    val e = trimEndMs.coerceIn(s + 500L, tr.sourceDurationMs)
                    tr.copy(trimStartMs = s, trimEndMs = e)
                } else tr
            })
        }
    }

    fun updateAudioVolume(audioId: String, volume: Float, isMuted: Boolean) {
        updateProject(rebuild = true) { proj ->
            proj.copy(audioTracks = proj.audioTracks.map { tr ->
                if (tr.id == audioId) tr.copy(volume = volume.coerceIn(0f, 1.5f), isMuted = isMuted) else tr
            })
        }
    }

    fun updateAudioFades(audioId: String, fadeInMs: Long, fadeOutMs: Long) {
        updateProject(rebuild = true) { proj ->
            proj.copy(audioTracks = proj.audioTracks.map { tr ->
                if (tr.id == audioId) tr.copy(fadeInMs = fadeInMs.coerceIn(0L, 4000L), fadeOutMs = fadeOutMs.coerceIn(0L, 4000L)) else tr
            })
        }
    }

    fun toggleAudioLoop(audioId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(audioTracks = proj.audioTracks.map { if (it.id == audioId) it.copy(loopToFill = !it.loopToFill) else it })
        }
    }

    fun deleteAudio(audioId: String) {
        updateProject(rebuild = true) { proj -> proj.copy(audioTracks = proj.audioTracks.filterNot { it.id == audioId }) }
        _editorState.update { st ->
            st.copy(selectedAudioId = if (st.selectedAudioId == audioId) st.project.audioTracks.firstOrNull()?.id else st.selectedAudioId)
        }
    }

    fun addTextOverlay(
        text: String, textColorArgb: Long, bgColorArgb: Long, fontSizeSp: Float,
        animation: OverlayAnimation, isBold: Boolean = true, isItalic: Boolean = false,
        isUnderline: Boolean = false, textAlign: Int = 1, hasShadow: Boolean = true,
        hasGlow: Boolean = false, glowColorArgb: Long = 0xFF00E676, glowRadius: Float = 20f,
        hasStroke: Boolean = false, strokeColorArgb: Long = 0xFF000000
    ) {
        val state = _editorState.value
        val total = state.project.totalDurationMs.coerceAtLeast(4000L)
        val start = state.currentPositionMs.coerceIn(0L, (total - 1000L).coerceAtLeast(0L))
        val end = (start + 3500L).coerceAtMost(total)
        val item = OverlayItem(
            type = OverlayType.TEXT, text = text.ifBlank { "Deshi Edit" },
            textColorArgb = textColorArgb, backgroundColorArgb = bgColorArgb,
            fontSizeSp = fontSizeSp, hasShadow = hasShadow, hasGlow = hasGlow,
            glowColorArgb = glowColorArgb, glowRadius = glowRadius,
            hasStroke = hasStroke, strokeColorArgb = strokeColorArgb,
            isBold = isBold, isItalic = isItalic, isUnderline = isUnderline,
            textAlign = textAlign, startTimeMs = start, endTimeMs = end.coerceAtLeast(start + 800L),
            animation = animation
        )
        updateProject(rebuild = true) { proj -> proj.copy(overlays = proj.overlays + item) }
        _editorState.update { it.copy(selectedOverlayId = item.id, activeTab = EditorToolTab.TEXT, statusMessage = "টেক্সট ওভারলে যোগ করা হয়েছে") }
    }

    fun addImageOverlay(uri: Uri, pipShape: PipShape = PipShape.ROUNDED) {
        viewModelScope.launch {
            _editorState.update { it.copy(isImporting = true) }
            val imagePath = mediaHelper.importOverlayImage(uri)
            if (imagePath == null) {
                _editorState.update { it.copy(isImporting = false, statusMessage = "PIP ছবি যোগ করা যায়নি") }; return@launch
            }
            val total = _editorState.value.project.totalDurationMs.coerceAtLeast(4000L)
            val start = _editorState.value.currentPositionMs.coerceIn(0L, (total - 1000L).coerceAtLeast(0L))
            val item = OverlayItem(
                type = OverlayType.IMAGE, imagePath = imagePath, pipShape = pipShape,
                centerX = 0.72f, centerY = 0.72f, scale = 0.72f,
                startTimeMs = start, endTimeMs = (start + 4000L).coerceAtMost(total).coerceAtLeast(start + 800L),
                animation = OverlayAnimation.POP_BOUNCE
            )
            updateProject(rebuild = true) { proj -> proj.copy(overlays = proj.overlays + item) }
            _editorState.update { it.copy(isImporting = false, selectedOverlayId = item.id, activeTab = EditorToolTab.PIP, statusMessage = "PIP ওভারলে যোগ করা হয়েছে") }
        }
    }

    fun addStickerOverlay(kind: StickerKind) {
        val total = _editorState.value.project.totalDurationMs.coerceAtLeast(4000L)
        val start = _editorState.value.currentPositionMs.coerceIn(0L, (total - 1000L).coerceAtLeast(0L))
        val item = OverlayItem(
            type = OverlayType.STICKER, stickerKind = kind,
            centerY = if (kind == StickerKind.CINEMA_FRAME) 0.5f else 0.30f,
            scale = if (kind == StickerKind.CINEMA_FRAME) 1.25f else 0.9f,
            startTimeMs = start, endTimeMs = (start + 3500L).coerceAtMost(total).coerceAtLeast(start + 800L),
            animation = if (kind == StickerKind.CINEMA_FRAME) OverlayAnimation.FADE else OverlayAnimation.POP_BOUNCE
        )
        updateProject(rebuild = true) { proj -> proj.copy(overlays = proj.overlays + item) }
        _editorState.update { it.copy(selectedOverlayId = item.id, activeTab = EditorToolTab.STICKER, statusMessage = "'${kind.labelBn}' স্টিকার যোগ হয়েছে") }
    }

    fun selectOverlay(overlayId: String?) { _editorState.update { it.copy(selectedOverlayId = overlayId) } }

    fun updateOverlayTransform(
        overlayId: String,
        centerX: Float,
        centerY: Float,
        scale: Float,
        rotationDegrees: Float,
        commitToPlayer: Boolean
    ) {
        val mutator: (VideoProject) -> VideoProject = { proj ->
            proj.copy(overlays = proj.overlays.map {
                if (it.id == overlayId) {
                    it.copy(
                        centerX = centerX.coerceIn(0.05f, 0.95f),
                        centerY = centerY.coerceIn(0.05f, 0.95f),
                        scale = scale.coerceIn(0.25f, 3.0f),
                        rotationDegrees = rotationDegrees.coerceIn(-180f, 180f)
                    )
                } else it
            })
        }
        if (commitToPlayer) {
            updateProject(rebuild = true, transform = mutator)
        } else {
            _editorState.update { it.copy(project = mutator(it.project)) }
        }
    }

    fun toggleOverlayFlipH(overlayId: String) {
        updateOverlay(overlayId) { it.copy(isFlippedH = !it.isFlippedH) }
    }

    fun toggleOverlayFlipV(overlayId: String) {
        updateOverlay(overlayId) { it.copy(isFlippedV = !it.isFlippedV) }
    }

    fun updateOverlay(overlayId: String, transform: (OverlayItem) -> OverlayItem) {
        updateProject(rebuild = true) { proj ->
            proj.copy(overlays = proj.overlays.map { if (it.id == overlayId) transform(it) else it })
        }
    }

    fun deleteOverlay(overlayId: String) {
        updateProject(rebuild = true) { proj -> proj.copy(overlays = proj.overlays.filterNot { it.id == overlayId }) }
        _editorState.update { st ->
            st.copy(selectedOverlayId = if (st.selectedOverlayId == overlayId) st.project.overlays.firstOrNull()?.id else st.selectedOverlayId)
        }
    }

    fun updateProjectTitle(title: String) {
        updateProject(rebuild = false, recordHistory = false) { it.copy(title = title.ifBlank { "নতুন প্রজেক্ট" }) }
    }

    fun updateAspectRatio(aspectRatio: AspectRatioPreset) {
        updateProject(rebuild = true) { it.copy(aspectRatio = aspectRatio) }
    }

    fun updateCanvasBackground(mode: CanvasBackgroundMode, color1Argb: Long, color2Argb: Long) {
        updateProject(rebuild = true) {
            it.copy(canvasBgMode = mode, canvasBgColorArgb = color1Argb, canvasBgSecondaryArgb = color2Argb)
        }
    }

    fun updateExportResolution(resolution: ExportResolution) {
        updateProject(rebuild = false, recordHistory = false) { it.copy(exportResolution = resolution) }
    }

    fun updateExportFrameRate(frameRate: ExportFrameRate) {
        updateProject(rebuild = false, recordHistory = false) { it.copy(exportFrameRate = frameRate) }
    }

    fun updateExportBitrate(bitrate: ExportBitrate) {
        updateProject(rebuild = false, recordHistory = false) { it.copy(exportBitrate = bitrate) }
    }

    fun toggleWatermark() {
        updateProject(rebuild = true, recordHistory = false) { it.copy(includeWatermark = !it.includeWatermark) }
    }

    fun startExport() {
        pausePlayback()
        exportManager.startExport(_editorState.value.project)
    }

    fun cancelExport() = exportManager.cancelExport()
    fun dismissExportState() { _editorState.update { it.copy(exportState = ExportState.Idle) } }

    private fun updateProject(
        rebuild: Boolean,
        recordHistory: Boolean = true,
        transform: (VideoProject) -> VideoProject
    ) {
        val currentProj = _editorState.value.project
        val updatedProj = transform(currentProj)
        if (recordHistory && updatedProj != currentProj) {
            undoStack.addLast(currentProj)
            if (undoStack.size > 25) undoStack.removeFirst()
            redoStack.clear()
        }
        _editorState.update { state ->
            state.copy(
                project = updatedProj,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                playerError = null
            )
        }
        if (rebuild) {
            saveAndRebuild()
        } else if (_appSettings.value.autoSaveEnabled) {
            viewModelScope.launch { repository.saveProject(updatedProj) }
        }
    }

    private fun saveAndRebuild() {
        val currentProject = _editorState.value.project
        viewModelScope.launch { repository.saveProject(currentProject) }
        playerManager.rebuild(currentProject, _editorState.value.currentPositionMs, autoPlay = false)
    }

    override fun onCleared() {
        super.onCleared()
        exportManager.cancelExport()
        releasePlayer()
    }
}
