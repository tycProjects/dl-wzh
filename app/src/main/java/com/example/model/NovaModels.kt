package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class NovaSection(val title: String, val shortLabel: String, val group: String) {
    DASHBOARD("Dashboard", "Home", "Workspace"),
    APP_BUILDER("App Builder", "Build", "Workspace"),
    AI_ANALYSIS("AI Analysis", "Analysis", "Intelligence"),
    ARCHITECTURE("Architecture Planner", "Arch", "Intelligence"),
    CODE_STUDIO("Code Studio", "Code", "Engineering"),
    FILE_EXPLORER("File Explorer", "Files", "Engineering"),
    LIVE_PREVIEW("Live Preview", "Preview", "Engineering"),
    ERROR_CENTER("Error Center", "Errors", "Diagnostics"),
    API_MANAGER("API Manager", "API", "AI Engine"),
    MODEL_MANAGER("Model Manager", "Models", "AI Engine"),
    PROJECT_HISTORY("Project History", "History", "Release"),
    EXPORT_CENTER("Export Center", "Export", "Release"),
    SETTINGS("Settings", "Settings", "System"),
    HELP_DOCS("Help & Documentation", "Docs", "System")
}

enum class GenerationStage(val stepCode: String, val label: String) {
    STAGE_01("01", "Reading your app idea"),
    STAGE_02("02", "Understanding requirements"),
    STAGE_03("03", "Planning screens and features"),
    STAGE_04("04", "Designing architecture"),
    STAGE_05("05", "Generating source code"),
    STAGE_06("06", "Validating generated files"),
    STAGE_07("07", "Running available checks"),
    STAGE_08("08", "Preparing project export")
}

enum class ErrorCategory(val label: String) {
    API_ERROR("API Error"),
    AUTH_ERROR("Authentication Error"),
    MODEL_ERROR("Model Error"),
    NETWORK_ERROR("Network Error"),
    RATE_LIMIT_ERROR("Rate Limit Error"),
    TIMEOUT_ERROR("Timeout Error"),
    GENERATION_ERROR("Generation Error"),
    JSON_PARSING_ERROR("JSON Parsing Error"),
    CODE_VALIDATION_ERROR("Code Validation Error"),
    ZIP_EXPORT_ERROR("ZIP Export Error"),
    STORAGE_ERROR("Storage Error"),
    UNEXPECTED_ERROR("Unexpected Application Error")
}

enum class PreviewViewport(val label: String, val widthDp: Int) {
    MOBILE("Mobile (390px)", 390),
    TABLET("Tablet (768px)", 768),
    DESKTOP("Desktop (Full)", 1200)
}

enum class AiProviderMode(val label: String, val summary: String) {
    FIREBASE_AI_LOGIC(
        "Firebase AI Logic (Managed)",
        "Built-in zero-key Gemini integration secured with Firebase App Check."
    ),
    CUSTOM_GEMINI_KEY(
        "Google Gemini REST (Local-Only Key)",
        "User-supplied Gemini API key kept strictly in device memory for local prototyping."
    )
}

enum class ConnectionHealth(val label: String) {
    CONNECTED("Connected"),
    READY("Ready"),
    CHECKING("Testing..."),
    ERROR("Attention Needed")
}

enum class QaStatus(val label: String) {
    PASS("PASS"),
    FAIL("FAIL"),
    NOT_TESTED("NOT TESTED"),
    NOT_SUPPORTED("NOT SUPPORTED")
}

data class QaCheckItem(
    val code: String,
    val title: String,
    val status: QaStatus,
    val notes: String
)

data class ProjectFile(
    val path: String,
    val content: String,
    val language: String,
    val originalGeneratedContent: String = content,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val fileName: String get() = path.substringAfterLast('/')
    val folderPath: String get() = if ('/' in path) path.substringBeforeLast('/') else ""
    val sizeBytes: Int get() = content.toByteArray(Charsets.UTF_8).size
    val hasUnsavedChanges: Boolean get() = content != originalGeneratedContent
}

