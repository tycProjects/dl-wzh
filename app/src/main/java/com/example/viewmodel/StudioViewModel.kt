package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.CompositionPlayer
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.data.AppDatabase
import com.example.data.MediaStorageHelper
import com.example.data.ProjectRepository
import com.example.media.CompositionBuilder
import com.example.media.VoiceOverRecorder
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackItem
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

enum class EditorToolTab(val labelBn: String) {
    MEDIA("মিডিয়া"),
    AUDIO("অডিও"),
    TEXT("টেক্সট"),
    STICKER("স্টিকার"),
    EFFECT("ইফেক্ট"),
    ANIMATION("ট্রানজিশন"),
    FILTER("ফিল্টার"),
    PIP("PIP"),
    SETTING("সেটিং")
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

    private val db = AppDatabase.getInstance(application)
    private val repository = ProjectRepository(db.projectDao())
    val mediaHelper = MediaStorageHelper(application)
    private val voiceRecorder = VoiceOverRecorder(application)

    val allProjects: StateFlow<List<VideoProject>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _appSettings = MutableStateFlow(AppSettingsState())
    val appSettings: StateFlow<AppSettingsState> = _appSettings.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var compositionPlayer: CompositionPlayer? = null
    private var activeTransformer: Transformer? = null
    private var positionPollingJob: Job? = null
    private var voiceTimerJob: Job? = null
    private var exportPollingRunnable: Runnable? = null

    private val undoStack = ArrayDeque<VideoProject>()
    private val redoStack = ArrayDeque<VideoProject>()

