package com.mayaai.assistant.vision

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mayaai.assistant.gemini.GeminiRepository
import com.mayaai.assistant.gemini.PromptBuilder
import com.mayaai.assistant.memory.MemoryRepository
import com.mayaai.assistant.network.ApiResult
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.toMayaError
import com.mayaai.assistant.voice.SpeakOutcome
import com.mayaai.assistant.voice.SpeechOutput
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class VisionUiState(
    val bitmap: Bitmap? = null,
    val analyzing: Boolean = false,
    val speaking: Boolean = false,
    val result: String? = null,
    val error: MayaError? = null,
    val notice: String? = null
)

/** Shared by Photo Analysis (gallery) and Camera Vision. Analysis always uses the image currently shown on screen. */
@HiltViewModel
class VisionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gemini: GeminiRepository,
    private val speechOutput: SpeechOutput,
    private val memory: MemoryRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(VisionUiState())
    val ui: StateFlow<VisionUiState> = _ui.asStateFlow()

    private var current: PreparedImage? = null
    private var job: Job? = null

    fun loadFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                setImage(withContext(Dispatchers.IO) { ImageUtils.fromUri(context, uri) })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(error = e.toMayaError()) }
            }
        }
    }

    fun setImage(image: PreparedImage) {
        current = image
        _ui.update { it.copy(bitmap = image.bitmap, result = null, error = null, notice = null) }
    }

    fun reportError(error: MayaError) {
        _ui.update { it.copy(error = error) }
    }

    fun clearError() = _ui.update { it.copy(error = null) }

    /** Sends the current image to Gemini; optionally speaks the answer via ElevenLabs. Returns the running job. */
    fun analyze(prompt: String, speak: Boolean): Job {
        job?.cancel()
        val image = current
        val newJob = viewModelScope.launch {
            if (image == null) return@launch
            _ui.update { it.copy(analyzing = true, error = null, notice = null, result = null) }
            when (val r = gemini.analyzeImage(image.jpeg, prompt.ifBlank { PromptBuilder.IMAGE_DEFAULT_PROMPT }, memory.activeFacts())) {
                is ApiResult.Success -> {
                    _ui.update { it.copy(analyzing = false, result = r.value) }
                    if (speak) speakResult(r.value)
                }
                is ApiResult.Failure -> _ui.update { it.copy(analyzing = false, error = r.error) }
            }
        }
        job = newJob
        return newJob
    }

    private suspend fun speakResult(text: String) {
        _ui.update { it.copy(speaking = true) }
        try {
            when (val outcome = speechOutput.speak(text)) {
                is SpeakOutcome.Fallback -> _ui.update { it.copy(notice = "${outcome.reason.uiMessage} - Android voice (fallback) used.") }
                is SpeakOutcome.Failed -> _ui.update { it.copy(notice = "Voice playback failed: ${outcome.reason.uiMessage}") }
                SpeakOutcome.ElevenLabs -> Unit
            }
        } finally {
            _ui.update { it.copy(speaking = false) }
        }
    }

    fun stopSpeaking() {
        job?.cancel()
        speechOutput.stop()
        _ui.update { it.copy(speaking = false, analyzing = false) }
    }

    override fun onCleared() {
        speechOutput.stop()
        super.onCleared()
    }
}
