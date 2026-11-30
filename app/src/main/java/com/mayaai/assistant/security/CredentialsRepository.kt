package com.mayaai.assistant.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the UI may know about stored credentials. Full secrets never leave [CredentialsRepository]. */
data class CredentialsState(
    val hasGeminiKey: Boolean = false,
    val geminiMasked: String = "",
    val hasElevenKey: Boolean = false,
    val elevenMasked: String = "",
    val voiceId: String = "",
    /** Non-null when a stored credential could not be decrypted and was cleared. */
    val corruptedNotice: String? = null,
)

/**
 * Gemini and ElevenLabs credentials are stored as separate encrypted entries.
 * Handles missing credentials (null) and corrupted entries (cleared + notice).
 */
class CredentialsRepository(private val store: SecureStore) {
    private val _state = MutableStateFlow(CredentialsState())
    val state: StateFlow<CredentialsState> = _state.asStateFlow()

    private var corruptedNotice: String? = null

    init {
        refresh()
    }

    fun geminiKey(): String? = readOrNull(K_GEMINI_KEY, "Gemini API key")
    fun elevenKey(): String? = readOrNull(K_ELEVEN_KEY, "ElevenLabs API key")
    fun voiceId(): String? = readOrNull(K_ELEVEN_VOICE, "ElevenLabs Voice ID")

    fun saveGeminiKey(key: String): Result<Unit> = save(K_GEMINI_KEY, clean(key), "API key")
    fun saveElevenKey(key: String): Result<Unit> = save(K_ELEVEN_KEY, clean(key), "API key")
    fun saveVoiceId(id: String): Result<Unit> = save(K_ELEVEN_VOICE, clean(id), "Voice ID")

    fun deleteGeminiKey() = delete(K_GEMINI_KEY)
    fun deleteElevenKey() = delete(K_ELEVEN_KEY)
    fun deleteVoiceId() = delete(K_ELEVEN_VOICE)

    /** Deletes the ElevenLabs API key and Voice ID together. */
    fun deleteElevenCredentials() {
        store.remove(K_ELEVEN_KEY)
        store.remove(K_ELEVEN_VOICE)
        refresh()
    }

    fun clearCorruptedNotice() {
        corruptedNotice = null
        refresh()
    }

    private fun clean(raw: String): String = raw.trim().replace("\n", "").replace("\r", "").replace(" ", "")

    private fun save(name: String, value: String, label: String): Result<Unit> {
        if (value.length < MIN_LENGTH) {
            return Result.failure(IllegalArgumentException("That doesn't look like a valid $label."))
        }
        return try {
            store.put(name, value)
            corruptedNotice = null
            refresh()
            Result.success(Unit)
        } catch (e: SecureStoreException) {
            Result.failure(e)
        }
    }

    private fun delete(name: String) {
        store.remove(name)
        refresh()
    }

    private fun readOrNull(name: String, label: String): String? = when (val r = store.read(name)) {
        is SecureRead.Value -> r.value.takeIf { it.isNotBlank() }
        SecureRead.Missing -> null
        SecureRead.Corrupted -> {
            store.remove(name)
            corruptedNotice = "The stored $label was unreadable and has been cleared. Please enter it again."
            refresh()
            null
        }
    }

    private fun refresh() {
        val gemini = peek(K_GEMINI_KEY)
        val eleven = peek(K_ELEVEN_KEY)
        val voice = peek(K_ELEVEN_VOICE)
        _state.value = CredentialsState(
            hasGeminiKey = gemini != null,
            geminiMasked = gemini?.let(Masking::maskKey).orEmpty(),
            hasElevenKey = eleven != null,
            elevenMasked = eleven?.let(Masking::maskKey).orEmpty(),
            voiceId = voice.orEmpty(),
            corruptedNotice = corruptedNotice,
        )
    }

    /** Like readOrNull but does not recurse into refresh() when it finds corruption. */
    private fun peek(name: String): String? = when (val r = store.read(name)) {
        is SecureRead.Value -> r.value.takeIf { it.isNotBlank() }
        SecureRead.Missing -> null
        SecureRead.Corrupted -> {
            store.remove(name)
            corruptedNotice = "A stored credential was unreadable and has been cleared. Please enter it again."
            null
        }
    }

    private companion object {
        const val K_GEMINI_KEY = "gemini_api_key"
        const val K_ELEVEN_KEY = "elevenlabs_api_key"
        const val K_ELEVEN_VOICE = "elevenlabs_voice_id"
        const val MIN_LENGTH = 8
    }
}
