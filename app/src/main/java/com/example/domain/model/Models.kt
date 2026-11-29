package com.example.domain.model

enum class ThemeMode(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Crisp Light"),
    SYSTEM("System Default")
}

enum class PreferredLanguage(val label: String, val instruction: String) {
    AUTO("Auto (English / বাংলা)", "Respond naturally in the same language the user writes in, supporting both Bengali and English fluently."),
    ENGLISH("English", "Respond primarily in clear, natural English unless the user explicitly asks for another language."),
    BENGALI("বাংলা (Bengali)", "Respond primarily in natural, fluent Bengali (বাংলা) unless the user explicitly asks for English or code.")
}

enum class ResponseTone(val label: String, val instruction: String) {
    BALANCED("Balanced", "Provide clear, accurate, well-structured answers with helpful examples."),
    CONCISE("Concise", "Be direct, crisp, and brief while staying accurate and helpful."),
    DETAILED("Detailed", "Provide thorough, comprehensive explanations with step-by-step details."),
    CREATIVE("Creative", "Be expressive, imaginative, and engaging while staying accurate.")
}

enum class AiProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultChatModel: String,
    val defaultImageModel: String,
    val suggestedModels: List<String>,
    val supportsImageGen: Boolean
) {
    GOOGLE_GEMINI(
        displayName = "Google AI Studio (Gemini Key)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultChatModel = "gemini-2.5-flash",
        defaultImageModel = "gemini-2.5-flash-image",
        suggestedModels = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.5-pro",
            "gemini-2.0-flash"
        ),
        supportsImageGen = true
    ),
    VERTEX_EXPRESS(
        displayName = "Google Vertex Express (AQ. Key)",
        defaultBaseUrl = "https://aiplatform.googleapis.com/v1/publishers/google",
        defaultChatModel = "gemini-2.5-flash",
        defaultImageModel = "gemini-2.5-flash-image",
        suggestedModels = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash"
        ),
        supportsImageGen = true
    ),
    OPENAI(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultChatModel = "gpt-4o-mini",
        defaultImageModel = "dall-e-3",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "o3-mini"),
        supportsImageGen = true
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultChatModel = "openai/gpt-4o-mini",
        defaultImageModel = "",
        suggestedModels = listOf("openai/gpt-4o-mini", "anthropic/claude-3.5-sonnet", "google/gemini-2.5-flash"),
        supportsImageGen = false
    ),
    GROQ(
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultChatModel = "llama-3.3-70b-versatile",
        defaultImageModel = "",
        suggestedModels = listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "mixtral-8x7b-32768"),
        supportsImageGen = false
    ),
    CUSTOM_OPENAI(
        displayName = "Custom OpenAI-Compatible",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultChatModel = "gpt-4o-mini",
        defaultImageModel = "dall-e-3",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "deepseek-chat"),
        supportsImageGen = true
    ),
    IQ_EDIT_CLOUD_FIREBASE(
        displayName = "Preview Mode (No API Key)",
        defaultBaseUrl = "",
        defaultChatModel = "preview-placeholder",
        defaultImageModel = "",
        suggestedModels = listOf("preview-placeholder"),
        supportsImageGen = false
    );

    companion object {
        fun isGoogleKey(key: String): Boolean {
            val trimmed = key.trim()
            return trimmed.startsWith("AIza") || trimmed.startsWith("AQ.")
        }

        fun isVertexExpressKey(key: String): Boolean = key.trim().startsWith("AQ.")

        fun preferredGoogleProviderForKey(key: String): AiProviderType =
            if (isVertexExpressKey(key)) VERTEX_EXPRESS else GOOGLE_GEMINI
    }
}

sealed interface ConnectionStatus {
    data object NotConfigured : ConnectionStatus
    data object RequiresFirebase : ConnectionStatus
    data object Testing : ConnectionStatus
    data class Connected(val detail: String) : ConnectionStatus
    data class Error(val message: String) : ConnectionStatus
}

data class ApiConfig(
    val provider: AiProviderType = AiProviderType.IQ_EDIT_CLOUD_FIREBASE,
    val baseUrl: String = AiProviderType.GOOGLE_GEMINI.defaultBaseUrl,
    val chatModel: String = AiProviderType.GOOGLE_GEMINI.defaultChatModel,
    val imageModel: String = AiProviderType.GOOGLE_GEMINI.defaultImageModel,
    val hasApiKey: Boolean = false,
    val maskedKeyPreview: String = ""
)

data class UserPreferences(
    val displayName: String = "Creator",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val preferredLanguage: PreferredLanguage = PreferredLanguage.AUTO,
    val responseTone: ResponseTone = ResponseTone.BALANCED,
    val customSystemNote: String = ""
)

