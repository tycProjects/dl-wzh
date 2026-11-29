package com.example.data.ai

import com.example.domain.model.AiStreamEvent
import com.example.domain.model.AiToolType
import com.example.domain.model.ChatRole
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Fallback placeholder provider used when the default IQ Edit Cloud (Firebase AI Logic)
 * provider is selected while Firebase setup is not enabled. Clearly labels every response
 * as a placeholder preview and instructs the user how to enable live AI.
 */
class FirebaseRequiredPlaceholderService {

    fun streamPlaceholderChat(history: List<ChatTurn>): Flow<AiStreamEvent> = flow {
        val lastUserPrompt = history.lastOrNull { it.role == ChatRole.USER }?.content.orEmpty().trim()
        val responseText = buildPlaceholderResponse(lastUserPrompt, tool = null, option = null)
        emitStreaming(responseText) { delta -> emit(AiStreamEvent.Delta(delta)) }
        emit(AiStreamEvent.Completed(responseText, isPlaceholder = true))
    }

    fun streamPlaceholderTool(
        tool: AiToolType,
        selectedOption: String,
        userInput: String
    ): Flow<AiStreamEvent> = flow {
        val responseText = buildPlaceholderResponse(userInput, tool = tool, option = selectedOption)
        emitStreaming(responseText) { delta -> emit(AiStreamEvent.Delta(delta)) }
        emit(AiStreamEvent.Completed(responseText, isPlaceholder = true))
    }

    private suspend fun emitStreaming(
        fullText: String,
        onDelta: suspend (String) -> Unit
    ) {
        val words = fullText.split(" ")
        val sb = StringBuilder()
        words.forEachIndexed { index, word ->
            if (index > 0) sb.append(" ")
            sb.append(word)
            if (index % 4 == 0 || index == words.lastIndex) {
                delay(28)
                onDelta(sb.toString())
            }
        }
    }

    private fun buildPlaceholderResponse(
        prompt: String,
        tool: AiToolType?,
        option: String?
    ): String {
        val lower = prompt.lowercase()
        val isCreatorQuestion = lower.contains("who created") ||
            lower.contains("who made") ||
            lower.contains("who developed") ||
            lower.contains("কে তৈরি") ||
            lower.contains("কে বানিয়েছে")

        val containsBengali = prompt.any { it in '\u0980'..'\u09FF' }

        if (isCreatorQuestion) {
            return if (containsBengali) {
                """
                **I was created by IQ Edit.**
                
                আমি **IQ Edit** — আপনার ব্যক্তিগত এআই অ্যাসিস্ট্যান্ট।
                
                > *দ্রষ্টব্য (Preview Placeholder):* বিল্ট-ইন Gemini AI চালু করতে Firebase সেটআপ প্রয়োজন, অথবা **API Settings** থেকে আপনার নিজস্ব OpenAI-compatible API key যুক্ত করুন।
                """.trimIndent()
            } else {
                """
                **I was created by IQ Edit.**
                
                I'm **IQ Edit** — *Think Smarter. Create Better.*
                
                > **Preview Placeholder Notice:** Built-in Gemini AI features require Firebase. Enable Firebase or configure an OpenAI-compatible API key in **API Settings** for live AI responses.
                """.trimIndent()
            }
        }

        if (tool != null) {
            return """
            ### ${tool.title} — Preview Sample ($option)
            
            > **Firebase Required for Built-in Gemini AI:** This is a clearly labeled placeholder preview because Firebase setup was declined and no custom OpenAI-compatible API key is active yet.
            
            **Your Input:**
            > ${prompt.take(180)}${if (prompt.length > 180) "..." else ""}
            
            When connected to a live model (via **Firebase AI Logic** or **API Settings**), IQ Edit will generate a full, real-time **$option** response here—including formatted Markdown and copyable code blocks:
            
            ```kotlin
            // Sample IQ Edit output structure
            fun iqEditReady(mode: String) = "Live AI connected for ${'$'}mode"
            ```
            """.trimIndent()
        }

        return if (containsBengali) {
            """
            নমস্কার! আমি **IQ Edit**।
            
            > **প্রিভিউ প্লেসহোল্ডার বার্তা:** বিল্ট-ইন Gemini AI ব্যবহার করতে Firebase এনাবল করা প্রয়োজন। লাইভ উত্তর পেতে Firebase সক্রিয় করুন অথবা **API Settings** পেজে আপনার OpenAI-compatible API key সেভ করুন।
            
            আপনার বার্তা পাওয়া গেছে:
            * "${prompt.take(160)}${if (prompt.length > 160) "..." else ""}"
            
            লাইভ এআই সংযুক্ত হলে এখানে রিয়েল-টাইম বাংলা ও ইংরেজি উত্তর, Markdown এবং কোড ব্লক প্রদর্শিত হবে।
            """.trimIndent()
        } else {
            """
            Hello! I am **IQ Edit** (*Think Smarter. Create Better.*).
            
            > **Preview Placeholder Notice:** Built-in Gemini AI requires Firebase, which is currently disabled. This is a sample placeholder response—enable Firebase or add your own OpenAI-compatible API key in **API Settings** for live responses.
            
            **Received Prompt:**
            - "${prompt.take(180)}${if (prompt.length > 180) "..." else ""}"
            
            Once a live AI backend is connected, IQ Edit will answer with full multi-turn conversation memory, Markdown formatting, and copy-ready code blocks.
            """.trimIndent()
        }
    }
}
