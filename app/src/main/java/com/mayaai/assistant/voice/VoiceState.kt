package com.mayaai.assistant.voice

import com.mayaai.assistant.commands.PendingAction
import com.mayaai.assistant.network.MayaError

/** The voice engine's state machine. The UI renders exactly this value. */
enum class VoiceState { IDLE, LISTENING, PROCESSING, THINKING, SPEAKING, ERROR }

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val timestamp: Long
)

data class VoiceUiState(
    val state: VoiceState = VoiceState.IDLE,
    /** True while a hands-free conversation loop is running (listen → think → speak → listen…). */
    val conversationActive: Boolean = false,
    val paused: Boolean = false,
    val partialText: String = "",
    val messages: List<ChatMessage> = emptyList(),
    /** Microphone level 0..1 (real recognizer RMS) while LISTENING. */
    val level: Float = 0f,
    val error: MayaError? = null,
    /** Non-fatal information, e.g. "ElevenLabs failed – Android voice used". */
    val notice: String? = null,
    val pending: PendingAction? = null,
    /** Runtime permission the UI must request on behalf of the engine (contacts). */
    val permissionRequest: String? = null
)