enum class AiToolType(
    val title: String,
    val subtitle: String,
    val placeholderHint: String,
    val defaultOption: String,
    val options: List<String>
) {
    WRITING(
        title = "Writing Assistant",
        subtitle = "Articles, blogs, polished emails & essays",
        placeholderHint = "Describe what you want to write (topic, audience, key points)...",
        defaultOption = "Blog Post",
        options = listOf("Blog Post", "Professional Email", "Essay", "Social Caption", "Technical Doc")
    ),
    CODE(
        title = "Code Assistant",
        subtitle = "Generate, debug, refactor & explain code",
        placeholderHint = "Paste code to debug/explain or describe what to build...",
        defaultOption = "Write Code",
        options = listOf("Write Code", "Debug & Fix", "Explain Code", "Refactor & Optimize", "Unit Tests")
    ),
    TRANSLATION(
        title = "Translation Assistant",
        subtitle = "Natural English, বাংলা & global translation",
        placeholderHint = "Enter text to translate cleanly with natural tone...",
        defaultOption = "To Bengali (বাংলা)",
        options = listOf("To Bengali (বাংলা)", "To English", "To Spanish", "To Arabic", "To Hindi", "To Japanese")
    ),
    STORY(
        title = "Story Generator",
        subtitle = "Creative fiction, sci-fi, scripts & worldbuilding",
        placeholderHint = "Give a premise, characters, or setting for your story...",
        defaultOption = "Sci-Fi",
        options = listOf("Sci-Fi", "Mystery", "Fantasy", "Slice of Life", "Thriller")
    ),
    SUMMARIZER(
        title = "Summarizer",
        subtitle = "Distill long text into crisp takeaways",
        placeholderHint = "Paste an article, notes, or transcript to summarize...",
        defaultOption = "Key Bullet Points",
        options = listOf("Key Bullet Points", "Executive Brief", "Action Items", "TL;DR One Paragraph")
    ),
    BRAINSTORM(
        title = "Brainstorming",
        subtitle = "Product ideas, angles, names & strategies",
        placeholderHint = "Share your goal, niche, or challenge to brainstorm ideas...",
        defaultOption = "10 Fresh Ideas",
        options = listOf("10 Fresh Ideas", "Startup Angles", "Content Hooks", "Pros & Cons Matrix")
    ),
    EDUCATIONAL(
        title = "Educational Tutor",
        subtitle = "Step-by-step STEM, history & exam prep",
        placeholderHint = "Ask any science, math, history, or study question...",
        defaultOption = "Step-by-Step Guide",
        options = listOf("Step-by-Step Guide", "ELI5 Simple", "Practice Quiz", "Deep Dive")
    ),
    IMAGE_CREATOR(
        title = "Image Creator",
        subtitle = "Open Image Studio for AI visual creation",
        placeholderHint = "",
        defaultOption = "1:1",
        options = listOf("1:1", "16:9", "9:16", "4:5")
    )
}

enum class ImageAspectRatio(val label: String, val openAiSize: String, val ratioFloat: Float) {
    SQUARE_1_1("1:1", "1024x1024", 1f),
    LANDSCAPE_16_9("16:9", "1792x1024", 16f / 9f),
    PORTRAIT_9_16("9:16", "1024x1792", 9f / 16f),
    PORTRAIT_4_5("4:5", "1024x1280", 4f / 5f)
}

enum class ImageStylePreset(val label: String, val promptSuffix: String) {
    PHOTOREALISTIC("Photorealistic", "ultra detailed photorealistic photography, crisp lighting, 8k"),
    DIGITAL_ART("Digital Art", "high-detail modern digital concept art, vibrant lighting"),
    MINIMAL_3D("Minimal 3D", "sleek minimalist 3D render, studio softbox lighting, clean surfaces"),
    CYBERPUNK("Cyberpunk", "futuristic neon cyberpunk aesthetic, moody dark atmosphere, emerald highlights"),
    WATERCOLOR("Watercolor", "expressive fine-art watercolor illustration, textured paper"),
    ARCHITECTURAL("Architectural", "modern luxury architectural visualization, dramatic daylight")
}

enum class ChatRole {
    USER, ASSISTANT
}

sealed interface AiStreamEvent {
    data class Delta(val text: String) : AiStreamEvent
    data class Completed(val fullText: String, val isPlaceholder: Boolean) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

enum class AppDestination {
    CHAT,
    TOOLS,
    TOOL_WORKSPACE,
    IMAGE_STUDIO,
    API_SETTINGS,
    USER_SETTINGS
}
