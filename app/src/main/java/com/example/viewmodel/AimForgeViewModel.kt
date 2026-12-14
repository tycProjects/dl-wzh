package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEffectsEngine
import com.example.data.CrosshairRepository
import com.example.imaging.BackgroundRemover
import com.example.model.BgRemovalMode
import com.example.model.CrosshairConfig
import com.example.model.CrosshairStyle
import com.example.model.CustomCrosshairItem
import com.example.model.SequenceEntry
import com.example.model.SoundEffectPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class CutoutDraftState(
    val sourceBitmap: Bitmap,
    val processedBitmap: Bitmap,
    val name: String,
    val mode: BgRemovalMode,
    val threshold: Int,
    val isProcessing: Boolean = false
)

class AimForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CrosshairRepository.getInstance(application)
    val config: StateFlow<CrosshairConfig> = repository.config

    private val _draft = MutableStateFlow<CutoutDraftState?>(null)
    val cutoutDraft: StateFlow<CutoutDraftState?> = _draft.asStateFlow()

    private var processJob: Job? = null

    fun selectStyle(style: CrosshairStyle) {
        repository.updateConfig {
            it.copy(
                activeStyle = style,
                activeCustomId = if (style == CrosshairStyle.CUSTOM_IMAGE) {
                    it.activeCustomId ?: it.customItems.firstOrNull()?.id
                } else it.activeCustomId
            )
        }
    }

    fun selectCustomItem(item: CustomCrosshairItem) {
        repository.updateConfig {
            it.copy(
                activeStyle = CrosshairStyle.CUSTOM_IMAGE,
                activeCustomId = item.id
            )
        }
    }

    fun setColor(colorArgb: Long) {
        repository.updateConfig { it.copy(colorArgb = colorArgb) }
    }

    fun setSize(sizeDp: Float) {
        repository.updateConfig { it.copy(sizeDp = sizeDp.coerceIn(16f, 96f)) }
    }

    fun setThickness(thicknessDp: Float) {
        repository.updateConfig { it.copy(thicknessDp = thicknessDp.coerceIn(1.5f, 8f)) }
    }

    fun setGap(gapDp: Float) {
        repository.updateConfig { it.copy(gapDp = gapDp.coerceIn(0f, 24f)) }
    }

    fun setOpacity(opacity: Float) {
        repository.updateConfig { it.copy(opacity = opacity.coerceIn(0.25f, 1f)) }
    }

    fun setCenterDot(show: Boolean) {
        repository.updateConfig { it.copy(showCenterDot = show) }
    }

    fun setGlow(show: Boolean) {
        repository.updateConfig { it.copy(showGlow = show) }
    }

    fun setOutline(show: Boolean) {
        repository.updateConfig { it.copy(showOutline = show) }
    }

    fun setPulseAnimation(enabled: Boolean) {
        repository.updateConfig { it.copy(pulseAnimation = enabled) }
    }

    fun setOffsets(offsetX: Int, offsetY: Int) {
        repository.updateConfig {
            it.copy(
                offsetX = offsetX.coerceIn(-40, 40),
                offsetY = offsetY.coerceIn(-40, 40)
            )
        }
    }

    fun setSoundPack(pack: SoundEffectPack) {
        repository.updateConfig { it.copy(soundPack = pack) }
        SoundEffectsEngine.play(pack, SoundEffectsEngine.SoundAction.TOGGLE_ON, config.value.soundVolume)
    }

    fun setSoundVolume(vol: Float) {
        repository.updateConfig { it.copy(soundVolume = vol.coerceIn(0f, 1f)) }
    }

    fun setAutoMinimizeOnLaunch(enabled: Boolean) {
        repository.updateConfig { it.copy(autoMinimizeOnLaunch = enabled) }
    }

    fun setFloatingButtonScale(scale: Float) {
        repository.updateConfig { it.copy(floatingButtonScale = scale.coerceIn(0.8f, 1.4f)) }
    }

    fun previewToggleCrosshair() {
        val visible = repository.toggleCrosshairVisibility()
        val cfg = config.value
        SoundEffectsEngine.play(
            pack = cfg.soundPack,
            action = if (visible) SoundEffectsEngine.SoundAction.TOGGLE_ON else SoundEffectsEngine.SoundAction.TOGGLE_OFF,
            volume = cfg.soundVolume
        )
    }

    fun previewCycleNext() {
        repository.cycleNextInSequence()
        val cfg = config.value
        SoundEffectsEngine.play(
            pack = cfg.soundPack,
            action = SoundEffectsEngine.SoundAction.SWITCH_NEXT,
            volume = cfg.soundVolume
        )
    }

    fun testSound(action: SoundEffectsEngine.SoundAction) {
        val cfg = config.value
        SoundEffectsEngine.play(cfg.soundPack, action, cfg.soundVolume)
    }

    fun addCurrentToSequence() {
        val cfg = config.value
        val label = if (cfg.activeStyle == CrosshairStyle.CUSTOM_IMAGE) {
            cfg.customItems.find { it.id == cfg.activeCustomId }?.name ?: "เป้ากำหนดเอง"
        } else {
            cfg.activeStyle.displayName
        }
        val entry = SequenceEntry(
            id = "seq_${UUID.randomUUID().toString().take(6)}",
            label = label,
            style = cfg.activeStyle,
            customItemId = if (cfg.activeStyle == CrosshairStyle.CUSTOM_IMAGE) cfg.activeCustomId else null,
            colorArgb = cfg.colorArgb
        )
        repository.updateConfig { it.copy(sequence = it.sequence + entry) }
        SoundEffectsEngine.play(cfg.soundPack, SoundEffectsEngine.SoundAction.SWITCH_NEXT, cfg.soundVolume)
    }

    fun addCustomToSequence(item: CustomCrosshairItem) {
        val cfg = config.value
        val entry = SequenceEntry(
            id = "seq_${UUID.randomUUID().toString().take(6)}",
            label = item.name,
            style = CrosshairStyle.CUSTOM_IMAGE,
            customItemId = item.id,
            colorArgb = cfg.colorArgb
        )
        repository.updateConfig { it.copy(sequence = it.sequence + entry) }
    }

    fun moveSequenceItem(index: Int, delta: Int) {
        val list = config.value.sequence.toMutableList()
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        repository.updateConfig { it.copy(sequence = list, sequenceIndex = target) }
    }

    fun removeSequenceItem(id: String) {
        val list = config.value.sequence
        if (list.size <= 1) return
        val filtered = list.filterNot { it.id == id }
        repository.updateConfig {
            it.copy(
                sequence = filtered,
                sequenceIndex = it.sequenceIndex.coerceIn(0, filtered.lastIndex)
            )
        }
    }

    fun selectSequenceEntry(index: Int) {
        repository.applySequenceIndex(index)
        val cfg = config.value
        SoundEffectsEngine.play(cfg.soundPack, SoundEffectsEngine.SoundAction.SWITCH_NEXT, cfg.soundVolume)
    }

    fun importImageUri(uri: Uri) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                BackgroundRemover.loadScaledBitmap(getApplication(), uri, 512)
            } ?: return@launch

            val initialMode = BgRemovalMode.SMART_AUTO
            val initialThreshold = 52
            val processed = withContext(Dispatchers.Default) {
                BackgroundRemover.removeBackground(loaded, initialMode, initialThreshold)
            }
            val nextNumber = config.value.customItems.size + 1
            _draft.value = CutoutDraftState(
                sourceBitmap = loaded,
                processedBitmap = processed,
                name = "เป้าของฉัน #$nextNumber",
                mode = initialMode,
                threshold = initialThreshold
            )
        }
    }

    fun updateDraftName(name: String) {
        _draft.value = _draft.value?.copy(name = name)
    }

    fun updateDraftMode(mode: BgRemovalMode) {
        val current = _draft.value ?: return
        _draft.value = current.copy(mode = mode, isProcessing = true)
        reprocessDraft(current.sourceBitmap, mode, current.threshold)
    }

    fun updateDraftThreshold(threshold: Int) {
        val current = _draft.value ?: return
        _draft.value = current.copy(threshold = threshold, isProcessing = true)
        reprocessDraft(current.sourceBitmap, current.mode, threshold)
    }

    private fun reprocessDraft(source: Bitmap, mode: BgRemovalMode, threshold: Int) {
        processJob?.cancel()
        processJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                BackgroundRemover.removeBackground(source, mode, threshold)
            }
            _draft.value = _draft.value?.copy(processedBitmap = result, isProcessing = false)
        }
    }

    fun saveDraft(addToSequence: Boolean) {
        val draft = _draft.value ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.saveCustomCrosshair(
                    name = draft.name,
                    bitmap = draft.processedBitmap,
                    mode = draft.mode,
                    threshold = draft.threshold,
                    addToSequence = addToSequence
                )
            }
            SoundEffectsEngine.play(
                config.value.soundPack,
                SoundEffectsEngine.SoundAction.TOGGLE_ON,
                config.value.soundVolume
            )
            _draft.value = null
        }
    }

    fun dismissDraft() {
        processJob?.cancel()
        _draft.value = null
    }

    fun deleteCustomItem(id: String) {
        repository.deleteCustomCrosshair(id)
    }

    fun loadCustomBitmap(customId: String?): Bitmap? = repository.loadCustomBitmap(customId)
}
