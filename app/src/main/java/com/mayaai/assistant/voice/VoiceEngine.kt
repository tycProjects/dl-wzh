package com.mayaai.assistant.voice

import android.speech.SpeechRecognizer
import com.mayaai.assistant.commands.CommandExecutor
import com.mayaai.assistant.commands.CommandOutcome
import com.mayaai.assistant.commands.CommandParser
import com.mayaai.assistant.commands.CommandType
import com.mayaai.assistant.commands.NavTarget
import com.mayaai.assistant.commands.ParsedCommand
import com.mayaai.assistant.commands.PendingAction
import com.mayaai.assistant.commands.ConfirmationParser
import com.mayaai.assistant.gemini.Content
import com.mayaai.assistant.gemini.GeminiRepository
import com.mayaai.assistant.gemini.Part
import com.mayaai.assistant.memory.MemoryRepository
import com.mayaai.assistant.network.ApiResult
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.settings.AppSettings
import com.mayaai.assistant.speech.SpeechRecognizerManager
import com.mayaai.assistant.utils.PermissionChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The MAYA AI voice engine: MIC → SpeechRecognizer → text processing → Gemini → ElevenLabs → playback → listen again.
 *
 * State machine: IDLE → LISTENING → PROCESSING → THINKING → SPEAKING → LISTENING … (ERROR on failures).
 * The microphone is NEVER open while MAYA AI is speaking (recognizer is destroyed before playback), so the assistant
 * cannot hear itself. The loop only runs while the app is in the foreground; it is stopped from MainActivity.onStop.
 * All public functions must be called on the main thread.
 */
