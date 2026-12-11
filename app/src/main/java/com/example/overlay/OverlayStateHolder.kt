package com.example.overlay

import android.graphics.Bitmap
import com.example.model.AnalysisMode
import com.example.model.AutoActionMode
import com.example.model.AutomationExecutionStatus
import com.example.model.BubbleSizeOption
import com.example.model.OverlayUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object OverlayStateHolder {
    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isBubbleHidden = MutableStateFlow(false)
    val isBubbleHidden: StateFlow<Boolean> = _isBubbleHidden.asStateFlow()

    private val _isDraggingOverHideZone = MutableStateFlow(false)
    val isDraggingOverHideZone: StateFlow<Boolean> = _isDraggingOverHideZone.asStateFlow()

    private val _hasActiveProjection = MutableStateFlow(false)
    val hasActiveProjection: StateFlow<Boolean> = _hasActiveProjection.asStateFlow()

    private val _overlayUiState = MutableStateFlow<OverlayUiState>(OverlayUiState.BubbleIdle)
    val overlayUiState: StateFlow<OverlayUiState> = _overlayUiState.asStateFlow()

    private val _activeMode = MutableStateFlow(AnalysisMode.DIRECT)
    val activeMode: StateFlow<AnalysisMode> = _activeMode.asStateFlow()

    private val _autoActionMode = MutableStateFlow(AutoActionMode.MANUAL)
    val autoActionMode: StateFlow<AutoActionMode> = _autoActionMode.asStateFlow()

    private val _autoActionDelayMs = MutableStateFlow(1000L)
    val autoActionDelayMs: StateFlow<Long> = _autoActionDelayMs.asStateFlow()

    private val _automationStatus = MutableStateFlow(AutomationExecutionStatus())
    val automationStatus: StateFlow<AutomationExecutionStatus> = _automationStatus.asStateFlow()

    private val _customBubbleImagePath = MutableStateFlow<String?>(null)
    val customBubbleImagePath: StateFlow<String?> = _customBubbleImagePath.asStateFlow()

    private val _customBubbleImageRevision = MutableStateFlow(0L)
    val customBubbleImageRevision: StateFlow<Long> = _customBubbleImageRevision.asStateFlow()

    private val _bubbleSize = MutableStateFlow(BubbleSizeOption.MEDIUM)
    val bubbleSize: StateFlow<BubbleSizeOption> = _bubbleSize.asStateFlow()

    private val _bubbleOpacity = MutableStateFlow(1.0f)
    val bubbleOpacity: StateFlow<Float> = _bubbleOpacity.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    @Volatile
    var lastCapturedBitmap: Bitmap? = null
        private set

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
        if (!running) {
            _isBubbleHidden.value = false
            _isDraggingOverHideZone.value = false
            _hasActiveProjection.value = false
            _overlayUiState.value = OverlayUiState.BubbleIdle
            _automationStatus.value = AutomationExecutionStatus()
            clearLastBitmap()
        }
    }

    fun setBubbleHidden(hidden: Boolean) {
        _isBubbleHidden.value = hidden
    }

    fun setDraggingOverHideZone(inZone: Boolean) {
        _isDraggingOverHideZone.value = inZone
    }

    fun setHasActiveProjection(active: Boolean) {
        _hasActiveProjection.value = active
    }

    fun setOverlayUiState(state: OverlayUiState) {
        _overlayUiState.value = state
    }

    fun setActiveMode(mode: AnalysisMode) {
        _activeMode.value = mode
    }

    fun setAutoActionConfig(mode: AutoActionMode, delayMs: Long) {
        _autoActionMode.value = mode
        _autoActionDelayMs.value = delayMs
    }

    fun setAutomationStatus(status: AutomationExecutionStatus) {
        _automationStatus.value = status
    }

    fun updateBubbleAppearance(
        imagePath: String?,
        revision: Long,
        size: BubbleSizeOption,
        opacity: Float
    ) {
        _customBubbleImagePath.value = imagePath
        _customBubbleImageRevision.value = revision
        _bubbleSize.value = size
        _bubbleOpacity.value = opacity
    }

    fun setStatusBannerMessage(message: String?) {
        _statusBannerMessage.value = message
    }

    fun updateLastBitmap(bitmap: Bitmap) {
        val old = lastCapturedBitmap
        lastCapturedBitmap = bitmap
        if (old != null && old !== bitmap && !old.isRecycled) {
            old.recycle()
        }
    }

    fun clearLastBitmap() {
        val old = lastCapturedBitmap
        lastCapturedBitmap = null
        if (old != null && !old.isRecycled) {
            old.recycle()
        }
    }
}
