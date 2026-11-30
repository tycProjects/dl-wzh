package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ChatMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAiService"

enum class StudioAspectRatio(
    val label: String,
    val sdkRatio: AspectRatio
) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1),
    LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT("9:16", AspectRatio.PORTRAIT_9x16),
    CLASSIC_4X3("4:3", AspectRatio.LANDSCAPE_4x3),
    CLASSIC_3X4("3:4", AspectRatio.PORTRAIT_3x4)
}

enum class StudioImageModel(
    val modelId: String,
    val displayName: String,
    val badge: String
) {
    NANO_BANANA_2_1(
        modelId = "gemini-nano-banana-2.1",
        displayName = "Nano Banana 2.1",
        badge = "Fast Default"
    ),
    NANO_BANANA_PRO(
        modelId = "gemini-3-pro-image",
        displayName = "Nano Banana Pro",
        badge = "Studio Pro"
    )
}

class GeminiAiService {

    // Lazy default model instance for fast verification / fallback
    private val defaultFlashModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private fun buildTextModel(
        modelName: String,
        systemInstructionText: String
    ): GenerativeModel {
        val safeModelName = when (modelName) {
            "gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon" -> modelName
            else -> "gemini-3.8-flash"
        }
        return if (systemInstructionText.isBlank()) {
            if (safeModelName == "gemini-3.8-flash") {
                defaultFlashModel
            } else {
                Firebase.ai.generativeModel(safeModelName)
            }
        } else {
            Firebase.ai.generativeModel(
                modelName = safeModelName,
                systemInstruction = content { text(systemInstructionText) }
            )
        }
    }

    fun streamChatResponse(
        modelName: String,
        systemInstruction: String,
        history: List<ChatMessage>,
        userPrompt: String,
        attachedImage: Bitmap? = null
    ): Flow<String> = flow {
        val model = buildTextModel(modelName, systemInstruction)
        val sdkHistory = history
            .takeLast(12)
            .filter { it.role == "user" || it.role == "assistant" }
            .map { msg ->
                val sdkRole = if (msg.role == "user") "user" else "model"
                content(sdkRole) { text(msg.content) }
            }

        val chat = model.startChat(history = sdkHistory)
        val outgoingContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userPrompt)
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                chat.sendMessageStream(outgoingContent).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out", e)
            throw IllegalStateException("Gemini request timed out after 60 seconds. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            throw e
        }
    }

    suspend fun generateSingleText(
        modelName: String,
        systemInstruction: String,
        prompt: String
    ): String {
        val model = buildTextModel(modelName, systemInstruction)
        return try {
            withTimeout(60_000L) {
                val response = model.generateContent(prompt)
                val text = response.text
                if (text.isNullOrBlank()) {
                    throw IllegalStateException("Gemini returned an empty response.")
                }
                text
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini single generation timed out", e)
            throw IllegalStateException("Gemini request timed out after 60 seconds.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini single generation failed", e)
            throw e
        }
    }

    suspend fun generateImage(
        studioModel: StudioImageModel,
        aspectRatio: StudioAspectRatio,
        prompt: String,
        referenceBitmap: Bitmap? = null
    ): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspectRatio.sdkRatio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }

        val imageModel = Firebase.ai.generativeModel(
            modelName = studioModel.modelId,
            generationConfig = config
        )

        return try {
            withTimeout(60_000L) {
                val response = if (referenceBitmap != null) {
                    imageModel.generateContent(
                        content {
                            image(referenceBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    imageModel.generateContent(prompt)
                }

                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()

                imagePart?.image
                    ?: throw IllegalStateException("No image was returned by ${studioModel.displayName}.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            throw IllegalStateException("Image generation timed out after 60 seconds. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            throw e
        }
    }
}