@Singleton
class VoiceEngine @Inject constructor(
    private val speech: SpeechRecognizerManager,
    private val gemini: GeminiRepository,
    private val speechOutput: SpeechOutput,
    private val memory: MemoryRepository,
    private val executor: CommandExecutor,
    private val settings: AppSettings,
    private val audioFocus: AudioFocusHelper,
    private val permissions: PermissionChecker
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _ui = MutableStateFlow(VoiceUiState())
    val ui: StateFlow<VoiceUiState> = _ui.asStateFlow()

    private val _navigation = MutableSharedFlow<NavTarget>(extraBufferCapacity = 4)
    val navigation: SharedFlow<NavTarget> = _navigation.asSharedFlow()

    private var conversationActive = false
    private var paused = false
    private var turnJob: Job? = null
    private var speakJob: Job? = null
    private var listenJob: Job? = null
    private var silentRestarts = 0
    private var recognizerErrors = 0
    private var nextMessageId = 1L
    private var commandAwaitingPermission: ParsedCommand? = null
    private var navAfterSpeech: NavTarget? = null
    private var stopAfterSpeaking = false

    init {
        scope.launch { speech.events.collect { onSpeechEvent(it) } }
    }

    // ---------------------------------------------------------------- public controls

    /** Starts the hands-free loop. The UI requests RECORD_AUDIO first; this re-checks defensively. */
    fun startConversation() {
        if (conversationActive) return
        if (!permissions.hasMic()) {
            fail(MayaError.MicPermission())
            return
        }
        if (!speech.isAvailable()) {
            fail(MayaError.SpeechUnavailable())
            return
        }
        cancelAllWork()
        memory.beginSession()
        conversationActive = true
        paused = false
        silentRestarts = 0
        recognizerErrors = 0
        navAfterSpeech = null
        update { copy(conversationActive = true, paused = false, error = null, notice = null) }
        beginListening()
    }

    fun stopConversation(message: String? = null) {
        conversationActive = false
        paused = false
        navAfterSpeech = null
        commandAwaitingPermission = null
        cancelAllWork()
        update {
            copy(
                state = VoiceState.IDLE, conversationActive = false, paused = false, partialText = "", level = 0f,
                pending = null, permissionRequest = null, error = null, notice = message ?: notice
            )
        }
    }

    /** Immediately silences MAYA AI; if the conversation is active it goes back to listening. */
    fun stopSpeaking() {
        if (_ui.value.state != VoiceState.SPEAKING) return
        speakJob?.cancel()
        speechOutput.stop()
        audioFocus.abandon()
        if (conversationActive && !paused) {
            beginListening(300)
        } else {
            update { copy(state = if (error != null) VoiceState.ERROR else VoiceState.IDLE) }
        }
    }

    fun pause() {
        if (!conversationActive || paused) return
        paused = true
        listenJob?.cancel()
        speech.destroy()
        val state = _ui.value.state
        if (state == VoiceState.SPEAKING) {
            // Pausing is supported for ElevenLabs audio; the Android fallback voice can only be stopped.
            if (!speechOutput.pause()) {
                speakJob?.cancel()
                speechOutput.stop()
                audioFocus.abandon()
                update { copy(paused = true, state = VoiceState.IDLE) }
                return
            }
            update { copy(paused = true) }
        } else {
            update { copy(paused = true, state = if (state == VoiceState.LISTENING) VoiceState.IDLE else state, level = 0f, partialText = "") }
        }
    }

    fun resume() {
        if (!conversationActive || !paused) return
        paused = false
        update { copy(paused = false) }
        when (_ui.value.state) {
            VoiceState.SPEAKING -> speechOutput.resume()
            VoiceState.PROCESSING, VoiceState.THINKING -> Unit
            else -> beginListening()
        }
    }

    /** Typed input goes through exactly the same pipeline as spoken input. */
    fun submitText(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        processUtterance(t)
    }

    fun confirmPending() {
        val p = _ui.value.pending ?: return
        if (p is PendingAction.ChooseContact) return
        update { copy(pending = null) }
        runTurn { handleOutcome(executor.perform(p), null) }
    }

    fun choosePending(index: Int) {
        val p = _ui.value.pending as? PendingAction.ChooseContact ?: return
        update { copy(pending = null) }
        runTurn { handleOutcome(executor.perform(p, index), null) }
    }

    fun cancelPending() {
        if (_ui.value.pending == null) return
        update { copy(pending = null) }
        runTurn { reply("Theek hai, cancel kar diya.") }
    }

    fun onPermissionResult(granted: Boolean) {
        val cmd = commandAwaitingPermission
        commandAwaitingPermission = null
        update { copy(permissionRequest = null) }
        if (cmd == null) return
        if (!granted) {
            runTurn { reply(MayaError.ContactsPermission().spokenMessage) }
        } else {
            runTurn { handleOutcome(executor.execute(cmd), cmd) }
        }
    }

    fun onMicPermissionDenied() = fail(MayaError.MicPermission())

    fun dismissError() = update { copy(error = null, state = if (state == VoiceState.ERROR) VoiceState.IDLE else state) }

    fun dismissNotice() = update { copy(notice = null) }

    /** Starts a fresh conversation thread (new history entry); clears the on-screen chat. */
    fun newConversation() {
        stopConversation()
        memory.beginSession()
        update { copy(messages = emptyList(), notice = null) }
    }

    // ---------------------------------------------------------------- listening

    private fun beginListening(delayMs: Long = 0) {
        listenJob?.cancel()
        listenJob = scope.launch {
            if (delayMs > 0) delay(delayMs)
            if (!conversationActive || paused) return@launch
            update { copy(state = VoiceState.LISTENING, partialText = "", level = 0f) }
            try {
                speech.start(settings.value.speechLanguage)
            } catch (e: Exception) {
                fail(MayaError.SpeechFailure(e.javaClass.simpleName))
            }
        }
    }

    private fun onSpeechEvent(e: SpeechRecognizerManager.Event) {
        // Anything that arrives while we are not listening (e.g. late events) is ignored.
        if (_ui.value.state != VoiceState.LISTENING) return
        when (e) {
            SpeechRecognizerManager.Event.Ready -> Unit
            is SpeechRecognizerManager.Event.Level -> update { copy(level = e.value) }
            is SpeechRecognizerManager.Event.Partial -> update { copy(partialText = e.text) }
            is SpeechRecognizerManager.Event.Final -> onFinalResult(e.text)
            is SpeechRecognizerManager.Event.Failure -> onRecognitionFailure(e.code)
        }
    }

    private fun onFinalResult(text: String) {
        if (text.isBlank()) {
            onRecognitionFailure(SpeechRecognizer.ERROR_NO_MATCH)
            return
        }
        speech.destroy()
        silentRestarts = 0
        recognizerErrors = 0
        processUtterance(text)
    }

    /** Restart strategy: silence → restart quietly (bounded); busy/client/audio errors → back-off restart (bounded). */
    private fun onRecognitionFailure(code: Int) {
        speech.destroy()
        when (code) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                silentRestarts++
                if (silentRestarts >= MAX_SILENT_RESTARTS) {
                    stopConversation("Kaafi der se kuch suna nahi, isliye listening band kar di. Mic dabakar dobara shuru kijiye.")
                } else {
                    beginListening(RESTART_DELAY_MS)
                }
            }
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail(MayaError.MicPermission())
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                fail(MayaError.Offline())
            ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE ->
                fail(MayaError.SpeechUnavailable())
            else -> {
                // ERROR_CLIENT, ERROR_RECOGNIZER_BUSY, ERROR_AUDIO (mic taken by another app), TOO_MANY_REQUESTS, …
                recognizerErrors++
                if (recognizerErrors > MAX_RECOGNIZER_ERRORS) {
                    fail(MayaError.SpeechFailure("code $code"))
                } else {
                    beginListening(BUSY_RESTART_DELAY_MS * recognizerErrors)
                }
            }
        }
    }

    // ---------------------------------------------------------------- turn handling

    private fun processUtterance(raw: String) {
        runTurn {
            val shown = raw.trim()
            addMessage(true, shown)
            val cmd = CommandParser.parse(shown)
            val pending = _ui.value.pending
            if (pending != null) {
                handlePendingReply(pending, cmd.raw.ifBlank { shown })
                return@runTurn
            }
            if (cmd.type == CommandType.CHAT) {
                if (cmd.raw.isBlank()) reply("Ji sir, boliye.") else chat(cmd.raw)
            } else {
                handleOutcome(executor.execute(cmd), cmd)
            }
        }
    }

    /** Interrupts listening/speaking and runs [block] as the single active turn. */
    private fun runTurn(block: suspend () -> Unit) {
        listenJob?.cancel()
        speech.destroy()
        speakJob?.cancel()
        speechOutput.stop()
        audioFocus.abandon()
        turnJob?.cancel()
        turnJob = scope.launch {
            update { copy(state = VoiceState.PROCESSING, partialText = "", level = 0f, error = null, notice = null) }
            block()
        }
    }

    private fun handlePendingReply(pending: PendingAction, text: String) {
        when (ConfirmationParser.parse(text)) {
            ConfirmationParser.Decision.NO -> {
                update { copy(pending = null) }
                reply("Theek hai, cancel kar diya.")
            }
            ConfirmationParser.Decision.YES -> {
                if (pending is PendingAction.ChooseContact) {
                    reply("Sir, screen par se sahi contact chuniye.")
                } else {
                    update { copy(pending = null) }
                    scope.launch { handleOutcome(executor.perform(pending), null) }
                }
            }
            ConfirmationParser.Decision.UNKNOWN -> reply(pending.prompt)
        }
    }

    private suspend fun chat(text: String) {
        update { copy(state = VoiceState.THINKING) }
        val history = _ui.value.messages.dropLast(1).takeLast(MAX_CONTEXT_MESSAGES)
            .map { Content(role = if (it.fromUser) "user" else "model", parts = listOf(Part(text = it.text))) }
        val facts = memory.activeFacts()
        when (val result = gemini.chat(history, text, facts)) {
            is ApiResult.Success -> {
                memory.saveExchange(text, result.value)?.let { err -> update { copy(notice = err.uiMessage) } }
                reply(result.value)
            }
            is ApiResult.Failure -> {
                val err = result.error
                if (err.fatal) fail(err, speak = true) else replyError(err)
            }
        }
    }

    private fun handleOutcome(outcome: CommandOutcome, cmd: ParsedCommand?) {
        when (outcome) {
            is CommandOutcome.Done -> reply(outcome.spoken)
            is CommandOutcome.Navigate -> {
                navAfterSpeech = outcome.target
                reply(outcome.spoken)
            }
            is CommandOutcome.Confirm -> {
                update { copy(pending = outcome.action) }
                reply(outcome.action.prompt)
            }
            is CommandOutcome.NeedsPermission -> {
                commandAwaitingPermission = cmd
                update { copy(permissionRequest = outcome.permission) }
                reply(outcome.spoken)
            }
            is CommandOutcome.StopConversation -> {
                addMessage(false, outcome.spoken)
                stopAfterSpeaking = true
                speakThenListen(outcome.spoken)
            }
            is CommandOutcome.Failed -> replyError(outcome.error)
        }
    }

    // ---------------------------------------------------------------- speaking

    /** Shows and speaks a non-fatal error; the conversation continues. */
    private fun replyError(error: MayaError) {
        update { copy(notice = error.uiMessage) }
        reply(error.spokenMessage)
    }

    private fun reply(text: String) {
        if (text.isBlank()) {
            afterSpeech()
            return
        }
        addMessage(false, text)
        speakThenListen(text)
    }

    private fun speakThenListen(text: String) {
        speakJob?.cancel()
        speakJob = scope.launch {
            update { copy(state = VoiceState.SPEAKING, partialText = "", level = 0f) }
            speech.destroy() // microphone closed while speaking – prevents MAYA AI hearing itself
            audioFocus.request { onAudioFocusLost() }
            val outcome = try {
                speechOutput.speak(text)
            } finally {
                audioFocus.abandon()
            }
            when (outcome) {
                is SpeakOutcome.Fallback ->
                    update { copy(notice = "${outcome.reason.uiMessage} – Android ki built-in voice (fallback) use hui.") }
                is SpeakOutcome.Failed ->
                    update { copy(notice = "Awaaz play nahi hui: ${outcome.reason.uiMessage}") }
                SpeakOutcome.ElevenLabs -> Unit
            }
            afterSpeech()
        }
    }

    private fun afterSpeech() {
        if (stopAfterSpeaking) {
            stopAfterSpeaking = false
            stopConversation()
            return
        }
        val nav = navAfterSpeech
        if (nav != null) {
            navAfterSpeech = null
            update { copy(state = VoiceState.IDLE) }
            _navigation.tryEmit(nav)
            return
        }
        if (conversationActive && !paused) {
            beginListening(POST_SPEECH_DELAY_MS)
        } else {
            update { copy(state = VoiceState.IDLE) }
        }
    }

    /** Another app took audio focus (incoming call, other media): pause instead of talking over it. */
    private fun onAudioFocusLost() {
        scope.launch { pause() }
    }

    // ---------------------------------------------------------------- failure / bookkeeping

    private fun fail(error: MayaError, speak: Boolean = false) {
        conversationActive = false
        paused = false
        listenJob?.cancel()
        speech.destroy()
        update { copy(conversationActive = false, paused = false, state = VoiceState.ERROR, error = error, partialText = "", level = 0f) }
        if (speak) {
            speakJob?.cancel()
            speakJob = scope.launch {
                update { copy(state = VoiceState.SPEAKING) }
                try {
                    speechOutput.speak(error.spokenMessage)
                } finally {
                    update { if (state == VoiceState.SPEAKING) copy(state = VoiceState.ERROR) else this }
                }
            }
        }
    }

    private fun cancelAllWork() {
        turnJob?.cancel()
        speakJob?.cancel()
        listenJob?.cancel()
        speechOutput.stop()
        audioFocus.abandon()
        speech.destroy()
    }

    private fun addMessage(fromUser: Boolean, text: String) {
        val msg = ChatMessage(nextMessageId++, fromUser, text, System.currentTimeMillis())
        update { copy(messages = (messages + msg).takeLast(MAX_UI_MESSAGES)) }
    }

    private fun update(block: VoiceUiState.() -> VoiceUiState) = _ui.update { it.block() }

    private companion object {
        const val MAX_SILENT_RESTARTS = 5
        const val MAX_RECOGNIZER_ERRORS = 3
        const val RESTART_DELAY_MS = 250L
        const val BUSY_RESTART_DELAY_MS = 700L
        const val POST_SPEECH_DELAY_MS = 500L
        const val MAX_CONTEXT_MESSAGES = 20
        const val MAX_UI_MESSAGES = 200

        // SpeechRecognizer.ERROR_LANGUAGE_* exist only on API 31+; the integer values are fixed by the platform.
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13
    }
}
