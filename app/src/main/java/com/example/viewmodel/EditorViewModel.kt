package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CaptionSegment
import com.example.data.ExportHistoryEntity
import com.example.data.ProjectRepository
import com.example.data.VeloCutDatabase
import com.example.engine.ExportState
import com.example.engine.MediaProcessor
import com.example.engine.VideoExportEngine
import com.example.model.AspectRatioOption
import com.example.model.AudioClip
import com.example.model.AudioEqPreset
import com.example.model.ChromaKeyConfig
import com.example.model.ColorGrading
import com.example.model.EffectType
import com.example.model.ExportFps
import com.example.model.ExportResolution
import com.example.model.FilterPreset
import com.example.model.KeyframePoint
import com.example.model.MaskType
import com.example.model.StickerOverlay
import com.example.model.TextAnimationType
import com.example.model.TextFontOption
import com.example.model.TextOverlay
import com.example.model.TimelineDocument
import com.example.model.TimelineSerializer
import com.example.model.TransitionType
import com.example.model.VideoClip
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class EditorToolTab {
    EDIT,
    AUDIO,
    TEXT,
    STICKERS,
    FILTERS,
    EFFECTS,
    TRANSITIONS,
    ANIMATE,
    MASK,
    CANVAS
}

data class EditorUiState(
    val projectId: String = "",
    val projectTitle: String = "Untitled Edit",
    val createdAt: Long = System.currentTimeMillis(),
    val document: TimelineDocument = TimelineDocument(),
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isLooping: Boolean = true,
    val timelineZoom: Float = 1f, // 0.5x .. 3.0x
    val selectedVideoClipId: String? = null,
    val selectedAudioClipId: String? = null,
    val selectedTextId: String? = null,
    val selectedStickerId: String? = null,
    val activeToolTab: EditorToolTab = EditorToolTab.EDIT,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isRecordingVoiceover: Boolean = false,
    val voiceoverElapsedMs: Long = 0L,
    val voiceoverMicLevel: Float = 0.1f,
    val statusBanner: String? = null
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val db = VeloCutDatabase.getInstance(application)
    private val repository = ProjectRepository(db.projectDao(), db.exportHistoryDao(), db.mediaAssetDao())
    val mediaProcessor = MediaProcessor(application)
    val exportEngine = VideoExportEngine(application, mediaProcessor)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    val exportState: StateFlow<ExportState> = exportEngine.exportState

    private val undoStack = ArrayDeque<TimelineDocument>()
    private val redoStack = ArrayDeque<TimelineDocument>()
    private var playbackJob: Job? = null
    private var voiceoverMeterJob: Job? = null
    private var voiceoverTimelineStartMs: Long = 0L

    fun loadProject(projectId: String) {
        viewModelScope.launch {
            val entity = repository.getProject(projectId) ?: return@launch
            val doc = TimelineSerializer.fromJson(entity.timelineJson)
            undoStack.clear()
            redoStack.clear()
            _uiState.value = EditorUiState(
                projectId = entity.id,
                projectTitle = entity.title,
                createdAt = entity.createdAt,
                document = doc,
                selectedVideoClipId = doc.videoClips.firstOrNull()?.id
            )
        }
    }

    private fun commitDocumentChange(transform: (TimelineDocument) -> TimelineDocument) {
        val current = _uiState.value.document
        val updated = transform(current)
        if (updated == current) return

        undoStack.addLast(current)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()

        _uiState.update { state ->
            val clampedPlayhead = state.playheadMs.coerceIn(0L, updated.totalDurationMs)
            state.copy(
                document = updated,
                playheadMs = clampedPlayhead,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        autoSave()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        val cur = _uiState.value.document
        redoStack.addLast(cur)
        _uiState.update {
            it.copy(
                document = prev,
                playheadMs = it.playheadMs.coerceIn(0L, prev.totalDurationMs),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        autoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val cur = _uiState.value.document
        undoStack.addLast(cur)
        _uiState.update {
            it.copy(
                document = next,
                playheadMs = it.playheadMs.coerceIn(0L, next.totalDurationMs),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        autoSave()
    }

    private fun autoSave() {
        val s = _uiState.value
        if (s.projectId.isBlank()) return
        viewModelScope.launch {
            repository.saveProject(
                id = s.projectId,
                title = s.projectTitle,
                document = s.document,
                createdAt = s.createdAt
            )
        }
    }

    fun renameProject(newTitle: String) {
        val clean = newTitle.trim().ifBlank { "Untitled Edit" }
        _uiState.update { it.copy(projectTitle = clean) }
        autoSave()
    }

    fun selectToolTab(tab: EditorToolTab) {
        _uiState.update { it.copy(activeToolTab = tab) }
    }

    fun selectVideoClip(clipId: String?) {
        _uiState.update {
            it.copy(
                selectedVideoClipId = clipId,
                selectedAudioClipId = null,
                selectedTextId = null,
                selectedStickerId = null
            )
        }
    }

    fun selectAudioClip(audioId: String?) {
        _uiState.update {
            it.copy(
                selectedAudioClipId = audioId,
                selectedTextId = null,
                selectedStickerId = null,
                activeToolTab = EditorToolTab.AUDIO
            )
        }
    }

    fun selectTextOverlay(textId: String?) {
        _uiState.update {
            it.copy(
                selectedTextId = textId,
                selectedAudioClipId = null,
                selectedStickerId = null,
                activeToolTab = EditorToolTab.TEXT
            )
        }
    }

    fun selectStickerOverlay(stickerId: String?) {
        _uiState.update {
            it.copy(
                selectedStickerId = stickerId,
                selectedAudioClipId = null,
                selectedTextId = null,
                activeToolTab = EditorToolTab.STICKERS
            )
        }
    }

    fun setTimelineZoom(zoom: Float) {
        _uiState.update { it.copy(timelineZoom = zoom.coerceIn(0.5f, 3.0f)) }
    }

    fun toggleLoop() {
        _uiState.update { it.copy(isLooping = !it.isLooping) }
    }

    fun seekTo(ms: Long) {
        val total = _uiState.value.document.totalDurationMs
        _uiState.update { it.copy(playheadMs = ms.coerceIn(0L, total)) }
    }

    fun stepFrame(deltaMs: Long) {
        pausePlayback()
        seekTo(_uiState.value.playheadMs + deltaMs)
    }

    fun togglePlayback() {
        if (_uiState.value.isPlaying) pausePlayback() else startPlayback()
    }

    fun startPlayback() {
        playbackJob?.cancel()
        val total = _uiState.value.document.totalDurationMs
        if (_uiState.value.playheadMs >= total - 50L) {
            _uiState.update { it.copy(playheadMs = 0L) }
        }
        _uiState.update { it.copy(isPlaying = true) }
        playbackJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (isActive && _uiState.value.isPlaying) {
                delay(33L) // ~30Hz playhead engine
                val now = System.currentTimeMillis()
                val delta = (now - lastTick).coerceIn(10L, 120L)
                lastTick = now
                val state = _uiState.value
                val next = state.playheadMs + delta
                val maxDur = state.document.totalDurationMs
                if (next >= maxDur) {
                    if (state.isLooping) {
                        _uiState.update { it.copy(playheadMs = 0L) }
                    } else {
                        _uiState.update { it.copy(playheadMs = maxDur, isPlaying = false) }
                        break
                    }
                } else {
                    _uiState.update { it.copy(playheadMs = next) }
                }
            }
        }
    }

    fun pausePlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlaying = false) }
    }

    // --- MEDIA IMPORT ---
    fun addVisualMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newClips = uris.map { mediaProcessor.importVisualMedia(it) }
            commitDocumentChange { doc ->
                doc.copy(videoClips = doc.videoClips + newClips)
            }
            _uiState.update { it.copy(selectedVideoClipId = newClips.last().id, statusBanner = "Added ${newClips.size} clip(s)") }
        }
    }

    fun addLocalMediaFile(file: File, isImage: Boolean, label: String? = null) {
        viewModelScope.launch {
            val imported = mediaProcessor.importVisualMedia(Uri.fromFile(file)).let {
                if (label != null) it.copy(displayName = label, isImage = isImage) else it
            }
            commitDocumentChange { doc -> doc.copy(videoClips = doc.videoClips + imported) }
            _uiState.update { it.copy(selectedVideoClipId = imported.id, statusBanner = "Added ${imported.displayName}") }
        }
    }

    fun addAudioMedia(uri: Uri) {
        viewModelScope.launch {
            val startAt = _uiState.value.playheadMs
            val clip = mediaProcessor.importAudioMedia(uri, startAt)
            commitDocumentChange { doc -> doc.copy(audioClips = doc.audioClips + clip) }
            _uiState.update { it.copy(selectedAudioClipId = clip.id, statusBanner = "Added audio: ${clip.displayName}") }
        }
    }

    fun addLocalAudioFile(file: File, displayName: String, isVoiceover: Boolean = true) {
        viewModelScope.launch {
            val startAt = _uiState.value.playheadMs
            val clip = mediaProcessor.importAudioMedia(Uri.fromFile(file), startAt)
                .copy(displayName = displayName, isVoiceover = isVoiceover)
            commitDocumentChange { doc -> doc.copy(audioClips = doc.audioClips + clip) }
            _uiState.update { it.copy(selectedAudioClipId = clip.id, statusBanner = "Added $displayName to Audio Track") }
        }
    }

    // --- VOICEOVER RECORDING ---
    fun startVoiceoverRecording() {
        pausePlayback()
        voiceoverTimelineStartMs = _uiState.value.playheadMs
        val result = mediaProcessor.startVoiceoverRecording()
        if (result.isSuccess) {
            _uiState.update { it.copy(isRecordingVoiceover = true, voiceoverElapsedMs = 0L, statusBanner = "Recording voiceover...") }
            voiceoverMeterJob?.cancel()
            voiceoverMeterJob = viewModelScope.launch {
                val startWall = System.currentTimeMillis()
                while (isActive && _uiState.value.isRecordingVoiceover) {
                    delay(80L)
                    _uiState.update {
                        it.copy(
                            voiceoverElapsedMs = System.currentTimeMillis() - startWall,
                            voiceoverMicLevel = mediaProcessor.getCurrentMicAmplitude()
                        )
                    }
                }
            }
        } else {
            _uiState.update { it.copy(statusBanner = "Microphone unavailable: ${result.exceptionOrNull()?.localizedMessage}") }
        }
    }

    fun stopVoiceoverRecording() {
        voiceoverMeterJob?.cancel()
        voiceoverMeterJob = null
        val recorded = mediaProcessor.stopVoiceoverRecording()
        _uiState.update { it.copy(isRecordingVoiceover = false, voiceoverElapsedMs = 0L) }
        if (recorded != null) {
            val (file, durationMs) = recorded
            val peaks = mediaProcessor.extractWaveformPeaks(file, 40)
            val clip = AudioClip(
                uri = Uri.fromFile(file).toString(),
                displayName = "Voiceover ${(durationMs / 1000.0).let { String.format("%.1fs", it) }}",
                sourceDurationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                timelineStartMs = voiceoverTimelineStartMs,
                isVoiceover = true,
                waveformPeaks = peaks
            )
            commitDocumentChange { doc -> doc.copy(audioClips = doc.audioClips + clip) }
            _uiState.update { it.copy(selectedAudioClipId = clip.id, statusBanner = "Voiceover added to timeline") }
        }
    }

    // --- VIDEO CLIP EDITING ---
    private fun updateSelectedVideoClip(transform: (VideoClip) -> VideoClip) {
        val targetId = _uiState.value.selectedVideoClipId ?: _uiState.value.document.videoClips.firstOrNull()?.id ?: return
        commitDocumentChange { doc ->
            doc.copy(videoClips = doc.videoClips.map { if (it.id == targetId) transform(it) else it })
        }
    }

    fun splitSelectedClipAtPlayhead() {
        val state = _uiState.value
        val active = state.document.activeVideoClipAt(state.playheadMs) ?: return
        val (clip, offsetInClipMs) = active
        if (offsetInClipMs < 350L || (clip.effectiveDurationMs - offsetInClipMs) < 350L) {
            _uiState.update { it.copy(statusBanner = "Move playhead inside the clip to split") }
            return
        }

        val sourceSplitOffset = (offsetInClipMs * clip.speed).toLong()
        val splitPoint = (clip.trimStartMs + sourceSplitOffset).coerceIn(clip.trimStartMs + 300L, clip.trimEndMs - 300L)

        val firstHalf = clip.copy(trimEndMs = splitPoint)
        val secondHalf = clip.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${clip.displayName} (2)",
            trimStartMs = splitPoint,
            transitionIn = TransitionType.CUT
        )
        commitDocumentChange { doc ->
            val idx = doc.videoClips.indexOfFirst { it.id == clip.id }
            if (idx < 0) doc else {
                val mutable = doc.videoClips.toMutableList()
                mutable[idx] = firstHalf
                mutable.add(idx + 1, secondHalf)
                doc.copy(videoClips = mutable)
            }
        }
        _uiState.update { it.copy(selectedVideoClipId = secondHalf.id, statusBanner = "Clip split at playhead") }
    }

    fun trimSelectedClip(newTrimStartMs: Long, newTrimEndMs: Long) {
        updateSelectedVideoClip { clip ->
            val s = newTrimStartMs.coerceIn(0L, (clip.sourceDurationMs - 400L).coerceAtLeast(0L))
            val e = newTrimEndMs.coerceIn(s + 400L, clip.sourceDurationMs.coerceAtLeast(400L))
            clip.copy(trimStartMs = s, trimEndMs = e)
        }
    }

    fun setClipSpeed(speed: Float) = updateSelectedVideoClip { it.copy(speed = speed.coerceIn(0.25f, 4f)) }
    fun rotateSelectedClip90() = updateSelectedVideoClip { it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f) }
    fun flipSelectedClipH() = updateSelectedVideoClip { it.copy(flipHorizontal = !it.flipHorizontal) }
    fun flipSelectedClipV() = updateSelectedVideoClip { it.copy(flipVertical = !it.flipVertical) }
    fun setClipScale(scale: Float) = updateSelectedVideoClip { it.copy(scale = scale.coerceIn(0.5f, 3f)) }
    fun setClipVolume(vol: Float) = updateSelectedVideoClip { it.copy(volume = vol.coerceIn(0f, 2f), isMuted = vol <= 0.01f) }
    fun toggleClipMute() = updateSelectedVideoClip { it.copy(isMuted = !it.isMuted) }
    fun toggleClipReverse() = updateSelectedVideoClip { it.copy(isReversed = !it.isReversed) }
    fun toggleClipFreeze() = updateSelectedVideoClip { it.copy(isFrozen = !it.isFrozen) }

    fun duplicateSelectedClip() {
        val id = _uiState.value.selectedVideoClipId ?: return
        val copyId = UUID.randomUUID().toString()
        commitDocumentChange { doc ->
            val idx = doc.videoClips.indexOfFirst { it.id == id }
            if (idx < 0) doc else {
                val orig = doc.videoClips[idx]
                val copy = orig.copy(id = copyId, displayName = "${orig.displayName} Copy")
                val list = doc.videoClips.toMutableList()
                list.add(idx + 1, copy)
                doc.copy(videoClips = list)
            }
        }
        _uiState.update { it.copy(selectedVideoClipId = copyId, statusBanner = "Clip duplicated") }
    }

    fun moveSelectedClip(direction: Int) {
        val id = _uiState.value.selectedVideoClipId ?: return
        commitDocumentChange { doc ->
            val idx = doc.videoClips.indexOfFirst { it.id == id }
            val target = idx + direction
            if (idx < 0 || target !in doc.videoClips.indices) doc else {
                val list = doc.videoClips.toMutableList()
                val item = list.removeAt(idx)
                list.add(target, item)
                doc.copy(videoClips = list)
            }
        }
    }

    fun deleteSelectedClip() {
        val id = _uiState.value.selectedVideoClipId ?: return
        commitDocumentChange { doc -> doc.copy(videoClips = doc.videoClips.filterNot { it.id == id }) }
        _uiState.update { it.copy(selectedVideoClipId = it.document.videoClips.firstOrNull()?.id) }
    }

    // --- FILTERS, COLOR GRADING, EFFECTS, TRANSITIONS, MASK, CHROMA, KEYFRAMES ---
    fun updateColorGrading(transform: (ColorGrading) -> ColorGrading) {
        updateSelectedVideoClip { it.copy(colorGrading = transform(it.colorGrading)) }
    }

    fun applyFilterPreset(preset: FilterPreset) = updateColorGrading { it.copy(filterPreset = preset) }

    fun applyAiRecommendedGrading(grading: ColorGrading) {
        updateSelectedVideoClip { it.copy(colorGrading = grading) }
        _uiState.update { it.copy(statusBanner = "Applied AI color grade (${grading.filterPreset.label})") }
    }

    fun setEffect(type: EffectType, intensity: Float? = null) {
        updateSelectedVideoClip {
            it.copy(effectType = type, effectIntensity = intensity ?: it.effectIntensity)
        }
    }

    fun setTransition(type: TransitionType, durationMs: Long? = null) {
        updateSelectedVideoClip {
            it.copy(transitionIn = type, transitionDurationMs = durationMs ?: it.transitionDurationMs)
        }
    }

    fun setMask(type: MaskType, feather: Float? = null) {
        updateSelectedVideoClip {
            it.copy(maskType = type, maskFeather = feather ?: it.maskFeather)
        }
    }

    fun updateChromaKey(transform: (ChromaKeyConfig) -> ChromaKeyConfig) {
        updateSelectedVideoClip { it.copy(chromaKey = transform(it.chromaKey)) }
    }

    fun addKeyframeAtPlayhead() {
        val state = _uiState.value
        val active = state.document.activeVideoClipAt(state.playheadMs) ?: return
        val (clip, offsetMs) = active
        val kf = KeyframePoint(
            timeOffsetMs = offsetMs,
            posX = clip.offsetX,
            posY = clip.offsetY,
            scale = clip.scale,
            rotation = clip.rotationDegrees,
            opacity = clip.opacity
        )
        commitDocumentChange { doc ->
            doc.copy(
                videoClips = doc.videoClips.map { c ->
                    if (c.id == clip.id) {
                        val updated = (c.keyframes.filterNot { kotlin.math.abs(it.timeOffsetMs - offsetMs) < 120L } + kf)
                            .sortedBy { it.timeOffsetMs }
                        c.copy(keyframes = updated)
                    } else c
                }
            )
        }
        _uiState.update { it.copy(statusBanner = "Keyframe added at ${formatTimecode(offsetMs)}") }
    }

    fun clearKeyframesOnSelected() {
        updateSelectedVideoClip { it.copy(keyframes = emptyList()) }
    }

    // --- AUDIO TRACK EDITING ---
    fun updateSelectedAudio(transform: (AudioClip) -> AudioClip) {
        val id = _uiState.value.selectedAudioClipId ?: _uiState.value.document.audioClips.firstOrNull()?.id ?: return
        commitDocumentChange { doc ->
            doc.copy(audioClips = doc.audioClips.map { if (it.id == id) transform(it) else it })
        }
    }

    fun setAudioEq(preset: AudioEqPreset) = updateSelectedAudio { it.copy(eqPreset = preset) }

    fun deleteSelectedAudio() {
        val id = _uiState.value.selectedAudioClipId ?: return
        commitDocumentChange { doc -> doc.copy(audioClips = doc.audioClips.filterNot { it.id == id }) }
        _uiState.update { it.copy(selectedAudioClipId = null) }
    }

    // --- TEXT & SUBTITLE LAYERS ---
    fun addTextOverlay(
        text: String = "Tap to Edit",
        isSubtitle: Boolean = false,
        startMs: Long = _uiState.value.playheadMs,
        durationMs: Long = 3500L
    ) {
        val overlay = TextOverlay(
            text = text,
            timelineStartMs = startMs,
            durationMs = durationMs,
            font = if (isSubtitle) TextFontOption.JAKARTA else TextFontOption.BEBAS_NEUE,
            fontSizeSp = if (isSubtitle) 20f else 32f,
            posY = if (isSubtitle) 0.84f else 0.45f,
            isSubtitle = isSubtitle
        )
        commitDocumentChange { doc -> doc.copy(textOverlays = doc.textOverlays + overlay) }
        _uiState.update { it.copy(selectedTextId = overlay.id, activeToolTab = EditorToolTab.TEXT) }
    }

    fun addSubtitleSegments(segments: List<CaptionSegment>) {
        if (segments.isEmpty()) return
        val newOverlays = segments.map { seg ->
            TextOverlay(
                text = seg.text,
                timelineStartMs = seg.startMs.coerceAtLeast(0L),
                durationMs = (seg.endMs - seg.startMs).coerceAtLeast(800L),
                font = TextFontOption.JAKARTA,
                fontSizeSp = 20f,
                colorArgb = 0xFFFFFFFFL,
                backgroundColorArgb = 0xCC0A0D12L,
                posX = 0.5f,
                posY = 0.84f,
                animation = TextAnimationType.FADE,
                isSubtitle = true
            )
        }
        commitDocumentChange { doc -> doc.copy(textOverlays = doc.textOverlays + newOverlays) }
        _uiState.update { it.copy(selectedTextId = newOverlays.first().id, statusBanner = "Added ${newOverlays.size} AI captions to timeline") }
    }

    fun updateSelectedText(transform: (TextOverlay) -> TextOverlay) {
        val id = _uiState.value.selectedTextId ?: _uiState.value.document.textOverlays.firstOrNull()?.id ?: return
        commitDocumentChange { doc ->
            doc.copy(textOverlays = doc.textOverlays.map { if (it.id == id) transform(it) else it })
        }
    }

    fun moveTextOverlay(id: String, posX: Float, posY: Float) {
        commitDocumentChange { doc ->
            doc.copy(
                textOverlays = doc.textOverlays.map {
                    if (it.id == id) it.copy(posX = posX.coerceIn(0.08f, 0.92f), posY = posY.coerceIn(0.08f, 0.92f)) else it
                }
            )
        }
    }

    fun deleteSelectedText() {
        val id = _uiState.value.selectedTextId ?: return
        commitDocumentChange { doc -> doc.copy(textOverlays = doc.textOverlays.filterNot { it.id == id }) }
        _uiState.update { it.copy(selectedTextId = null) }
    }

    // --- STICKER LAYERS ---
    fun addStickerOverlay(symbol: String, label: String) {
        val sticker = StickerOverlay(
            symbol = symbol,
            label = label,
            timelineStartMs = _uiState.value.playheadMs,
            durationMs = 3000L
        )
        commitDocumentChange { doc -> doc.copy(stickerOverlays = doc.stickerOverlays + sticker) }
        _uiState.update { it.copy(selectedStickerId = sticker.id, activeToolTab = EditorToolTab.STICKERS) }
    }

    fun updateSelectedSticker(transform: (StickerOverlay) -> StickerOverlay) {
        val id = _uiState.value.selectedStickerId ?: _uiState.value.document.stickerOverlays.firstOrNull()?.id ?: return
        commitDocumentChange { doc ->
            doc.copy(stickerOverlays = doc.stickerOverlays.map { if (it.id == id) transform(it) else it })
        }
    }

    fun moveStickerOverlay(id: String, posX: Float, posY: Float) {
        commitDocumentChange { doc ->
            doc.copy(
                stickerOverlays = doc.stickerOverlays.map {
                    if (it.id == id) it.copy(posX = posX.coerceIn(0.08f, 0.92f), posY = posY.coerceIn(0.08f, 0.92f)) else it
                }
            )
        }
    }

    fun deleteSelectedSticker() {
        val id = _uiState.value.selectedStickerId ?: return
        commitDocumentChange { doc -> doc.copy(stickerOverlays = doc.stickerOverlays.filterNot { it.id == id }) }
        _uiState.update { it.copy(selectedStickerId = null) }
    }

    // --- CANVAS & EXPORT SETTINGS ---
    fun setAspectRatio(ratio: AspectRatioOption) = commitDocumentChange { it.copy(aspectRatio = ratio) }
    fun setWatermarkEnabled(enabled: Boolean) = commitDocumentChange { it.copy(watermarkEnabled = enabled) }
    fun setExportConfig(res: ExportResolution, fps: ExportFps) = commitDocumentChange { it.copy(resolution = res, fps = fps) }

    fun exportProjectOffline(resolution: ExportResolution, fps: ExportFps, includeWatermark: Boolean) {
        pausePlayback()
        val s = _uiState.value
        setExportConfig(resolution, fps)
        exportEngine.startOfflineExport(
            scope = viewModelScope,
            projectTitle = s.projectTitle,
            document = s.document,
            resolution = resolution,
            fps = fps,
            includeWatermark = includeWatermark
        ) { completed ->
            viewModelScope.launch {
                repository.recordExport(
                    ExportHistoryEntity(
                        projectId = s.projectId,
                        title = s.projectTitle,
                        outputUri = (completed.galleryUri ?: completed.shareUri).toString(),
                        filePath = completed.filePath,
                        resolutionLabel = completed.resolutionLabel,
                        fps = completed.fps,
                        fileSizeBytes = completed.fileSizeBytes,
                        durationMs = completed.durationMs
                    )
                )
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    override fun onCleared() {
        super.onCleared()
        pausePlayback()
        stopVoiceoverRecording()
        exportEngine.cancelExport()
    }
}

fun formatTimecode(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hundredths = ((ms % 1000L) / 10L).coerceAtLeast(0L)
    return String.format("%02d:%02d.%02d", mins, secs, hundredths)
}
