package com.mayaai.assistant.elevenlabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mayaai.assistant.network.ApiResult
import com.mayaai.assistant.network.toMayaError
import com.mayaai.assistant.security.CredentialsRepository
import com.mayaai.assistant.security.CredentialsState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ElevenLabsSettingsUi(
    val busy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
)

/** ElevenLabs part of the API Settings screen: key, Voice ID, and a real "Test Voice" request. */
@HiltViewModel
class ElevenLabsViewModel @Inject constructor(
    private val credentials: CredentialsRepository,
    private val repository: ElevenLabsRepository,
    private val player: AudioPlayer,
) : ViewModel() {

    val snapshot: StateFlow<CredentialsState> = credentials.state

    private val _ui = MutableStateFlow(ElevenLabsSettingsUi())
    val ui: StateFlow<ElevenLabsSettingsUi> = _ui.asStateFlow()

    private var testJob: Job? = null

    fun saveKey(key: String) = report(credentials.saveElevenKey(key), "ElevenLabs API key securely saved.")

    fun saveVoiceId(id: String) = report(credentials.saveVoiceId(id), "Voice ID saved.")

    fun deleteKey() {
        credentials.deleteElevenKey()
        _ui.update { it.copy(message = "ElevenLabs API key deleted.", isError = false) }
    }

    fun deleteVoiceId() {
        credentials.deleteVoiceId()
        _ui.update { it.copy(message = "Voice ID deleted.", isError = false) }
    }

    /** Real ElevenLabs request with the saved key + Voice ID, then plays the returned audio. */
    fun testVoice() {
        testJob?.cancel()
        testJob = viewModelScope.launch {
            _ui.update { it.copy(busy = true, message = null) }
            when (val r = repository.synthesize("Hello, I am MAYA AI. Voice test successful.")) {
                is ApiResult.Failure -> _ui.update { it.copy(busy = false, message = r.error.uiMessage, isError = true) }
                is ApiResult.Success -> {
                    val file = r.value
                    try {
                        _ui.update { it.copy(message = "Voice generated - playing...", isError = false) }
                        player.play(file)
                        _ui.update { it.copy(busy = false, message = "Voice test successful.", isError = false) }
                    } catch (e: CancellationException) {
                        player.stop()
                        throw e
                    } catch (e: Exception) {
                        _ui.update { it.copy(busy = false, message = e.toMayaError().uiMessage, isError = true) }
                    } finally {
                        file.delete()
                    }
                }
            }
        }
    }

    fun stopTest() {
        testJob?.cancel()
        player.stop()
        _ui.update { it.copy(busy = false) }
    }

    override fun onCleared() {
        player.stop()
        super.onCleared()
    }

    private fun report(result: Result<Unit>, okMessage: String) {
        result.fold(
            onSuccess = { _ui.update { it.copy(message = okMessage, isError = false) } },
            onFailure = { e -> _ui.update { it.copy(message = e.message ?: "Could not save.", isError = true) } },
        )
    }
}
