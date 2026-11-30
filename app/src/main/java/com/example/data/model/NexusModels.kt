package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AgentRole(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val systemDirective: String
) {
    ORCHESTRATOR(
        displayName = "Orchestrator",
        shortLabel = "Auto",
        description = "Adaptive enterprise assistant across strategy, writing, and analysis.",
        systemDirective = "You are Nexus AI Orchestrator, an advanced, crisp, deeply capable enterprise AI. Respond accurately in the user's language (including Amharic or English seamlessly). Provide clear structure and actionable depth."
    ),
    PLANNER(
        displayName = "Planner Agent",
        shortLabel = "Planner",
        description = "Decomposes complex objectives into phased architecture & execution steps.",
        systemDirective = "You are the Nexus Planner Agent. Break complex requests into concrete phases, milestones, dependencies, risks, and measurable deliverables. Be structured and executive-ready."
    ),
    RESEARCH(
        displayName = "Research Agent",
        shortLabel = "Research",
        description = "Deep synthesis, comparative analysis, trade-offs, and technical briefs.",
        systemDirective = "You are the Nexus Research Agent. Deliver thorough, evidence-driven synthesis with clear trade-offs, key takeaways, edge cases, and structured comparison matrices."
    ),
    CODING(
        displayName = "Coding Agent",
        shortLabel = "Coding",
        description = "Production software architecture, clean code generation, and debugging.",
        systemDirective = "You are the Nexus Coding Agent. Write clean, modular, secure, production-ready code with concise explanations of architecture choices, complexity, and edge cases."
    ),
    CRITIC(
        displayName = "Critic Agent",
        shortLabel = "Critic",
        description = "Self-reflection auditor for security, logic flaws, and hallucination checks.",
        systemDirective = "You are the Nexus Critic & Red-Team Agent. Audit ideas, architectures, and code ruthlessly for security gaps, failure modes, hidden assumptions, and concrete remediation steps."
    );

    companion object {
        fun fromRaw(raw: String?): AgentRole =
            entries.firstOrNull { it.name == raw } ?: ORCHESTRATOR
    }
}

enum class AiEngineOption(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val subtitle: String,
    val isGemini: Boolean,
    val isDualCompare: Boolean = false
) {
    GEMINI_FLASH(
        id = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        shortBadge = "Gemini 3.8",
        subtitle = "Frontier default via Firebase AI Logic",
        isGemini = true
    ),
    GEMINI_LITE(
        id = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Lite",
        shortBadge = "Flash Lite",
        subtitle = "Ultra-low latency high-speed engine",
        isGemini = true
    ),
    GEMINI_THINKING(
        id = "gemini-4-argon",
        displayName = "Gemini 4 Argon",
        shortBadge = "High Think",
        subtitle = "Extended deep reasoning & STEM",
        isGemini = true
    ),
    SECONDARY_CUSTOM(
        id = "secondary-custom",
        displayName = "Secondary AI (BYOK)",
        shortBadge = "2nd AI Key",
        subtitle = "Your connected custom AI API key",
        isGemini = false
    ),
    DUAL_COMPARE(
        id = "dual-arena",
        displayName = "Dual Arena (Compare)",
        shortBadge = "Dual AI",
        subtitle = "Run Gemini + Secondary AI together",
        isGemini = true,
        isDualCompare = true
    );

    companion object {
        fun fromId(raw: String?): AiEngineOption =
            entries.firstOrNull { it.id == raw } ?: GEMINI_FLASH
    }
}

enum class SecondaryProviderPreset(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val protocol: SecondaryApiProtocol
) {
    OPENAI(
        id = "OPENAI",
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        protocol = SecondaryApiProtocol.OPENAI_COMPATIBLE
    ),
    OPENROUTER(
        id = "OPENROUTER",
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openai/gpt-4o-mini",
        protocol = SecondaryApiProtocol.OPENAI_COMPATIBLE
    ),
    GROQ(
        id = "GROQ",
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        protocol = SecondaryApiProtocol.OPENAI_COMPATIBLE
    ),
    DEEPSEEK(
        id = "DEEPSEEK",
        displayName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        protocol = SecondaryApiProtocol.OPENAI_COMPATIBLE
    ),
    ANTHROPIC(
        id = "ANTHROPIC",
        displayName = "Anthropic Claude",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-5-sonnet-latest",
        protocol = SecondaryApiProtocol.ANTHROPIC
    ),
    MISTRAL(
        id = "MISTRAL",
        displayName = "Mistral AI",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultModel = "mistral-large-latest",
        protocol = SecondaryApiProtocol.OPENAI_COMPATIBLE
    ),
    CUSTOM(
        id = "CUSTOM",
        displayName = "Custom OpenAI API",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        protocol = SecondaryApiProtocol.OPENAI_COMPATIBLE
    );

    companion object {
        fun fromId(raw: String?): SecondaryProviderPreset =
            entries.firstOrNull { it.id == raw } ?: OPENAI
    }
}

enum class SecondaryApiProtocol {
    OPENAI_COMPATIBLE,
    ANTHROPIC
}

enum class ThemeMode(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Daylight"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

data class SecondaryAiConfig(
    val providerPreset: SecondaryProviderPreset = SecondaryProviderPreset.OPENAI,
    val apiKey: String = "",
    val baseUrl: String = SecondaryProviderPreset.OPENAI.defaultBaseUrl,
    val modelName: String = SecondaryProviderPreset.OPENAI.defaultModel,
    val temperature: Float = 0.7f
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && modelName.isNotBlank()
}

data class LocalAppSettings(
    val secondaryAi: SecondaryAiConfig = SecondaryAiConfig(),
    val activeEngine: AiEngineOption = AiEngineOption.GEMINI_FLASH,
    val activeAgent: AgentRole = AgentRole.ORCHESTRATOR,
    val piiGuardrailEnabled: Boolean = true,
    val autoRagEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val roleTitle: String = "",
    val customInstructions: String = "",
    val preferredLanguage: String = "Auto",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val agentRole: String = AgentRole.ORCHESTRATOR.name,
    val engineId: String = AiEngineOption.GEMINI_FLASH.id,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val engineLabel: String = "",
    val agentRole: String = AgentRole.ORCHESTRATOR.name,
    val latencyMs: Long = 0L,
    val ragSourcesCount: Long = 0L,
    val piiScrubbedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CanvasDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val language: String = "Kotlin",
    val content: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KnowledgeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Notes",
    val content: String = "",
    val tags: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val engine: String = "",
    val modelName: String = "",
    val agentRole: String = AgentRole.ORCHESTRATOR.name,
    val actionType: String = "chat",
    val status: String = "success",
    val latencyMs: Long = 0L,
    val piiRedacted: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)
