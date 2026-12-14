package com.faris.island.ai

import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Wajib agar sistem menampilkan aplikasi di daftar asisten digital.
 * Tidak pernah membuka mikrofon: setiap permintaan langsung dibatalkan.
 */
class IslandAssistRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback) {
        // Tidak ada AudioRecord. Langsung selesai supaya binder tidak menganggur.
        runCatching { listener.error(SpeechRecognizer.ERROR_CLIENT) }
    }

    override fun onCancel(listener: Callback) {
        runCatching { listener.error(SpeechRecognizer.ERROR_CLIENT) }
    }

    override fun onStopListening(listener: Callback) {
        runCatching { listener.error(SpeechRecognizer.ERROR_CLIENT) }
    }
}
