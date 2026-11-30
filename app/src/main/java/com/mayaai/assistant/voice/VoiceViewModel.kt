package com.mayaai.assistant.voice

import androidx.lifecycle.ViewModel
import com.mayaai.assistant.commands.NavTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Thin UI adapter over the singleton [VoiceEngine] (the engine outlives screens/ViewModels). */
@HiltViewModel
class VoiceViewModel @Inject constructor(private val engine: VoiceEngine) : ViewModel() {
    val ui: StateFlow<VoiceUiState> = engine.ui
    val navigation: SharedFlow<NavTarget> = engine.navigation

    fun start() = engine.startConversation()
    fun stop() = engine.stopConversation()
    fun stopSpeaking() = engine.stopSpeaking()
    fun pause() = engine.pause()
    fun resume() = engine.resume()
    fun submitText(text: String) = engine.submitText(text)
    fun confirm() = engine.confirmPending()
    fun cancelPending() = engine.cancelPending()
    fun choose(index: Int) = engine.choosePending(index)
    fun onPermissionResult(granted: Boolean) = engine.onPermissionResult(granted)
    fun onMicDenied() = engine.onMicPermissionDenied()
    fun dismissError() = engine.dismissError()
    fun dismissNotice() = engine.dismissNotice()
    fun newConversation() = engine.newConversation()
}
