package com.mayaai.assistant

import android.app.Application
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class State { IDLE, LISTENING, THINKING, SPEAKING, ERROR }

class VoiceViewModel(app: Application) : AndroidViewModel(app) {
    val store = SecureStore(app)
    var state by mutableStateOf(State.IDLE); private set
    var error by mutableStateOf(""); private set
    val turns = mutableStateListOf<Pair<String, String>>()

    private var recognizer: SpeechRecognizer? = null
    private var job: Job? = null
    private var silences = 0

    fun start() { stop(); silences = 0; listen() }

    fun stop() {
        job?.cancel()
        release()
        state = State.IDLE
        error = ""
    }

    private fun release() { recognizer?.destroy(); recognizer = null }

    private fun fail(message: String) { release(); error = message; state = State.ERROR }

    // A fresh recognizer per turn. The mic is closed while MAYA AI speaks.
    private fun listen() {
        release()
        val context = getApplication<Application>()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return fail("Speech recognition unavailable.")
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle) {
                if (recognizer !== r) return
                val text = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                release()
                if (text.isNullOrBlank()) listen() else answer(text)
            }
            override fun onError(code: Int) {
                if (recognizer !== r) return
                val silent = code == SpeechRecognizer.ERROR_NO_MATCH ||
                    code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (silent && ++silences < 4) listen()
                else if (silent) stop()
                else fail("Speech recognition error $code. Tap Start to retry.")
            }
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(t: Int, p: Bundle?) {}
        })
        state = State.LISTENING
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN"))
    }

    private fun answer(text: String) {
        silences = 0
        val gemini = store.load("gemini")
        val eleven = store.load("eleven")
        val voice = store.load("voice")
        if (gemini.isEmpty() || eleven.isEmpty() || voice.isEmpty())
            return fail("Add both API keys and a Voice ID in Settings.")
        job = viewModelScope.launch {
            try {
                state = State.THINKING
                val model = store.load("model").ifEmpty { "gemini-flash-latest" }
                val reply = Api.gemini(gemini, model, turns.takeLast(10) + ("user" to text))
                turns.add("user" to text)
                turns.add("model" to reply)
                val audio = Api.speech(eleven, voice, reply)
                state = State.SPEAKING
                play(audio)
                delay(300)
                listen()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e.message ?: "Something went wrong.")
            }
        }
    }

    private suspend fun play(audio: ByteArray) {
        val file = File(getApplication<Application>().cacheDir, "reply.mp3")
        withContext(Dispatchers.IO) { file.writeBytes(audio) }
        val player = MediaPlayer()
        try {
            suspendCancellableCoroutine { c ->
                player.setOnCompletionListener { c.resume(Unit) }
                player.setOnErrorListener { _, _, _ ->
                    c.resumeWithException(ApiException("Audio playback failed.")); true
                }
                player.setDataSource(file.path)
                player.prepare()
                player.start()
            }
        } finally { player.release() }
    }

    override fun onCleared() = release()
}
