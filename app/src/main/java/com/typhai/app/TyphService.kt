package com.typhai.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import java.util.Locale

/**
 * Главная служба TYPH: живёт как служба спец. возможностей, показывает персонажа поверх экрана
 * и даёт агенту «руки» (нажатия, рисование) и «глаза» (снимок экрана).
 */
class TyphService : AccessibilityService(), TextToSpeech.OnInitListener {

    companion object {
        @Volatile var instance: TyphService? = null
    }

    val main = Handler(Looper.getMainLooper())
    lateinit var overlay: Overlay
    lateinit var hands: Hands
    private lateinit var agent: Agent

    @Volatile var speak = true
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        speak = Prefs.speak(this)
        hands = Hands(this)
        agent = Agent(this)
        overlay = Overlay(this)
        tts = TextToSpeech(this, this)
        overlay.show()
        say("Привет! Я TYPH ✦ Нажми на меня и скажи, что сделать.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("ru", "RU")
            ttsReady = true
        }
    }

    // ---------- действия, вызываемые панелью (главный поток) ----------

    /** Реплика: облачко + озвучка. Можно звать из любого потока. */
    fun say(text: String) {
        overlay.say(text)
        if (speak && ttsReady) {
            val clean = text.replace(Regex("[^\\p{L}\\p{N}\\s.,!?:;()-]"), "").trim()
            if (clean.isNotEmpty()) tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "typh")
        }
    }

    fun runGoal(goal: String) {
        agent.run(goal, describeOnly = false)
    }

    fun describe() {
        agent.run("Коротко опиши, что сейчас на экране. Ничего не нажимай.", describeOnly = true)
    }

    fun stopAll() {
        agent.stop()
        tts?.stop()
        main.post { overlay.hideBubble() }
    }

    fun toggleSpeak() {
        speak = !speak
        Prefs.setSpeak(this, speak)
        if (!speak) tts?.stop()
    }

    fun removeSelf() {
        stopAll()
        disableSelf()
    }

    fun onAgentFinished() {
        overlay.setBusy(false)
    }

    fun listen() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            say("Дай доступ к микрофону в приложении TYPH AI.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            say("На телефоне нет распознавания речи.")
            return
        }
        recognizer?.destroy()
        val sr = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { overlay.say("Слушаю… 🎤") }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { say("Не расслышала. Скажи ещё раз.") }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) say("Не расслышала. Скажи ещё раз.") else runGoal(t)
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
        }
        sr.startListening(i)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        shutdown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        if (instance === this) instance = null
        if (::agent.isInitialized) agent.stop()
        if (::overlay.isInitialized) overlay.destroy()
        recognizer?.destroy(); recognizer = null
        tts?.shutdown(); tts = null; ttsReady = false
    }
}
