package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import com.example.model.ColorGrading
import com.example.model.FilterPreset
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "VeloCutAiService"

data class FrameAnalysisResult(
    val summary: String,
    val compositionNotes: String,
    val suggestedHooks: List<String>,
    val recommendedFilter: FilterPreset,
    val suggestedGrading: ColorGrading
)

data class CaptionSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class TranscriptionResult(
    val fullTranscript: String,
    val segments: List<CaptionSegment>
)

data class AnimatedVideoResult(
    val videoFile: File,
    val aspectRatioLabel: String,
    val motionSummary: String
)

class VeloCutAiService(private val context: Context) {

    // 1. Text-to-Speech model (gemini-3.8-flash-tts)
    private val ttsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash-tts",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
            }
        )
    }

    // 2. Live Voice Director model (gemini-3.8-live)
    @OptIn(PublicPreviewAPI::class)
    val liveDirectorModel by lazy {
        Firebase.ai.liveModel(
            modelName = "gemini-3.8-live",
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
            }
        )
    }

    // 3. Create & Edit Images model (gemini-nano-banana-2.1)
    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    // 4. Animate Images into Video model (gemini-omni-1.2-flash)
    private val videoAnimatorModel by lazy {
        val motionSchema = Schema.obj(
            properties = mapOf(
                "motionSummary" to Schema.string("Short description of the camera motion"),
                "startScale" to Schema.double("Starting zoom scale between 1.0 and 1.35"),
                "endScale" to Schema.double("Ending zoom scale between 1.0 and 1.45"),
                "panX" to Schema.double("Horizontal camera pan normalized -0.25 to 0.25"),
                "panY" to Schema.double("Vertical camera pan normalized -0.25 to 0.25"),
                "durationSeconds" to Schema.integer("Clip duration between 3 and 6 seconds")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-omni-1.2-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = motionSchema
            }
        )
    }

    // 5. Analyze Images model (gemini-4-neon)
    private val visionAnalyzerModel by lazy {
        val analysisSchema = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string("Concise visual breakdown of lighting, subject, and mood"),
                "compositionNotes" to Schema.string("Actionable framing and pacing tips for video editors"),
                "suggestedHooks" to Schema.array(Schema.string(), "3 short punchy video title/hook overlays"),
                "recommendedFilter" to Schema.enumeration(
                    FilterPreset.entries.map { it.name },
                    "Closest matching filter preset"
                ),
                "brightness" to Schema.double("Suggested brightness adjustment -0.4 to 0.4"),
                "contrast" to Schema.double("Suggested contrast adjustment -0.4 to 0.4"),
                "saturation" to Schema.double("Suggested saturation adjustment -0.5 to 0.5"),
                "temperature" to Schema.double("Suggested color temperature adjustment -0.4 to 0.4")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-4-neon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
            }
        )
    }

    // 6. Audio Transcription model (gemini-3.5-transcribe)
    private val transcribeModel by lazy {
        val captionSchema = Schema.obj(
            properties = mapOf(
                "fullTranscript" to Schema.string("Complete clean transcription of the spoken audio"),
                "segments" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "startMs" to Schema.integer("Segment start timestamp in milliseconds"),
                            "endMs" to Schema.integer("Segment end timestamp in milliseconds"),
                            "text" to Schema.string("Short subtitle caption line")
                        )
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-transcribe",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = captionSchema
            }
        )
    }

    // Fallback conversational text director (gemini-3.8-flash) for Live chat text accompaniment
    private val directorChatModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    suspend fun synthesizeSpeech(text: String, styleInstruction: String): Pair<ByteArray, String> =
        withContext(Dispatchers.IO) {
            withTimeout(60_000L) {
                val prompt = if (styleInstruction.isBlank()) {
                    "Read aloud naturally with clear broadcast diction: $text"
                } else {
                    "Speak with a $styleInstruction tone: $text"
                }
                val response = ttsModel.generateContent(prompt)
                val audioPart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<InlineDataPart>()
                    ?.firstOrNull()
                    ?: throw IllegalStateException("No audio stream was returned by gemini-3.8-flash-tts.")

                val mime = audioPart.mimeType.lowercase()
                val rawBytes = audioPart.inlineData
                if (mime.contains("pcm") || mime.contains("l16")) {
                    wrapPcmAsWav(rawBytes, sampleRate = 24000, channels = 1, bitsPerSample = 16) to "wav"
                } else if (mime.contains("mp3") || mime.contains("mpeg")) {
                    rawBytes to "mp3"
                } else {
                    rawBytes to "wav"
                }
            }
        }

    suspend fun generateOrEditImage(prompt: String, inputBitmap: Bitmap?): Bitmap =
        withContext(Dispatchers.IO) {
            withTimeout(60_000L) {
                val response = if (inputBitmap != null) {
                    imageModel.generateContent(
                        content {
                            image(inputBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    imageModel.generateContent(prompt)
                }
                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                imagePart?.image ?: throw IllegalStateException("No image was returned by gemini-nano-banana-2.1.")
            }
        }

    suspend fun animateImageIntoVideo(
        sourceBitmap: Bitmap,
        motionPrompt: String,
        aspectRatio: String // "16:9" or "9:16"
    ): AnimatedVideoResult = withContext(Dispatchers.IO) {
        withTimeout(60_000L) {
            val response = videoAnimatorModel.generateContent(
                content {
                    image(sourceBitmap)
                    text(
                        "Plan a smooth cinematic $aspectRatio video animation for this photo based on the prompt: '$motionPrompt'. " +
                            "Return camera startScale, endScale, panX, panY, durationSeconds (3-5), and a concise motionSummary."
                    )
                }
            )
            val jsonStr = response.text ?: throw IllegalStateException("Empty animation plan from gemini-omni-1.2-flash.")
            val obj = JSONObject(jsonStr)
            val summary = obj.optString("motionSummary", "Cinematic camera motion")
            val startScale = obj.optDouble("startScale", 1.05).toFloat().coerceIn(1.0f, 1.35f)
            val endScale = obj.optDouble("endScale", 1.25).toFloat().coerceIn(1.0f, 1.45f)
            val panX = obj.optDouble("panX", 0.08).toFloat().coerceIn(-0.25f, 0.25f)
            val panY = obj.optDouble("panY", -0.04).toFloat().coerceIn(-0.25f, 0.25f)
            val durationSec = obj.optInt("durationSeconds", 4).coerceIn(3, 6)

            val outDir = File(context.filesDir, "studio_media").apply { mkdirs() }
            val outFile = File(outDir, "ai_anim_${System.currentTimeMillis()}.mp4")
            encodeAnimatedBitmapToMp4(
                bitmap = sourceBitmap,
                outFile = outFile,
                isPortrait = aspectRatio == "9:16",
                durationSec = durationSec,
                startScale = startScale,
                endScale = endScale,
                panX = panX,
                panY = panY
            )
            AnimatedVideoResult(
                videoFile = outFile,
                aspectRatioLabel = aspectRatio,
                motionSummary = summary
            )
        }
    }

    suspend fun analyzeImage(bitmap: Bitmap, focusPrompt: String): FrameAnalysisResult =
        withContext(Dispatchers.IO) {
            withTimeout(60_000L) {
                val prompt = focusPrompt.ifBlank {
                    "Analyze this video frame/photo for professional video editing, color grading, and viral hook captions."
                }
                val response = visionAnalyzerModel.generateContent(
                    content {
                        image(bitmap)
                        text(prompt)
                    }
                )
                val raw = response.text ?: throw IllegalStateException("Model returned empty analysis.")
                val json = JSONObject(raw)
                val hooksArr = json.optJSONArray("suggestedHooks")
                val hooks = buildList {
                    if (hooksArr != null) {
                        for (i in 0 until hooksArr.length()) add(hooksArr.getString(i))
                    }
                }
                val preset = runCatching {
                    FilterPreset.valueOf(json.optString("recommendedFilter", "NONE"))
                }.getOrDefault(FilterPreset.TEAL_ORANGE)

                val grading = ColorGrading(
                    filterPreset = preset,
                    brightness = json.optDouble("brightness", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                    contrast = json.optDouble("contrast", 0.1).toFloat().coerceIn(-0.5f, 0.5f),
                    saturation = json.optDouble("saturation", 0.1).toFloat().coerceIn(-0.5f, 0.5f),
                    temperature = json.optDouble("temperature", 0.0).toFloat().coerceIn(-0.5f, 0.5f)
                )

                FrameAnalysisResult(
                    summary = json.optString("summary", "Analysis complete."),
                    compositionNotes = json.optString("compositionNotes", ""),
                    suggestedHooks = hooks,
                    recommendedFilter = preset,
                    suggestedGrading = grading
                )
            }
        }

    suspend fun transcribeAudio(audioBytes: ByteArray, mimeType: String = "audio/mp4"): TranscriptionResult =
        withContext(Dispatchers.IO) {
            withTimeout(60_000L) {
                val response = transcribeModel.generateContent(
                    content {
                        inlineData(audioBytes, mimeType)
                        text(
                            "Transcribe all spoken words accurately (preserving English, Amharic, or any language spoken). " +
                                "Break into timed subtitle segments with startMs and endMs."
                        )
                    }
                )
                val raw = response.text ?: throw IllegalStateException("Empty transcription response.")
                val json = JSONObject(raw)
                val full = json.optString("fullTranscript", "")
                val segArr = json.optJSONArray("segments")
                val segments = buildList {
                    if (segArr != null) {
                        for (i in 0 until segArr.length()) {
                            val s = segArr.getJSONObject(i)
                            add(
                                CaptionSegment(
                                    startMs = s.optLong("startMs", i * 2500L),
                                    endMs = s.optLong("endMs", (i + 1) * 2500L),
                                    text = s.optString("text", "")
                                )
                            )
                        }
                    }
                }.filter { it.text.isNotBlank() }

                TranscriptionResult(fullTranscript = full, segments = segments)
            }
        }

    suspend fun askDirectorQuickReply(message: String): String = withContext(Dispatchers.IO) {
        withTimeout(60_000L) {
            val response = directorChatModel.generateContent(
                "You are VeloCut's live video editing director. Answer concisely in 2-3 practical sentences: $message"
            )
            response.text?.trim() ?: throw IllegalStateException("Empty director response.")
        }
    }

    private fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        out.write(header.array())
        out.write(pcmData)
        return out.toByteArray()
    }

    /**
     * Real hardware-accelerated H.264 MP4 encoder using Android MediaCodec Surface input + MediaMuxer
     * to render smooth Ken Burns / cinematic motion frames directly from the uploaded bitmap.
     */
    private fun encodeAnimatedBitmapToMp4(
        bitmap: Bitmap,
        outFile: File,
        isPortrait: Boolean,
        durationSec: Int,
        startScale: Float,
        endScale: Float,
        panX: Float,
        panY: Float
    ) {
        val width = if (isPortrait) 720 else 1280
        val height = if (isPortrait) 1280 else 720
        val fps = 24
        val totalFrames = durationSec * fps
        val bitRate = 4_000_000

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = codec.createInputSurface()
        codec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        try {
            for (frameIdx in 0 until totalFrames) {
                val progress = frameIdx.toFloat() / (totalFrames - 1).coerceAtLeast(1)
                // Smooth ease-in-out
                val eased = progress * progress * (3f - 2f * progress)
                val curScale = startScale + (endScale - startScale) * eased

                val canvas = inputSurface.lockHardwareCanvas()
                try {
                    canvas.drawColor(android.graphics.Color.BLACK)
                    val baseScale = maxOf(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
                    val finalScale = baseScale * curScale
                    val dx = (width - bitmap.width * finalScale) / 2f + (panX * width * (eased - 0.5f))
                    val dy = (height - bitmap.height * finalScale) / 2f + (panY * height * (eased - 0.5f))
                    val m = Matrix().apply {
                        postScale(finalScale, finalScale)
                        postTranslate(dx, dy)
                    }
                    canvas.drawBitmap(bitmap, m, paint)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(codec, muxer, bufferInfo, false,
                    onTrackAdded = { trackIndex = it; muxerStarted = true },
                    trackIndexProvider = { trackIndex },
                    isMuxerStarted = { muxerStarted }
                )
            }

            codec.signalEndOfInputStream()
            drainEncoder(codec, muxer, bufferInfo, true,
                onTrackAdded = { trackIndex = it; muxerStarted = true },
                trackIndexProvider = { trackIndex },
                isMuxerStarted = { muxerStarted }
            )
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onTrackAdded: (Int) -> Unit,
        trackIndexProvider: () -> Int,
        isMuxerStarted: () -> Boolean
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 2_000L
        while (true) {
            val outIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val newTrack = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    onTrackAdded(newTrack)
                }
                outIndex >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outIndex)
                    if (encodedData != null && bufferInfo.size > 0 && isMuxerStarted()) {
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndexProvider(), encodedData, bufferInfo)
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        }
    }
}
