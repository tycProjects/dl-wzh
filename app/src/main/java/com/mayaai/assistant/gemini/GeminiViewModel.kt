package com.mayaai.assistant.gemini

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mayaai.assistant.network.ApiResult
import com.mayaai.assistant.security.CredentialsRepository
import com.mayaai.assistant.security.CredentialsState
import com.mayaai.assistant.settings.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GeminiSettingsUi(
    val busy: Boolean = false,
    /** Result of the last save/test action. [isError] decides the colour. */
    val message: String? = null,
    val isError: Boolean = false,
    val models: List<String> = emptyList(),
)

/** Gemini part of the API Settings screen: save/delete key, test connection, choose model. */
@HiltViewModel
class GeminiViewModel @Inject constructor(
    private val credentials: CredentialsRepository,
    private val repository: GeminiRepository,
    private val settings: AppSettings,
) : ViewModel() {

    val snapshot: StateFlow<CredentialsState> = credentials.state

    private val _ui = MutableStateFlow(GeminiSettingsUi())
    val ui: StateFlow<GeminiSettingsUi> = _ui.asStateFlow()

    fun saveKey(key: String) {
        credentials.saveGeminiKey(key).fold(
            onSuccess = { _ui.update { it.copy(message = "Gemini API key securely saved.", isError = false) } },
            onFailure = { e -> _ui.update { it.copy(message = e.message ?: "Could not save the key.", isError = true) } },
        )
    }

    fun deleteKey() {
        credentials.deleteGeminiKey()
        _ui.update { it.copy(message = "Gemini API key deleted.", isError = false, models = emptyList()) }
    }

    fun testConnection() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, message = null) }
            when (val r = repository.testConnection(apiKeyOverride = null, modelOverride = null)) {
                is ApiResult.Success -> _ui.update { it.copy(busy = false, message = r.value, isError = false) }
                is ApiResult.Failure -> _ui.update { it.copy(busy = false, message = r.error.uiMessage, isError = true) }
            }
        }
    }

    fun loadModels() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, message = null) }
            when (val r = repository.listModels(apiKeyOverride = null)) {
                is ApiResult.Success -> _ui.update {
                    it.copy(busy = false, models = r.value, message = "${r.value.size} models available.", isError = false)
                }
                is ApiResult.Failure -> _ui.update { it.copy(busy = false, message = r.error.uiMessage, isError = true) }
            }
        }
    }

    /** Blank resets to the default alias. */
    fun setModel(model: String) {
        settings.setGeminiModel(model)
        _ui.update { it.copy(message = "Model set to ${settings.value.geminiModel}.", isError = false) }
    }
}