data class ProjectAnalysis(
    val projectName: String = "",
    val category: String = "",
    val summary: String = "",
    val targetAudience: String = "",
    val userRoles: List<String> = emptyList(),
    val mainFeatures: List<String> = emptyList(),
    val plannedScreens: List<String> = emptyList(),
    val navigationStructure: String = "",
    val dataRequirements: String = "",
    val apiRequirements: String = "",
    val authRequirements: String = "",
    val uiDirection: String = "",
    val responsiveRequirements: String = "",
    val accessibilityRequirements: String = "",
    val securityConsiderations: String = "",
    val technicalApproach: String = "",
    val dependencies: List<String> = emptyList(),
    val potentialLimitations: List<String> = emptyList()
)

data class ArchitecturePlan(
    val pattern: String = "",
    val folderTree: String = "",
    val fileResponsibilities: Map<String, String> = emptyMap(),
    val componentHierarchy: List<String> = emptyList(),
    val dataFlow: String = "",
    val stateManagementPlan: String = "",
    val apiIntegrationPlan: String = "",
    val authenticationFlow: String = "",
    val errorHandlingStrategy: String = "",
    val testingStrategy: String = "",
    val deploymentConsiderations: String = ""
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val intentType: String, // "question", "modify", "debug", "explain"
    val text: String,
    val proposedFilePath: String? = null,
    val proposedContent: String? = null,
    val applied: Boolean = false,
    val timestampLabel: String = ""
)

data class ProjectVersion(
    val id: String,
    val label: String,
    val timestampLabel: String,
    val changedFiles: List<String>,
    val files: List<ProjectFile>
)

data class PendingPatch(
    val id: String,
    val title: String,
    val targetFilePath: String,
    val explanation: String,
    val previousContent: String,
    val patchedContent: String
)

data class AiModelDescriptor(
    val id: String,
    val displayName: String,
    val description: String,
    val supportsStreaming: Boolean,
    val supportsStructuredJson: Boolean,
    val recommendedThinking: String,
    val verifiedSource: String,
    val deprecated: Boolean = false
)

data class ValidationIssue(
    val filePath: String,
    val severity: String, // "ERROR" or "WARNING"
    val message: String,
    val lineHint: Int? = null
)

data class SampleTemplate(
    val id: String,
    val title: String,
    val category: String,
    val tagline: String,
    val prompt: String,
    val analysis: ProjectAnalysis,
    val architecture: ArchitecturePlan,
    val files: List<ProjectFile>
)

data class EditorSettings(
    val darkTheme: Boolean = true,
    val defaultProvider: AiProviderMode = AiProviderMode.FIREBASE_AI_LOGIC,
    val defaultModelId: String = "gemini-4-hydrogen",
    val editorFontSizeSp: Int = 13,
    val wordWrap: Boolean = true,
    val autoSaveEnabled: Boolean = true,
    val defaultViewport: PreviewViewport = PreviewViewport.MOBILE,
    val languageCode: String = "English",
    val includeReadmeInExport: Boolean = true,
    val includeArchitectureInExport: Boolean = true
)