    init {
        refreshStorageUsage()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            val bytes = mediaHelper.calculateStorageUsageBytes()
            _appSettings.update { it.copy(storageBytes = bytes) }
        }
    }

    fun toggleTheme() {
        _appSettings.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun toggleLanguage() {
        _appSettings.update { it.copy(isBanglaLanguage = !it.isBanglaLanguage) }
    }

    fun toggleAutoSave() {
        _appSettings.update { it.copy(autoSaveEnabled = !it.autoSaveEnabled) }
    }

    fun toggleNotifications() {
        _appSettings.update { it.copy(notificationsEnabled = !it.notificationsEnabled) }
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
            undoStack.clear()
            redoStack.clear()
            val newProject = VideoProject(
                title = title.ifBlank { "নতুন প্রজেক্ট" },
                aspectRatio = aspectRatio
            )
            repository.saveProject(newProject)
            _editorState.value = EditorUiState(project = newProject, activeTab = initialTab)
            onCreated(newProject.id)
        }
    }

    fun createProjectFromTemplate(
        template: VideoTemplatePreset,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            undoStack.clear()
            redoStack.clear()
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
            if (!sameProject) {
                undoStack.clear()
                redoStack.clear()
            }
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
            rebuildPlayer(autoPlay = false)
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
        compositionPlayer?.let { return it }
        val player = CompositionPlayer.Builder(getApplication()).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _editorState.update { it.copy(isPlaying = isPlaying) }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    _editorState.update {
                        it.copy(
                            isPlaying = false,
                            playerError = "প্রিভিউ লোড করতে সমস্যা: ${error.localizedMessage ?: "অজানা ত্রুটি"}"
                        )
                    }
                }
            })
        }
        compositionPlayer = player
        startPositionPolling()
        rebuildPlayer(autoPlay = false)
        return player
    }

    fun releasePlayer() {
        positionPollingJob?.cancel()
        positionPollingJob = null
        voiceTimerJob?.cancel()
        voiceRecorder.stopAndDiscard()
        compositionPlayer?.release()
        compositionPlayer = null
    }

    private fun startPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = viewModelScope.launch {
            while (isActive) {
                val player = compositionPlayer
                if (player != null && _editorState.value.project.clips.isNotEmpty()) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    _editorState.update { it.copy(currentPositionMs = pos) }
                }
                delay(80L)
            }
        }
    }

    fun togglePlayPause() {
        val player = compositionPlayer ?: return
        if (_editorState.value.project.clips.isEmpty()) return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED || player.playbackState == Player.STATE_IDLE) {
                if (player.playbackState == Player.STATE_IDLE) {
                    rebuildPlayer(autoPlay = true)
                    return
                }
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun pausePlayback() {
        compositionPlayer?.pause()
    }

    fun seekTo(positionMs: Long) {
        val total = _editorState.value.project.totalDurationMs
        val clamped = positionMs.coerceIn(0L, total.coerceAtLeast(0L))
        compositionPlayer?.seekTo(clamped)
        _editorState.update { it.copy(currentPositionMs = clamped) }
    }

    fun setActiveTab(tab: EditorToolTab) {
        _editorState.update { it.copy(activeTab = tab) }
    }

    fun clearStatusMessage() {
        _editorState.update { it.copy(statusMessage = null, playerError = null) }
    }

    fun addVisualMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _editorState.update { it.copy(isImporting = true) }
            val importedRaw = uris.mapNotNull { mediaHelper.importVisualMedia(it) }
            if (importedRaw.isEmpty()) {
                _editorState.update {
                    it.copy(isImporting = false, statusMessage = "ভিডিও বা ছবি ইম্পোর্ট করা যায়নি")
                }
                return@launch
            }
            val tpl = _editorState.value.pendingTemplate
            val imported = if (tpl != null) {
                importedRaw.map {
                    it.copy(
                        filter = tpl.filter,
                        effect = tpl.effect,
                        animation = tpl.animation
                    )
                }
            } else {
                importedRaw
            }
            updateProject(rebuild = true) { proj ->
                proj.copy(clips = proj.clips + imported)
            }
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

    fun selectClip(clipId: String?) {
        _editorState.update { it.copy(selectedClipId = clipId) }
    }

    fun moveClip(clipId: String, delta: Int) {
        updateProject(rebuild = true) { proj ->
            val list = proj.clips.toMutableList()
            val idx = list.indexOfFirst { it.id == clipId }
            val target = idx + delta
            if (idx >= 0 && target in list.indices) {
                val item = list.removeAt(idx)
                list.add(target, item)
            }
            proj.copy(clips = list)
        }
    }

    fun duplicateClip(clipId: String) {
        updateProject(rebuild = true) { proj ->
            val idx = proj.clips.indexOfFirst { it.id == clipId }
            if (idx < 0) return@updateProject proj
            val copyClip = proj.clips[idx].copy(id = UUID.randomUUID().toString())
            val list = proj.clips.toMutableList().apply { add(idx + 1, copyClip) }
            proj.copy(clips = list)
        }
    }

    fun deleteClip(clipId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.filterNot { it.id == clipId })
        }
        _editorState.update { state ->
            val nextId = if (state.selectedClipId == clipId) state.project.clips.firstOrNull()?.id else state.selectedClipId
            state.copy(selectedClipId = nextId)
        }
    }

    fun splitSelectedClipAtPlayhead() {
        val state = _editorState.value
        val playhead = state.currentPositionMs
        var acc = 0L
        var targetIndex = -1
        var offsetInClipEffective = 0L
        for ((index, clip) in state.project.clips.withIndex()) {
            val dur = clip.effectiveDurationMs
            if (playhead >= acc && playhead < acc + dur) {
                targetIndex = index
                offsetInClipEffective = playhead - acc
                break
            }
            acc += dur
        }
        if (targetIndex < 0) {
            _editorState.update { it.copy(statusMessage = "স্প্লিট করতে প্লেহেডটি কোনো ক্লিপের মাঝখানে রাখুন") }
            return
        }
        val clip = state.project.clips[targetIndex]
        val offsetSourceMs = (offsetInClipEffective * clip.speed).toLong()
        val splitPointMs = clip.trimStartMs + offsetSourceMs
        if (splitPointMs - clip.trimStartMs < 350L || clip.trimEndMs - splitPointMs < 350L) {
            _editorState.update { it.copy(statusMessage = "ক্লিপের প্রান্ত থেকে অন্তত ০.৪ সেকেন্ড দূরে স্প্লিট করুন") }
            return
        }

        val firstHalf = clip.copy(trimEndMs = splitPointMs)
        val secondHalf = clip.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = splitPointMs
        )

        updateProject(rebuild = true) { proj ->
            val updated = proj.clips.toMutableList()
            updated.removeAt(targetIndex)
            updated.add(targetIndex, firstHalf)
            updated.add(targetIndex + 1, secondHalf)
            proj.copy(clips = updated)
        }
        _editorState.update {
            it.copy(
                selectedClipId = secondHalf.id,
                statusMessage = "ক্লিপ সফলভাবে স্প্লিট হয়েছে"
            )
        }
    }

    fun updateClipTrim(clipId: String, trimStartMs: Long, trimEndMs: Long) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map { clip ->
                    if (clip.id == clipId) {
                        val safeStart = trimStartMs.coerceIn(0L, (clip.sourceDurationMs - 400L).coerceAtLeast(0L))
                        val safeEnd = if (clip.isImage) {
                            trimEndMs.coerceIn(500L, 15000L)
                        } else {
                            trimEndMs.coerceIn(safeStart + 400L, clip.sourceDurationMs)
                        }
                        clip.copy(
                            sourceDurationMs = if (clip.isImage) safeEnd else clip.sourceDurationMs,
                            trimStartMs = if (clip.isImage) 0L else safeStart,
                            trimEndMs = safeEnd
                        )
                    } else clip
                }
            )
        }
    }

    fun updateClipVolume(clipId: String, volume: Float, isMuted: Boolean) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map {
                    if (it.id == clipId) it.copy(volume = volume.coerceIn(0f, 1.5f), isMuted = isMuted) else it
                }
            )
        }
    }

    fun toggleAllClipsMute() {
        val clips = _editorState.value.project.clips
        if (clips.isEmpty()) return
        val currentlyAllMuted = clips.all { it.isMuted }
        val targetMute = !currentlyAllMuted
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { it.copy(isMuted = targetMute) })
        }
        _editorState.update {
            it.copy(statusMessage = if (targetMute) "সব ভিডিও ক্লিপ মিউট করা হয়েছে" else "ভিডিও সাউন্ড চালু করা হয়েছে")
        }
    }

    fun updateClipSpeed(clipId: String, speed: Float) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map {
                    if (it.id == clipId) it.copy(speed = speed.coerceIn(0.5f, 2.0f)) else it
                }
            )
        }
    }

    fun rotateClip(clipId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map {
                    if (it.id == clipId) it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f) else it
                }
            )
        }
    }

    fun updateClipAnimation(clipId: String, animation: ClipAnimation) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map {
                    if (it.id == clipId) it.copy(animation = animation) else it
                }
            )
        }
    }

    fun updateClipEffect(clipId: String, effect: VideoEffectPreset) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map {
                    if (it.id == clipId) it.copy(effect = effect) else it
                }
            )
        }
    }

    fun applyEffectToAllClips(effect: VideoEffectPreset) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { it.copy(effect = effect) })
        }
        _editorState.update { it.copy(statusMessage = "সব ক্লিপে '${effect.labelBn}' ইফেক্ট প্রয়োগ হয়েছে") }
    }

    fun updateClipFilter(clipId: String, filter: ColorFilterPreset) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                clips = proj.clips.map {
                    if (it.id == clipId) it.copy(filter = filter) else it
                }
            )
        }
    }

    fun applyFilterToAllClips(filter: ColorFilterPreset) {
        updateProject(rebuild = true) { proj ->
            proj.copy(clips = proj.clips.map { it.copy(filter = filter) })
        }
        _editorState.update { it.copy(statusMessage = "সব ক্লিপে '${filter.labelBn}' ফিল্টার প্রয়োগ হয়েছে") }
    }

    // Audio & VoiceOver Operations
    fun addAudioTrack(uri: Uri) {
        viewModelScope.launch {
            _editorState.update { it.copy(isImporting = true) }
            val imported = mediaHelper.importAudio(uri)
            if (imported == null) {
                _editorState.update {
                    it.copy(isImporting = false, statusMessage = "অডিও ফাইল লোড করা যায়নি")
                }
                return@launch
            }
            updateProject(rebuild = true) { proj ->
                proj.copy(audioTracks = proj.audioTracks + imported)
            }
            _editorState.update {
                it.copy(
                    isImporting = false,
                    selectedAudioId = imported.id,
                    activeTab = EditorToolTab.AUDIO,
                    statusMessage = "অডিও ট্র্যাক যোগ করা হয়েছে"
                )
            }
            refreshStorageUsage()
        }
    }

    fun startVoiceOverRecording() {
        pausePlayback()
        val started = voiceRecorder.startRecording()
        if (!started) {
            _editorState.update { it.copy(statusMessage = "মাইক্রোফোন রেকর্ডিং শুরু করা যায়নি") }
            return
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
        voiceTimerJob?.cancel()
        voiceTimerJob = null
        val file = voiceRecorder.stopRecording()
        _editorState.update { it.copy(isRecordingVoiceOver = false, voiceOverElapsedMs = 0L) }
        if (file == null) {
            _editorState.update { it.copy(statusMessage = "ভয়েস ওভার সেভ করা যায়নি") }
            return
        }
        viewModelScope.launch {
            val count = _editorState.value.project.audioTracks.size + 1
            val track = mediaHelper.importLocalAudioFile(file, "ভয়েস ওভার $count")
            if (track != null) {
                updateProject(rebuild = true) { proj ->
                    proj.copy(audioTracks = proj.audioTracks + track)
                }
                _editorState.update {
                    it.copy(
                        selectedAudioId = track.id,
                        activeTab = EditorToolTab.AUDIO,
                        statusMessage = "ভয়েস ওভার অডিও ট্র্যাকে যোগ হয়েছে"
                    )
                }
            }
        }
    }

    fun cancelVoiceOverRecording() {
        voiceTimerJob?.cancel()
        voiceTimerJob = null
        voiceRecorder.stopAndDiscard()
        _editorState.update { it.copy(isRecordingVoiceOver = false, voiceOverElapsedMs = 0L) }
    }

    fun selectAudio(audioId: String?) {
        _editorState.update { it.copy(selectedAudioId = audioId) }
    }

    fun updateAudioTrim(audioId: String, trimStartMs: Long, trimEndMs: Long) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                audioTracks = proj.audioTracks.map { track ->
                    if (track.id == audioId) {
                        val s = trimStartMs.coerceIn(0L, (track.sourceDurationMs - 500L).coerceAtLeast(0L))
                        val e = trimEndMs.coerceIn(s + 500L, track.sourceDurationMs)
                        track.copy(trimStartMs = s, trimEndMs = e)
                    } else track
                }
            )
        }
    }

    fun updateAudioVolume(audioId: String, volume: Float, isMuted: Boolean) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                audioTracks = proj.audioTracks.map { track ->
                    if (track.id == audioId) track.copy(volume = volume.coerceIn(0f, 1.5f), isMuted = isMuted) else track
                }
            )
        }
    }

    fun toggleAudioLoop(audioId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                audioTracks = proj.audioTracks.map { track ->
                    if (track.id == audioId) track.copy(loopToFill = !track.loopToFill) else track
                }
            )
        }
    }

    fun deleteAudio(audioId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(audioTracks = proj.audioTracks.filterNot { it.id == audioId })
        }
        _editorState.update { state ->
            val next = if (state.selectedAudioId == audioId) state.project.audioTracks.firstOrNull()?.id else state.selectedAudioId
            state.copy(selectedAudioId = next)
        }
    }

    // Overlay Operations (Rich Text, Sticker, PIP Image)
    fun addTextOverlay(
        text: String,
        textColorArgb: Long,
        bgColorArgb: Long,
        fontSizeSp: Float,
        animation: OverlayAnimation,
        isBold: Boolean = true,
        isItalic: Boolean = false,
        isUnderline: Boolean = false,
        textAlign: Int = 1,
        hasShadow: Boolean = true
    ) {
        val state = _editorState.value
        val total = state.project.totalDurationMs.coerceAtLeast(4000L)
        val start = state.currentPositionMs.coerceIn(0L, (total - 1000L).coerceAtLeast(0L))
        val end = (start + 3500L).coerceAtMost(total)

        val item = OverlayItem(
            type = OverlayType.TEXT,
            text = text.ifBlank { "আপনার লেখা" },
            textColorArgb = textColorArgb,
            backgroundColorArgb = bgColorArgb,
            fontSizeSp = fontSizeSp,
            hasShadow = hasShadow,
            isBold = isBold,
            isItalic = isItalic,
            isUnderline = isUnderline,
            textAlign = textAlign,
            startTimeMs = start,
            endTimeMs = end.coerceAtLeast(start + 800L),
            animation = animation
        )
        updateProject(rebuild = true) { proj ->
            proj.copy(overlays = proj.overlays + item)
        }
        _editorState.update {
            it.copy(
                selectedOverlayId = item.id,
                activeTab = EditorToolTab.TEXT,
                statusMessage = "টেক্সট ওভারলে যোগ করা হয়েছে"
            )
        }
    }

    fun addImageOverlay(uri: Uri, pipShape: PipShape = PipShape.ROUNDED) {
        viewModelScope.launch {
            _editorState.update { it.copy(isImporting = true) }
            val imagePath = mediaHelper.importOverlayImage(uri)
            if (imagePath == null) {
                _editorState.update { it.copy(isImporting = false, statusMessage = "PIP ছবি যোগ করা যায়নি") }
                return@launch
            }
            val state = _editorState.value
            val total = state.project.totalDurationMs.coerceAtLeast(4000L)
            val start = state.currentPositionMs.coerceIn(0L, (total - 1000L).coerceAtLeast(0L))
            val end = (start + 4000L).coerceAtMost(total)
            val item = OverlayItem(
                type = OverlayType.IMAGE,
                imagePath = imagePath,
                pipShape = pipShape,
                centerX = 0.72f,
                centerY = 0.72f,
                scale = 0.72f,
                startTimeMs = start,
                endTimeMs = end.coerceAtLeast(start + 800L),
                animation = OverlayAnimation.POP_BOUNCE
            )
            updateProject(rebuild = true) { proj ->
                proj.copy(overlays = proj.overlays + item)
            }
            _editorState.update {
                it.copy(
                    isImporting = false,
                    selectedOverlayId = item.id,
                    activeTab = EditorToolTab.PIP,
                    statusMessage = "PIP ওভারলে যোগ করা হয়েছে"
                )
            }
        }
    }

    fun addStickerOverlay(kind: StickerKind) {
        val state = _editorState.value
        val total = state.project.totalDurationMs.coerceAtLeast(4000L)
        val start = state.currentPositionMs.coerceIn(0L, (total - 1000L).coerceAtLeast(0L))
        val end = (start + 3500L).coerceAtMost(total)
        val item = OverlayItem(
            type = OverlayType.STICKER,
            stickerKind = kind,
            centerY = if (kind == StickerKind.CINEMA_FRAME) 0.5f else 0.25f,
            scale = if (kind == StickerKind.CINEMA_FRAME) 1.25f else 0.9f,
            startTimeMs = start,
            endTimeMs = end.coerceAtLeast(start + 800L),
            animation = if (kind == StickerKind.CINEMA_FRAME) OverlayAnimation.FADE else OverlayAnimation.POP_BOUNCE
        )
        updateProject(rebuild = true) { proj ->
            proj.copy(overlays = proj.overlays + item)
        }
        _editorState.update {
            it.copy(
                selectedOverlayId = item.id,
                activeTab = EditorToolTab.STICKER,
                statusMessage = "'${kind.labelBn}' স্টিকার যোগ হয়েছে"
            )
        }
    }

    fun selectOverlay(overlayId: String?) {
        _editorState.update { it.copy(selectedOverlayId = overlayId) }
    }

    fun updateOverlayPosition(overlayId: String, centerX: Float, centerY: Float, commitToPlayer: Boolean) {
        if (commitToPlayer) {
            updateProject(rebuild = true) { proj ->
                proj.copy(
                    overlays = proj.overlays.map {
                        if (it.id == overlayId) {
                            it.copy(
                                centerX = centerX.coerceIn(0.05f, 0.95f),
                                centerY = centerY.coerceIn(0.05f, 0.95f)
                            )
                        } else it
                    }
                )
            }
        } else {
            _editorState.update { state ->
                val updatedProj = state.project.copy(
                    overlays = state.project.overlays.map {
                        if (it.id == overlayId) {
                            it.copy(
                                centerX = centerX.coerceIn(0.05f, 0.95f),
                                centerY = centerY.coerceIn(0.05f, 0.95f)
                            )
                        } else it
                    }
                )
                state.copy(project = updatedProj)
            }
        }
    }

    fun updateOverlay(overlayId: String, transform: (OverlayItem) -> OverlayItem) {
        updateProject(rebuild = true) { proj ->
            proj.copy(
                overlays = proj.overlays.map { if (it.id == overlayId) transform(it) else it }
            )
        }
    }

    fun deleteOverlay(overlayId: String) {
        updateProject(rebuild = true) { proj ->
            proj.copy(overlays = proj.overlays.filterNot { it.id == overlayId })
        }
        _editorState.update { state ->
            val next = if (state.selectedOverlayId == overlayId) state.project.overlays.firstOrNull()?.id else state.selectedOverlayId
            state.copy(selectedOverlayId = next)
        }
    }

    fun updateProjectTitle(title: String) {
        updateProject(rebuild = false, recordHistory = false) { it.copy(title = title.ifBlank { "নতুন প্রজেক্ট" }) }
    }

    fun updateAspectRatio(aspectRatio: AspectRatioPreset) {
        updateProject(rebuild = true) { it.copy(aspectRatio = aspectRatio) }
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

    // Export using Media3 Transformer (up to 2K @ 60 FPS & configurable bitrate)
    fun startExport() {
        val proj = _editorState.value.project
        if (proj.clips.isEmpty()) {
            _editorState.update { it.copy(statusMessage = "এক্সপোর্ট করতে অন্তত একটি ভিডিও বা ছবি যোগ করুন") }
            return
        }
        pausePlayback()

        val composition = CompositionBuilder.buildComposition(getApplication(), proj, forExport = true)
        if (composition == null) {
            _editorState.update { it.copy(exportState = ExportState.Error("কম্পোজিশন তৈরি করা যায়নি")) }
            return
        }

        val outputFile = mediaHelper.createExportFile(proj.title)
        _editorState.update { it.copy(exportState = ExportState.Exporting(0)) }

        val encoderFactory = DefaultEncoderFactory.Builder(getApplication())
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(proj.exportBitrate.bitrateBps)
                    .build()
            )
            .build()

        val transformer = Transformer.Builder(getApplication())
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopExportProgressPolling()
                    activeTransformer = null
                    viewModelScope.launch {
                        val galleryUri = mediaHelper.saveExportToGallery(outputFile, proj.title)
                        val size = outputFile.length()
                        updateProject(rebuild = false, recordHistory = false) {
                            it.copy(lastExportedPath = outputFile.absolutePath)
                        }
                        refreshStorageUsage()
                        _editorState.update {
                            it.copy(
                                exportState = ExportState.Success(
                                    outputPath = outputFile.absolutePath,
                                    galleryUriString = galleryUri?.toString(),
                                    fileSizeBytes = size
                                )
                            )
                        }
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exception: ExportException
                ) {
                    stopExportProgressPolling()
                    activeTransformer = null
                    _editorState.update {
                        it.copy(
                            exportState = ExportState.Error(
                                exception.localizedMessage ?: "ভিডিও এক্সপোর্ট ব্যর্থ হয়েছে"
                            )
                        )
                    }
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(composition, outputFile.absolutePath)
        startExportProgressPolling(transformer)
    }

    fun cancelExport() {
        stopExportProgressPolling()
        activeTransformer?.cancel()
        activeTransformer = null
        _editorState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun dismissExportState() {
        _editorState.update { it.copy(exportState = ExportState.Idle) }
    }

    private fun startExportProgressPolling(transformer: Transformer) {
        stopExportProgressPolling()
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _editorState.update { it.copy(exportState = ExportState.Exporting(holder.progress)) }
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 200L)
                }
            }
        }
        exportPollingRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopExportProgressPolling() {
        exportPollingRunnable?.let { mainHandler.removeCallbacks(it) }
        exportPollingRunnable = null
    }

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
            viewModelScope.launch {
                repository.saveProject(updatedProj)
            }
        }
    }

    private fun saveAndRebuild() {
        val currentProject = _editorState.value.project
        viewModelScope.launch {
            repository.saveProject(currentProject)
        }
        rebuildPlayer(autoPlay = false)
    }

    private fun rebuildPlayer(autoPlay: Boolean) {
        val player = compositionPlayer ?: return
        val proj = _editorState.value.project
        if (proj.clips.isEmpty()) {
            player.stop()
            player.clearMediaItems()
            _editorState.update { it.copy(isPlaying = false, currentPositionMs = 0L) }
            return
        }
        val composition = CompositionBuilder.buildComposition(getApplication(), proj, forExport = false) ?: return
        val resumePos = _editorState.value.currentPositionMs
            .coerceIn(0L, proj.totalDurationMs.coerceAtLeast(1L) - 1L)
        try {
            player.setComposition(composition)
            player.prepare()
            if (resumePos > 0L) {
                player.seekTo(resumePos)
            }
            if (autoPlay) {
                player.play()
            }
        } catch (e: Exception) {
            _editorState.update {
                it.copy(playerError = e.localizedMessage ?: "প্রিভিউ প্লেয়ার চালু করা যায়নি")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopExportProgressPolling()
        activeTransformer?.cancel()
        releasePlayer()
    }
}
