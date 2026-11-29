package com.example.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AnimatedVideoResult
import com.example.ai.FrameAnalysisResult
import com.example.ai.TranscriptionResult
import com.example.ai.VeloCutAiService
import com.example.engine.MediaProcessor
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val TAG = "AiStudioViewModel"

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data class Loading(val status: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class TtsOutput(
    val audioFile: File,
    val label: String,
    val sourceEngine: String
)

data class LiveMessage(
    val role: String, // "You" or "Director"
    val text: String
)

data class AiStudioUiState(
    val ttsState: AiTaskState<TtsOutput> = AiTaskState.Idle,
    val imageState: AiTaskState<Pair<Bitmap, File>> = AiTaskState.Idle,
    val animateState: AiTaskState<AnimatedVideoResult> = AiTaskState.Idle,
    val analysisState: AiTaskState<FrameAnalysisResult> = AiTaskState.Idle,
    val transcribeState: AiTaskState<TranscriptionResult> = AiTaskState.Idle,
    val isRecordingTranscribeMic: Boolean = false,
    val isLiveConnected: Boolean = false,
    val isLiveListening: Boolean = false,
    val liveStatus: String = "Tap Connect to talk with your AI Video Director (gemini-3.8-live)",
    val liveError: String? = null,
    val liveMessages: List<LiveMessage> = emptyList()
)

class AiStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val aiService = VeloCutAiService(application)
    val mediaProcessor = MediaProcessor(application)

    private val _uiState = MutableStateFlow(AiStudioUiState())
    val uiState: StateFlow<AiStudioUiState> = _uiState.asStateFlow()

    private var previewPlayer: MediaPlayer? = null
    private var offlineTts: TextToSpeech? = null
    private var offlineTtsReady = false

    @OptIn(PublicPreviewAPI::class)
    private var liveSession: LiveSession? = null
    private var liveReceiveJob: Job? = null
    private var liveMicJob: Job? = null
    private var liveAudioTrack: AudioTrack? = null

    init {
        offlineTts = TextToSpeech(application) { status ->
            offlineTtsReady = (status == TextToSpeech.SUCCESS)
            if (offlineTtsReady) {
                offlineTts?.language = Locale.US
            }
        }
    }

    // 1. Text-to-Speech (gemini-3.8-flash-tts + optional offline device TTS)
    fun generateGeminiTts(script: String, tone: String) {
        if (script.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(ttsState = AiTaskState.Loading("Synthesizing voiceover with gemini-3.8-flash-tts...")) }
            try {
                val (bytes, ext) = aiService.synthesizeSpeech(script, tone)
                val file = mediaProcessor.saveAudioBytesToLocalMedia(bytes, ext, "gemini_tts")
                _uiState.update {
                    it.copy(
                        ttsState = AiTaskState.Success(
                            TtsOutput(file, "AI Voice (${tone.ifBlank { "Studio" }})", "gemini-3.8-flash-tts")
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update { it.copy(ttsState = AiTaskState.Error("TTS timed out after 60s. Please retry.")) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed", e)
                _uiState.update { it.copy(ttsState = AiTaskState.Error(e.localizedMessage ?: "TTS generation failed.")) }
            }
        }
    }

    fun generateOfflineTts(script: String) {
        if (script.isBlank()) return
        if (!offlineTtsReady || offlineTts == null) {
            _uiState.update { it.copy(ttsState = AiTaskState.Error("On-device TTS engine is still initializing.")) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(ttsState = AiTaskState.Loading("Synthesizing offline voiceover (0 MB data)...")) }
            try {
                val outDir = File(getApplication<Application>().filesDir, "studio_media").apply { mkdirs() }
                val outFile = File(outDir, "offline_tts_${System.currentTimeMillis()}.wav")
                val result = offlineTts?.synthesizeToFile(script, null, outFile, "vc_tts_${System.currentTimeMillis()}")
                if (result == TextToSpeech.SUCCESS) {
                    // Wait briefly for Android TTS synthesis file flush
                    var waited = 0
                    while ((!outFile.exists() || outFile.length() < 128L) && waited < 4000) {
                        kotlinx.coroutines.delay(150L)
                        waited += 150
                    }
                    if (outFile.exists() && outFile.length() > 44L) {
                        _uiState.update {
                            it.copy(ttsState = AiTaskState.Success(TtsOutput(outFile, "Offline Voiceover", "On-Device Offline TTS")))
                        }
                    } else {
                        _uiState.update { it.copy(ttsState = AiTaskState.Error("Offline TTS could not write audio file on this device.")) }
                    }
                } else {
                    _uiState.update { it.copy(ttsState = AiTaskState.Error("Offline TTS synthesis failed.")) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(ttsState = AiTaskState.Error(e.localizedMessage ?: "Offline TTS error")) }
            }
        }
    }

    fun playAudioPreview(file: File) {
        runCatching {
            previewPlayer?.release()
            previewPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                start()
            }
        }
    }

    // 2. Live Voice Director (gemini-3.8-live)
    @OptIn(PublicPreviewAPI::class)
    @SuppressLint("MissingPermission")
    fun connectLiveDirector() {
        viewModelScope.launch {
            _uiState.update { it.copy(liveStatus = "Connecting to gemini-3.8-live...", liveError = null) }
            try {
                val session = aiService.liveDirectorModel.connect()
                liveSession = session
                _uiState.update {
                    it.copy(
                        isLiveConnected = true,
                        liveStatus = "Live with AI Director (gemini-3.8-live)",
                        liveMessages = it.liveMessages + LiveMessage("Director", "Connected! Ask me for hooks, pacing, or scene ideas.")
                    )
                }

                // Listen for real-time audio & text responses
                liveReceiveJob?.cancel()
                liveReceiveJob = viewModelScope.launch(Dispatchers.IO) {
                    try {
                        session.receive().collect { serverMsg ->
                            if (serverMsg is LiveServerContent) {
                                val transcriptText = serverMsg.outputTranscription?.text
                                if (!transcriptText.isNullOrBlank()) {
                                    _uiState.update { st ->
                                        st.copy(liveMessages = st.liveMessages + LiveMessage("Director", transcriptText))
                                    }
                                }
                                val parts = serverMsg.content?.parts.orEmpty()
                                parts.filterIsInstance<TextPart>().forEach { part ->
                                    if (part.text.isNotBlank()) {
                                        _uiState.update { st ->
                                            st.copy(liveMessages = st.liveMessages + LiveMessage("Director", part.text))
                                        }
                                    }
                                }
                                parts.filterIsInstance<InlineDataPart>().forEach { audioPart ->
                                    if (audioPart.inlineData.isNotEmpty()) {
                                        playPcmChunk(audioPart.inlineData)
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Live receive error", e)
                        _uiState.update { it.copy(liveError = e.localizedMessage ?: "Live stream ended.") }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect to gemini-3.8-live", e)
                _uiState.update {
                    it.copy(
                        isLiveConnected = false,
                        liveStatus = "Disconnected",
                        liveError = e.localizedMessage ?: "Could not connect to gemini-3.8-live."
                    )
                }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    @SuppressLint("MissingPermission")
    fun startLiveMicTalk() {
        val session = liveSession ?: return
        if (_uiState.value.isLiveListening) return
        _uiState.update { it.copy(isLiveListening = true, liveStatus = "Listening... speak now") }
        liveMicJob?.cancel()
        liveMicJob = viewModelScope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
            try {
                recorder.startRecording()
                val buffer = ByteArray(minBuf)
                while (isActive && _uiState.value.isLiveListening) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        val slice = buffer.copyOf(read)
                        session.sendAudioRealtime(InlineData(slice, "audio/pcm;rate=16000"))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live mic streaming error", e)
                _uiState.update { it.copy(liveError = e.localizedMessage) }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                _uiState.update { it.copy(isLiveListening = false, liveStatus = "Live with AI Director (gemini-3.8-live)") }
            }
        }
    }

    fun stopLiveMicTalk() {
        liveMicJob?.cancel()
        liveMicJob = null
        _uiState.update { it.copy(isLiveListening = false) }
    }

    @OptIn(PublicPreviewAPI::class)
    fun sendLiveTextPrompt(prompt: String) {
        if (prompt.isBlank()) return
        _uiState.update { it.copy(liveMessages = it.liveMessages + LiveMessage("You", prompt), liveError = null) }
        viewModelScope.launch {
            try {
                val session = liveSession
                if (session != null && _uiState.value.isLiveConnected) {
                    session.send(content { text(prompt) })
                } else {
                    val reply = aiService.askDirectorQuickReply(prompt)
                    _uiState.update { it.copy(liveMessages = it.liveMessages + LiveMessage("Director", reply)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Director message failed", e)
                _uiState.update { it.copy(liveError = e.localizedMessage ?: "Failed to reach AI Director.") }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    fun disconnectLiveDirector() {
        stopLiveMicTalk()
        liveReceiveJob?.cancel()
        liveReceiveJob = null
        viewModelScope.launch {
            runCatching { liveSession?.close() }
            liveSession = null
        }
        runCatching { liveAudioTrack?.stop(); liveAudioTrack?.release() }
        liveAudioTrack = null
        _uiState.update {
            it.copy(
                isLiveConnected = false,
                isLiveListening = false,
                liveStatus = "Tap Connect to talk with your AI Video Director (gemini-3.8-live)"
            )
        }
    }

    private fun playPcmChunk(pcm: ByteArray) {
        try {
            if (liveAudioTrack == null) {
                val sampleRate = 24000
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4800)
                liveAudioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                    .apply { play() }
            }
            liveAudioTrack?.write(pcm, 0, pcm.size)
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack write error", e)
        }
    }

    // 3. Create & Edit Images (gemini-nano-banana-2.1)
    fun generateOrEditImage(prompt: String, sourceUri: Uri?) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(imageState = AiTaskState.Loading("Generating with gemini-nano-banana-2.1 (may take 30-60s)...")) }
            try {
                val inputBitmap = sourceUri?.let { loadScaledBitmap(it, 1024) }
                val generated = aiService.generateOrEditImage(prompt, inputBitmap)
                val savedFile = mediaProcessor.saveBitmapToLocalMedia(generated, "nano_banana")
                _uiState.update { it.copy(imageState = AiTaskState.Success(generated to savedFile)) }
            } catch (e: TimeoutCancellationException) {
                _uiState.update { it.copy(imageState = AiTaskState.Error("Image generation timed out after 60s.")) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _uiState.update { it.copy(imageState = AiTaskState.Error(e.localizedMessage ?: "Image generation failed.")) }
            }
        }
    }

    // 4. Animate Image into Video (gemini-omni-1.2-flash)
    fun animatePhotoToVideo(photoUri: Uri, motionPrompt: String, aspectRatio: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(animateState = AiTaskState.Loading("Animating $aspectRatio video with gemini-omni-1.2-flash..."))
            }
            try {
                val bmp = loadScaledBitmap(photoUri, 1280)
                    ?: throw IllegalStateException("Could not decode selected photo.")
                val result = aiService.animateImageIntoVideo(
                    sourceBitmap = bmp,
                    motionPrompt = motionPrompt.ifBlank { "Smooth cinematic push-in with subtle parallax" },
                    aspectRatio = aspectRatio
                )
                _uiState.update { it.copy(animateState = AiTaskState.Success(result)) }
            } catch (e: TimeoutCancellationException) {
                _uiState.update { it.copy(animateState = AiTaskState.Error("Video animation timed out after 60s.")) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Animate image to video failed", e)
                _uiState.update { it.copy(animateState = AiTaskState.Error(e.localizedMessage ?: "Video animation failed.")) }
            }
        }
    }

    // 5. Analyze Images (gemini-4-neon)
    fun analyzePhoto(photoUri: Uri, question: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(analysisState = AiTaskState.Loading("Analyzing frame & color profile with gemini-4-neon...")) }
            try {
                val bmp = loadScaledBitmap(photoUri, 1024)
                    ?: throw IllegalStateException("Could not decode image.")
                val result = aiService.analyzeImage(bmp, question)
                _uiState.update { it.copy(analysisState = AiTaskState.Success(result)) }
            } catch (e: TimeoutCancellationException) {
                _uiState.update { it.copy(analysisState = AiTaskState.Error("Analysis timed out after 60s.")) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                _uiState.update { it.copy(analysisState = AiTaskState.Error(e.localizedMessage ?: "Image analysis failed.")) }
            }
        }
    }

    // 6. Transcribe Audio (gemini-3.5-transcribe)
    fun startTranscribeMicRecording() {
        val result = mediaProcessor.startVoiceoverRecording()
        if (result.isSuccess) {
            _uiState.update { it.copy(isRecordingTranscribeMic = true, transcribeState = AiTaskState.Idle) }
        } else {
            _uiState.update {
                it.copy(transcribeState = AiTaskState.Error(result.exceptionOrNull()?.localizedMessage ?: "Mic recording failed."))
            }
        }
    }

    fun stopAndTranscribeMicRecording() {
        val recorded = mediaProcessor.stopVoiceoverRecording()
        _uiState.update { it.copy(isRecordingTranscribeMic = false) }
        if (recorded == null) {
            _uiState.update { it.copy(transcribeState = AiTaskState.Error("No audio captured. Hold or record for at least 1 second.")) }
            return
        }
        transcribeAudioFile(recorded.first, "audio/mp4")
    }

    fun transcribeAudioUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(transcribeState = AiTaskState.Loading("Transcribing with gemini-3.5-transcribe...")) }
            try {
                val bytes = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw IllegalStateException("Unable to read selected audio file.")
                if (bytes.size > 18 * 1024 * 1024) {
                    throw IllegalStateException("Audio file exceeds 18MB inline limit. Trim it first.")
                }
                val mime = getApplication<Application>().contentResolver.getType(uri) ?: "audio/mp4"
                val result = aiService.transcribeAudio(bytes, mime)
                _uiState.update { it.copy(transcribeState = AiTaskState.Success(result)) }
            } catch (e: TimeoutCancellationException) {
                _uiState.update { it.copy(transcribeState = AiTaskState.Error("Transcription timed out after 60s.")) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio transcription failed", e)
                _uiState.update { it.copy(transcribeState = AiTaskState.Error(e.localizedMessage ?: "Transcription failed.")) }
            }
        }
    }

    private fun transcribeAudioFile(file: File, mimeType: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(transcribeState = AiTaskState.Loading("Transcribing speech with gemini-3.5-transcribe...")) }
            try {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                val result = aiService.transcribeAudio(bytes, mimeType)
                _uiState.update { it.copy(transcribeState = AiTaskState.Success(result)) }
            } catch (e: TimeoutCancellationException) {
                _uiState.update { it.copy(transcribeState = AiTaskState.Error("Transcription timed out after 60s.")) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mic transcription failed", e)
                _uiState.update { it.copy(transcribeState = AiTaskState.Error(e.localizedMessage ?: "Transcription failed.")) }
            }
        }
    }

    private suspend fun loadScaledBitmap(uri: Uri, maxEdge: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = getApplication<Application>().contentResolver
            val original = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@runCatching null
            val maxDim = maxOf(original.width, original.height)
            if (maxDim <= maxEdge) original else {
                val ratio = maxEdge.toFloat() / maxDim
                val scaled = Bitmap.createScaledBitmap(
                    original,
                    (original.width * ratio).toInt().coerceAtLeast(1),
                    (original.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled != original) original.recycle()
                scaled
            }
        }.getOrNull()
    }

    override fun onCleared() {
        super.onCleared()
        disconnectLiveDirector()
        runCatching { previewPlayer?.release() }
        runCatching { offlineTts?.stop(); offlineTts?.shutdown() }
    }
}