data class NovaProject(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "Web App",
    val prompt: String = "",
    val analysis: ProjectAnalysis = ProjectAnalysis(),
    val architecture: ArchitecturePlan = ArchitecturePlan(),
    val files: List<ProjectFile> = emptyList(),
    val chatHistory: List<ChatMessage> = emptyList(),
    val versions: List<ProjectVersion> = emptyList(),
    val activeModel: String = "gemini-4-hydrogen",
    val generationStage: String = "Ready",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class SavedPrompt(
    val id: String = "",
    val title: String = "",
    val promptText: String = "",
    val templateCategory: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class NovaErrorItem(
    val id: String = "",
    val title: String = "",
    val category: ErrorCategory = ErrorCategory.UNEXPECTED_ERROR,
    val stage: String = "",
    val httpStatus: Int = 0,
    val modelName: String = "",
    val explanation: String = "",
    val technicalDetails: String = "",
    val suggestedResolution: String = "",
    val timestampLabel: String = "",
    val retryable: Boolean = false
) {
    fun formatSimple(): String =
        "[$category] $title (${timestampLabel})\nStage: $stage | Model: ${modelName.ifBlank { "N/A" }} | HTTP: ${if (httpStatus > 0) httpStatus else "N/A"}\n$explanation"

    fun formatFullReport(): String = buildString {
        appendLine("=== NOVA AI BUILDER ERROR REPORT ===")
        appendLine("Title: $title")
        appendLine("Category: ${category.label}")
        appendLine("Timestamp: $timestampLabel")
        appendLine("Request Stage: $stage")
        appendLine("HTTP Status: ${if (httpStatus > 0) httpStatus else "N/A"}")
        appendLine("Model: ${modelName.ifBlank { "N/A" }}")
        appendLine()
        appendLine("Explanation:")
        appendLine(explanation)
        appendLine()
        appendLine("Technical Details:")
        appendLine(technicalDetails.ifBlank { "None recorded" })
        appendLine()
        appendLine("Suggested Resolution:")
        appendLine(suggestedResolution.ifBlank { "Check Error Center or API Manager." })
    }
}

// --- FIRESTORE DATA TRANSFER OBJECTS (1:1 parity with firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class NovaProjectDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val prompt: String = "",
    val analysisJson: String = "{}",
    val architectureJson: String = "{}",
    val filesJson: String = "[]",
    val chatJson: String = "[]",
    val versionsJson: String = "[]",
    val activeModel: String = "gemini-4-hydrogen",
    val generationStage: String = "Ready",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPromptDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val promptText: String = "",
    val templateCategory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NovaErrorDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "",
    val stage: String = "",
    val httpStatus: Long = 0L,
    val modelName: String = "",
    val explanation: String = "",
    val technicalDetails: String = "",
    val suggestedResolution: String = "",
    val timestampLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMetricsDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val aiRequests: Long = 0L,
    val successfulGenerations: Long = 0L,
    val failedGenerations: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- JSON CODEC HELPERS FOR PROJECT SUB-STRUCTURES ---

object NovaJsonCodec {
    fun encodeAnalysis(a: ProjectAnalysis): String = JSONObject().apply {
        put("projectName", a.projectName)
        put("category", a.category)
        put("summary", a.summary)
        put("targetAudience", a.targetAudience)
        put("userRoles", JSONArray(a.userRoles))
        put("mainFeatures", JSONArray(a.mainFeatures))
        put("plannedScreens", JSONArray(a.plannedScreens))
        put("navigationStructure", a.navigationStructure)
        put("dataRequirements", a.dataRequirements)
        put("apiRequirements", a.apiRequirements)
        put("authRequirements", a.authRequirements)
        put("uiDirection", a.uiDirection)
        put("responsiveRequirements", a.responsiveRequirements)
        put("accessibilityRequirements", a.accessibilityRequirements)
        put("securityConsiderations", a.securityConsiderations)
        put("technicalApproach", a.technicalApproach)
        put("dependencies", JSONArray(a.dependencies))
        put("potentialLimitations", JSONArray(a.potentialLimitations))
    }.toString()

    fun decodeAnalysis(raw: String): ProjectAnalysis {
        if (raw.isBlank() || raw == "{}") return ProjectAnalysis()
        return runCatching {
            val o = JSONObject(raw)
            ProjectAnalysis(
                projectName = o.optString("projectName"),
                category = o.optString("category"),
                summary = o.optString("summary"),
                targetAudience = o.optString("targetAudience"),
                userRoles = o.optJSONArray("userRoles").toStringList(),
                mainFeatures = o.optJSONArray("mainFeatures").toStringList(),
                plannedScreens = o.optJSONArray("plannedScreens").toStringList(),
                navigationStructure = o.optString("navigationStructure"),
                dataRequirements = o.optString("dataRequirements"),
                apiRequirements = o.optString("apiRequirements"),
                authRequirements = o.optString("authRequirements"),
                uiDirection = o.optString("uiDirection"),
                responsiveRequirements = o.optString("responsiveRequirements"),
                accessibilityRequirements = o.optString("accessibilityRequirements"),
                securityConsiderations = o.optString("securityConsiderations"),
                technicalApproach = o.optString("technicalApproach"),
                dependencies = o.optJSONArray("dependencies").toStringList(),
                potentialLimitations = o.optJSONArray("potentialLimitations").toStringList()
            )
        }.getOrDefault(ProjectAnalysis())
    }

    fun encodeArchitecture(p: ArchitecturePlan): String = JSONObject().apply {
        put("pattern", p.pattern)
        put("folderTree", p.folderTree)
        put("fileResponsibilities", JSONObject(p.fileResponsibilities))
        put("componentHierarchy", JSONArray(p.componentHierarchy))
        put("dataFlow", p.dataFlow)
        put("stateManagementPlan", p.stateManagementPlan)
        put("apiIntegrationPlan", p.apiIntegrationPlan)
        put("authenticationFlow", p.authenticationFlow)
        put("errorHandlingStrategy", p.errorHandlingStrategy)
        put("testingStrategy", p.testingStrategy)
        put("deploymentConsiderations", p.deploymentConsiderations)
    }.toString()

    fun decodeArchitecture(raw: String): ArchitecturePlan {
        if (raw.isBlank() || raw == "{}") return ArchitecturePlan()
        return runCatching {
            val o = JSONObject(raw)
            val respObj = o.optJSONObject("fileResponsibilities")
            val respMap = buildMap<String, String> {
                respObj?.keys()?.forEach { key ->
                    put(key, respObj.optString(key))
                }
            }
            ArchitecturePlan(
                pattern = o.optString("pattern"),
                folderTree = o.optString("folderTree"),
                fileResponsibilities = respMap,
                componentHierarchy = o.optJSONArray("componentHierarchy").toStringList(),
                dataFlow = o.optString("dataFlow"),
                stateManagementPlan = o.optString("stateManagementPlan"),
                apiIntegrationPlan = o.optString("apiIntegrationPlan"),
                authenticationFlow = o.optString("authenticationFlow"),
                errorHandlingStrategy = o.optString("errorHandlingStrategy"),
                testingStrategy = o.optString("testingStrategy"),
                deploymentConsiderations = o.optString("deploymentConsiderations")
            )
        }.getOrDefault(ArchitecturePlan())
    }

    fun encodeFiles(files: List<ProjectFile>): String {
        val arr = JSONArray()
        files.forEach { f ->
            arr.put(
                JSONObject().apply {
                    put("path", f.path)
                    put("content", f.content)
                    put("language", f.language)
                    put("original", f.originalGeneratedContent)
                    put("updatedAtMs", f.updatedAtMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeFiles(raw: String): List<ProjectFile> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                val content = o.optString("content")
                ProjectFile(
                    path = o.optString("path"),
                    content = content,
                    language = o.optString("language", "text"),
                    originalGeneratedContent = o.optString("original", content),
                    updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeChat(messages: List<ChatMessage>): String {
        val arr = JSONArray()
        messages.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("role", m.role)
                    put("intentType", m.intentType)
                    put("text", m.text)
                    if (m.proposedFilePath != null) put("proposedFilePath", m.proposedFilePath)
                    if (m.proposedContent != null) put("proposedContent", m.proposedContent)
                    put("applied", m.applied)
                    put("timestampLabel", m.timestampLabel)
                }
            )
        }
        return arr.toString()
    }

    fun decodeChat(raw: String): List<ChatMessage> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                ChatMessage(
                    id = o.optString("id"),
                    role = o.optString("role", "assistant"),
                    intentType = o.optString("intentType", "question"),
                    text = o.optString("text"),
                    proposedFilePath = o.optString("proposedFilePath").takeIf { it.isNotBlank() },
                    proposedContent = o.optString("proposedContent").takeIf { it.isNotBlank() },
                    applied = o.optBoolean("applied", false),
                    timestampLabel = o.optString("timestampLabel")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeVersions(versions: List<ProjectVersion>): String {
        // Keep payload well below 300KB rule limit by keeping latest 5 snapshots
        val bounded = versions.take(5)
        val arr = JSONArray()
        bounded.forEach { v ->
            arr.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("label", v.label)
                    put("timestampLabel", v.timestampLabel)
                    put("changedFiles", JSONArray(v.changedFiles))
                    put("files", JSONArray(encodeFiles(v.files)))
                }
            )
        }
        val encoded = arr.toString()
        return if (encoded.length <= 280_000) encoded else "[]"
    }

    fun decodeVersions(raw: String): List<ProjectVersion> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                ProjectVersion(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    timestampLabel = o.optString("timestampLabel"),
                    changedFiles = o.optJSONArray("changedFiles").toStringList(),
                    files = decodeFiles(o.optJSONArray("files")?.toString() ?: "[]")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
