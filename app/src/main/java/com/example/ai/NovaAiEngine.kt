package com.example.ai

import android.util.Log
import com.example.model.AiModelDescriptor
import com.example.model.AiProviderMode
import com.example.model.ArchitecturePlan
import com.example.model.ErrorCategory
import com.example.model.NovaErrorItem
import com.example.model.NovaProject
import com.example.model.PendingPatch
import com.example.model.ProjectAnalysis
import com.example.model.ProjectFile
import com.example.model.ValidationIssue
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "NovaAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val HTTP_STATUS_REGEX = Regex("\\b([45]\\d{2})\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

private val DEPRECATED_MODEL_IDS = setOf(
    "gemini-2.5-pro",
    "models/gemini-2.5-pro",
    "gemini-2.5-flash",
    "gemini-2.5-flash-lite",
    "gemini-2.0-flash",
    "gemini-2.0-pro",
    "gemini-1.5-pro",
    "gemini-1.5-flash",
    "gemini-pro"
)

data class AssistantTurnResult(
    val intentType: String,
    val replyText: String,
    val proposedFilePath: String? = null,
    val proposedContent: String? = null
)

class NovaAiException(
    val errorItem: NovaErrorItem
) : Exception(errorItem.explanation)

class NovaAiEngine {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val verifiedFirebaseModels: List<AiModelDescriptor> = listOf(
        AiModelDescriptor(
            id = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            description = "Default flagship efficiency model for app analysis, architecture planning, and multi-file code generation.",
            supportsStreaming = true,
            supportsStructuredJson = true,
            recommendedThinking = "LOW",
            verifiedSource = "Firebase AI Logic Catalog"
        ),
        AiModelDescriptor(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            description = "Ultra-fast low-latency model used for quick interactive edits and automatic failover.",
            supportsStreaming = true,
            supportsStructuredJson = true,
            recommendedThinking = "MINIMAL",
            verifiedSource = "Firebase AI Logic Catalog"
        ),
        AiModelDescriptor(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            description = "Balanced general-use coding and multimodal model.",
            supportsStreaming = true,
            supportsStructuredJson = true,
            recommendedThinking = "LOW",
            verifiedSource = "Firebase AI Logic Catalog"
        ),
        AiModelDescriptor(
            id = "gemini-4-argon",
            displayName = "Gemini 4 Argon",
            description = "Deep reasoning model for complex multi-screen architectures (requires Blaze plan).",
            supportsStreaming = true,
            supportsStructuredJson = true,
            recommendedThinking = "LOW",
            verifiedSource = "Firebase AI Logic Catalog"
        )
    )

    private fun thinkingLevelFor(modelName: String): ThinkingLevel = when (modelName) {
        "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
        else -> ThinkingLevel.LOW
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private fun createFirebaseModel(
        modelName: String,
        systemInstructionText: String? = null,
        schema: Schema? = null,
        maxTokens: Int = 4096
    ): GenerativeModel {
        val level = thinkingLevelFor(modelName)
        val config: GenerationConfig = generationConfig {
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
            }
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        return if (systemInstructionText != null) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = config,
                systemInstruction = content { text(systemInstructionText) }
            )
        } else {
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = config
            )
        }
    }

    private suspend fun runFirebaseJsonStream(
        selectedModel: String,
        prompt: String,
        systemInstruction: String,
        schema: Schema,
        maxTokens: Int,
        stage: String
    ): Pair<String, String> {
        val cleanSelected = selectedModel.removePrefix("models/")
        validateModelNotDeprecated(cleanSelected, stage)

        val primary by lazy {
            createFirebaseModel(cleanSelected, systemInstruction, schema, maxTokens)
        }
        val fallback by lazy {
            createFirebaseModel("gemini-3.5-flash-lite", systemInstruction, schema, maxTokens)
        }

        var usedModel: String = cleanSelected
        val rawText = try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                primary.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString()
            }
            result
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $cleanSelected timed out; falling back to gemini-3.5-flash-lite", e)
            if (cleanSelected == "gemini-3.5-flash-lite") {
                throw NovaAiException(classifyThrowable(e, stage, cleanSelected))
            }
            usedModel = "gemini-3.5-flash-lite"
            try {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    fallback.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) sb.append(delta)
                    }
                    sb.toString()
                }
            } catch (fallbackErr: CancellationException) {
                throw fallbackErr
            } catch (fallbackErr: Exception) {
                throw NovaAiException(classifyThrowable(fallbackErr, stage, "gemini-3.5-flash-lite"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isTransientAiFailure(e) && cleanSelected != "gemini-3.5-flash-lite") {
                Log.w(TAG, "Primary model $cleanSelected transient failure; falling back", e)
                usedModel = "gemini-3.5-flash-lite"
                try {
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        val sb = StringBuilder()
                        fallback.generateContentStream(prompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) sb.append(delta)
                        }
                        sb.toString()
                    }
                } catch (fallbackErr: CancellationException) {
                    throw fallbackErr
                } catch (fallbackErr: Exception) {
                    throw NovaAiException(classifyThrowable(fallbackErr, stage, "gemini-3.5-flash-lite"))
                }
            } else {
                throw NovaAiException(classifyThrowable(e, stage, cleanSelected))
            }
        }

        if (rawText.isBlank()) {
            throw NovaAiException(
                NovaErrorItem(
                    id = "err_${UUID.randomUUID().toString().take(8)}",
                    title = "Empty AI Response",
                    category = ErrorCategory.GENERATION_ERROR,
                    stage = stage,
                    modelName = usedModel,
                    explanation = "The model completed without returning any output text.",
                    technicalDetails = "Empty accumulated response stream from $usedModel.",
                    suggestedResolution = "Retry the request or refine your prompt.",
                    timestampLabel = nowLabel(),
                    retryable = true
                )
            )
        }
        return rawText to usedModel
    }

    private suspend fun runCustomRestJson(
        apiKey: String,
        modelId: String,
        prompt: String,
        systemInstruction: String,
        stage: String
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val cleanModel = modelId.removePrefix("models/")
        validateModelNotDeprecated(cleanModel, stage)
        if (apiKey.isBlank()) {
            throw NovaAiException(
                NovaErrorItem(
                    id = "err_${UUID.randomUUID().toString().take(8)}",
                    title = "Missing Custom Gemini API Key",
                    category = ErrorCategory.AUTH_ERROR,
                    stage = stage,
                    httpStatus = 401,
                    modelName = cleanModel,
                    explanation = "Custom Gemini REST mode is selected, but no API key is configured.",
                    technicalDetails = "API key string was empty.",
                    suggestedResolution = "Enter a valid Gemini API key in API Manager or switch to Managed Firebase AI Logic.",
                    timestampLabel = nowLabel(),
                    retryable = false
                )
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
        val bodyJson = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            })
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            ))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("maxOutputTokens", 8192)
            })
        }.toString()

        var lastError: NovaErrorItem? = null
        val delays = listOf(0L, 1200L, 2600L)
        for ((attempt, backoffMs) in delays.withIndex()) {
            if (backoffMs > 0) delay(backoffMs)
            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey.trim())
                .header("Content-Type", "application/json")
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()

            try {
                httpClient.newCall(request).execute().use { resp ->
                    val respText = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val root = JSONObject(respText)
                        val text = root.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text")
                            .orEmpty()
                        if (text.isBlank()) {
                            throw IllegalStateException("REST response contained empty candidate text.")
                        }
                        return@withContext text to cleanModel
                    } else {
                        val parsedErr = parseRestHttpError(resp.code, respText, stage, cleanModel)
                        lastError = parsedErr
                        if (resp.code !in listOf(429, 503, 504) || attempt == delays.lastIndex) {
                            throw NovaAiException(parsedErr)
                        }
                    }
                }
            } catch (e: NovaAiException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val classified = classifyThrowable(e, stage, cleanModel, apiKey)
                lastError = classified
                if (attempt == delays.lastIndex || e !is SocketTimeoutException) {
                    throw NovaAiException(classified)
                }
            }
        }
        throw NovaAiException(
            lastError ?: classifyThrowable(IllegalStateException("Request failed"), stage, cleanModel, apiKey)
        )
    }

    private fun validateModelNotDeprecated(modelId: String, stage: String) {
        if (modelId.lowercase() in DEPRECATED_MODEL_IDS) {
            throw NovaAiException(
                NovaErrorItem(
                    id = "err_${UUID.randomUUID().toString().take(8)}",
                    title = "Deprecated or Unavailable Model ($modelId)",
                    category = ErrorCategory.MODEL_ERROR,
                    stage = stage,
                    httpStatus = 404,
                    modelName = modelId,
                    explanation = "Model '$modelId' is retired or unavailable for new generation requests.",
                    technicalDetails = "Blocked deprecated model ID '$modelId' before request dispatch. Previous NOVA versions used models/gemini-2.5-pro which is unavailable.",
                    suggestedResolution = "Select a verified active model such as gemini-4-hydrogen or gemini-3.5-flash-lite in Model Manager.",
                    timestampLabel = nowLabel(),
                    retryable = false
                )
            )
        }
    }

    suspend fun testConnection(
        providerMode: AiProviderMode,
        modelId: String,
        customApiKey: String
    ): Result<String> {
        val stage = "API Connection Test"
        return try {
            val cleanModel = modelId.removePrefix("models/")
            validateModelNotDeprecated(cleanModel, stage)
            if (providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
                val pingSchema = Schema.obj(
                    properties = mapOf("status" to Schema.string("OK"))
                )
                val (_, used) = runFirebaseJsonStream(
                    selectedModel = cleanModel,
                    prompt = "Respond with JSON {\"status\": \"OK\"}",
                    systemInstruction = "Return valid JSON only.",
                    schema = pingSchema,
                    maxTokens = 256,
                    stage = stage
                )
                Result.success("Connected via Firebase AI Logic ($used)")
            } else {
                val models = discoverModels(providerMode, customApiKey).getOrThrow()
                if (models.any { it.id == cleanModel }) {
                    Result.success("Connected to Gemini REST API (${models.size} models available, $cleanModel verified)")
                } else {
                    Result.success("API key valid (${models.size} models discovered). Selected model '$cleanModel' not in account list.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NovaAiException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(NovaAiException(classifyThrowable(e, stage, modelId, customApiKey)))
        }
    }

    suspend fun discoverModels(
        providerMode: AiProviderMode,
        customApiKey: String
    ): Result<List<AiModelDescriptor>> = withContext(Dispatchers.IO) {
        if (providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
            return@withContext Result.success(verifiedFirebaseModels)
        }
        val stage = "Model Discovery"
        if (customApiKey.isBlank()) {
            return@withContext Result.failure(
                NovaAiException(
                    NovaErrorItem(
                        id = "err_${UUID.randomUUID().toString().take(8)}",
                        title = "API Key Required for REST Model Discovery",
                        category = ErrorCategory.AUTH_ERROR,
                        stage = stage,
                        httpStatus = 401,
                        modelName = "",
                        explanation = "Enter a Gemini API key in API Manager to query generativelanguage.googleapis.com/v1beta/models, or use Managed Firebase AI Logic.",
                        technicalDetails = "Custom API key was blank.",
                        suggestedResolution = "Provide a Gemini API key or switch to Firebase AI Logic (Managed).",
                        timestampLabel = nowLabel(),
                        retryable = false
                    )
                )
            )
        }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models")
            .header("x-goog-api-key", customApiKey.trim())
            .get()
            .build()
        try {
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        NovaAiException(parseRestHttpError(resp.code, body, stage, "models.list"))
                    )
                }
                val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
                val discovered = mutableListOf<AiModelDescriptor>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val rawName = obj.optString("name")
                    val id = rawName.removePrefix("models/")
                    val methods = obj.optJSONArray("supportedGenerationMethods")
                    val supportsGenerate = (0 until (methods?.length() ?: 0)).any {
                        methods?.optString(it) == "generateContent"
                    }
                    if (supportsGenerate && id.isNotBlank() && id !in DEPRECATED_MODEL_IDS) {
                        discovered += AiModelDescriptor(
                            id = id,
                            displayName = obj.optString("displayName", id),
                            description = obj.optString("description", "Discovered from Gemini API account."),
                            supportsStreaming = true,
                            supportsStructuredJson = true,
                            recommendedThinking = if (id.contains("lite")) "MINIMAL" else "LOW",
                            verifiedSource = "v1beta/models API"
                        )
                    }
                }
                if (discovered.isEmpty()) {
                    return@withContext Result.failure(
                        NovaAiException(
                            NovaErrorItem(
                                id = "err_${UUID.randomUUID().toString().take(8)}",
                                title = "No Compatible Models Found",
                                category = ErrorCategory.MODEL_ERROR,
                                stage = stage,
                                modelName = "",
                                explanation = "The account returned zero models supporting generateContent.",
                                technicalDetails = "models.list returned ${arr.length()} total entries, 0 active generateContent models.",
                                suggestedResolution = "Verify API key permissions or switch to Managed Firebase AI Logic.",
                                timestampLabel = nowLabel(),
                                retryable = true
                            )
                        )
                    )
                }
                Result.success(discovered)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(NovaAiException(classifyThrowable(e, stage, "models.list", customApiKey)))
        }
    }

    suspend fun analyzeAppIdea(
        prompt: String,
        providerMode: AiProviderMode,
        modelId: String,
        customApiKey: String
    ): Pair<ProjectAnalysis, String> {
        val stage = "02 — Understanding requirements"
        val schema = Schema.obj(
            properties = mapOf(
                "projectName" to Schema.string("Short professional app name"),
                "category" to Schema.string("App category e.g. AI Chatbot, Expense Tracker"),
                "summary" to Schema.string("2-3 sentence summary"),
                "targetAudience" to Schema.string("Target users"),
                "userRoles" to Schema.array(Schema.string(), "User roles"),
                "mainFeatures" to Schema.array(Schema.string(), "Core features"),
                "plannedScreens" to Schema.array(Schema.string(), "Planned screens/views"),
                "navigationStructure" to Schema.string("Navigation approach"),
                "dataRequirements" to Schema.string("Client/server data storage needs"),
                "apiRequirements" to Schema.string("Required APIs or offline fallbacks"),
                "authRequirements" to Schema.string("Authentication design"),
                "uiDirection" to Schema.string("Visual theme and layout style"),
                "responsiveRequirements" to Schema.string("Mobile 360px to desktop adaptation"),
                "accessibilityRequirements" to Schema.string("Contrast, semantics, touch targets"),
                "securityConsiderations" to Schema.string("Input sanitization and secret separation"),
                "technicalApproach" to Schema.string("HTML5/CSS3/Vanilla JS architecture notes"),
                "dependencies" to Schema.array(Schema.string(), "Zero or minimal dependencies"),
                "potentialLimitations" to Schema.array(Schema.string(), "Honest browser/backend limitations")
            )
        )

        val sysPrompt = """
            You are NOVA, a senior full-stack software architect.
            Analyze the user's application idea and infer sensible defaults without asking unnecessary questions.
            Return ONLY raw JSON matching the schema.
        """.trimIndent()

        val userPrompt = """
            Analyze this app idea for a responsive mobile-first web application:
            "$prompt"
            Return JSON with fields: projectName, category, summary, targetAudience, userRoles, mainFeatures, plannedScreens, navigationStructure, dataRequirements, apiRequirements, authRequirements, uiDirection, responsiveRequirements, accessibilityRequirements, securityConsiderations, technicalApproach, dependencies, potentialLimitations.
        """.trimIndent()

        val (jsonStr, usedModel) = if (providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
            runFirebaseJsonStream(modelId, userPrompt, sysPrompt, schema, 4096, stage)
        } else {
            runCustomRestJson(customApiKey, modelId, userPrompt, sysPrompt, stage)
        }

        val parsed = parseAnalysisJson(jsonStr, stage, usedModel)
        return parsed to usedModel
    }

    suspend fun planArchitecture(
        prompt: String,
        analysis: ProjectAnalysis,
        providerMode: AiProviderMode,
        modelId: String,
        customApiKey: String
    ): Pair<ArchitecturePlan, String> {
        val stage = "04 — Designing architecture"
        val schema = Schema.obj(
            properties = mapOf(
                "pattern" to Schema.string("Architecture pattern e.g. Modular Vanilla JS MVC"),
                "folderTree" to Schema.string("ASCII folder tree for project/"),
                "fileResponsibilities" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "path" to Schema.string(),
                            "responsibility" to Schema.string()
                        )
                    ),
                    "List of file responsibilities"
                ),
                "componentHierarchy" to Schema.array(Schema.string(), "UI component hierarchy"),
                "dataFlow" to Schema.string("Data flow description"),
                "stateManagementPlan" to Schema.string("Client state management plan"),
                "apiIntegrationPlan" to Schema.string("API and backend separation plan"),
                "authenticationFlow" to Schema.string("Auth flow and honest frontend/backend boundary"),
                "errorHandlingStrategy" to Schema.string("Error handling and recovery strategy"),
                "testingStrategy" to Schema.string("Testing plan"),
                "deploymentConsiderations" to Schema.string("Static hosting & backend proxy notes")
            )
        )

        val sysPrompt = "You are NOVA, a principal systems architect. Return ONLY valid raw JSON matching the schema."
        val userPrompt = """
            Design a modular multi-file web application architecture for:
            App Name: ${analysis.projectName}
            Category: ${analysis.category}
            Prompt: $prompt
            Features: ${analysis.mainFeatures.joinToString("; ")}
            Screens: ${analysis.plannedScreens.joinToString("; ")}
            Include index.html, styles/main.css, styles/components.css, scripts/app.js, scripts/storage.js, and README.md.
        """.trimIndent()

        val (jsonStr, usedModel) = if (providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
            runFirebaseJsonStream(modelId, userPrompt, sysPrompt, schema, 4096, stage)
        } else {
            runCustomRestJson(customApiKey, modelId, userPrompt, sysPrompt, stage)
        }

        val parsed = parseArchitectureJson(jsonStr, stage, usedModel)
        return parsed to usedModel
    }

    suspend fun generateProjectFiles(
        prompt: String,
        analysis: ProjectAnalysis,
        architecture: ArchitecturePlan,
        providerMode: AiProviderMode,
        modelId: String,
        customApiKey: String
    ): Pair<List<ProjectFile>, String> {
        val stage = "05 — Generating source code"
        val schema = Schema.obj(
            properties = mapOf(
                "files" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "path" to Schema.string("Relative file path e.g. index.html"),
                            "language" to Schema.string("html, css, js, or md"),
                            "content" to Schema.string("Complete functional source code")
                        )
                    ),
                    "All project source files"
                )
            )
        )

        val sysPrompt = """
            You are NOVA, a senior frontend engineer.
            Generate COMPLETE, working, production-quality HTML5, CSS3, and Vanilla JavaScript source code—no stubs, no TODOs, no placeholders.
            Use modern dark or thematic styling, mobile-first responsive CSS, accessible semantic HTML, XSS-safe DOM updates (textContent/escapeHtml), LocalStorage persistence, and real interactive workflows.
            Ensure index.html links styles/main.css and styles/components.css and loads scripts/storage.js and scripts/app.js.
            Never embed API keys or secrets.
            Return ONLY raw JSON matching the schema.
        """.trimIndent()

        val userPrompt = """
            Build the complete multi-file web application:
            Name: ${analysis.projectName}
            Category: ${analysis.category}
            Prompt: $prompt
            Features: ${analysis.mainFeatures.joinToString(", ")}
            Screens: ${analysis.plannedScreens.joinToString(", ")}
            UI Direction: ${analysis.uiDirection}
            Architecture Pattern: ${architecture.pattern}
            Folder Tree:
            ${architecture.folderTree}
            
            Generate complete files:
            1. index.html
            2. styles/main.css
            3. styles/components.css
            4. scripts/storage.js
            5. scripts/app.js
            6. README.md
        """.trimIndent()

        val (jsonStr, usedModel) = if (providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
            runFirebaseJsonStream(modelId, userPrompt, sysPrompt, schema, 8192, stage)
        } else {
            runCustomRestJson(customApiKey, modelId, userPrompt, sysPrompt, stage)
        }

        val files = parseGeneratedFilesJson(jsonStr, stage, usedModel)
        return files to usedModel
    }

    suspend fun fixCodeWithAi(
        file: ProjectFile,
        errorDescription: String,
        providerMode: AiProviderMode,
        modelId: String,
        customApiKey: String
    ): Pair<PendingPatch, String> {
        val stage = "AI Error Repair"
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short fix summary"),
                "explanation" to Schema.string("What was wrong and how the patch fixes it"),
                "patchedContent" to Schema.string("Complete corrected file content")
            )
        )

        val sysPrompt = "You are NOVA's automated bug repair engineer. Fix ONLY the issue in the target file while preserving all working functionality. Return ONLY raw JSON."
        val userPrompt = """
            Target File: ${file.path}
            Error / Issue: $errorDescription

            Current File Content:
            ${file.content}

            Return JSON with title, explanation, and complete patchedContent for ${file.path}.
        """.trimIndent()

        val (jsonStr, usedModel) = if (providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
            runFirebaseJsonStream(modelId, userPrompt, sysPrompt, schema, 8192, stage)
        } else {
            runCustomRestJson(customApiKey, modelId, userPrompt, sysPrompt, stage)
        }

        val obj = parseJsonSafe(jsonStr, stage, usedModel)
        val patched = obj.optString("patchedContent")
        if (patched.isBlank()) {
            throw NovaAiException(
                NovaErrorItem(
                    id = "err_${UUID.randomUUID().toString().take(8)}",
                    title = "Empty Patch Returned",
                    category = ErrorCategory.GENERATION_ERROR,
                    stage = stage,
                    modelName = usedModel,
                    explanation = "AI returned an empty patchedContent field.",
                    technicalDetails = jsonStr.take(1000),
                    suggestedResolution = "Retry Fix with AI or edit manually in Code Studio.",
                    timestampLabel = nowLabel(),
                    retryable = true
                )
            )
        }
        return PendingPatch(
            id = "patch_${UUID.randomUUID().toString().take(8)}",
            title = obj.optString("title", "AI Fix for ${file.fileName}"),
            targetFilePath = file.path,
            explanation = obj.optString("explanation", "Applied targeted repair."),
            previousContent = file.content,
            patchedContent = patched
        ) to usedModel
    }

    suspend fun sendAssistantMessage(
        userMessage: String,
        project: NovaProject,
        activeFile: ProjectFile?,
        providerMode: AiProviderMode,
        modelId: String,
        customApiKey: String
    ): Pair<AssistantTurnResult, String> {
        val stage = "AI Conversation Assistant"
        val schema = Schema.obj(
            properties = mapOf(
                "intentType" to Schema.enumeration(listOf("question", "modify", "debug", "explain")),
                "replyText" to Schema.string("Helpful explanation or answer"),
                "proposedFilePath" to Schema.string("Path of file to modify if intentType is modify or debug, else empty string"),
                "proposedContent" to Schema.string("Complete updated file content if proposing a change, else empty string")
            )
        )

        val fileSummary = project.files.joinToString("\n") { "- ${it.path} (${it.sizeBytes} bytes)" }
        val activeSnippet = activeFile?.let {
            "Active file (${it.path}):\n${it.content.take(8000)}"
        } ?: "No file currently open."

        val sysPrompt = """
            You are NOVA, an autonomous project-aware software assistant inside NOVA AI Builder.
            Classify the user's request as 'question', 'modify', 'debug', or 'explain'.
            When the user asks to modify the project (e.g., add a login page, add dark mode, add search, change colors) or fix a bug, you MUST provide the complete updated file in proposedFilePath and proposedContent so the user can apply the change directly.
            Return ONLY raw JSON matching the schema.
        """.trimIndent()

        val prompt = """
            Project: ${project.name} (${project.category})
            Prompt: ${project.prompt}
            Files:
            $fileSummary

            $activeSnippet

            User Request: "$userMessage"
        """.trimIndent()

        val (jsonStr, usedModel) = if (providerMode == AiProviderMode.FIREBASE_AI_LOGIC) {
            runFirebaseJsonStream(modelId, prompt, sysPrompt, schema, 8192, stage)
        } else {
            runCustomRestJson(customApiKey, modelId, prompt, sysPrompt, stage)
        }

        val obj = parseJsonSafe(jsonStr, stage, usedModel)
        val path = obj.optString("proposedFilePath").takeIf { it.isNotBlank() }
        val content = obj.optString("proposedContent").takeIf { it.isNotBlank() }
        return AssistantTurnResult(
            intentType = obj.optString("intentType", "question"),
            replyText = obj.optString("replyText", "Done."),
            proposedFilePath = path,
            proposedContent = content
        ) to usedModel
    }

    fun validateProjectFiles(files: List<ProjectFile>): List<ValidationIssue> {
        val issues = mutableListOf<ValidationIssue>()
        if (files.none { it.path.equals("index.html", ignoreCase = true) }) {
            issues += ValidationIssue(
                filePath = "index.html",
                severity = "WARNING",
                message = "Missing root index.html entry file; Live Preview will show a fallback screen."
            )
        }
        val secretRegex = Regex("""AIza[0-9A-Za-z\-_]{20,}|sk-[0-9A-Za-z]{20,}""")
        files.forEach { file ->
            if (file.path.contains("..") || file.path.startsWith("/")) {
                issues += ValidationIssue(
                    filePath = file.path,
                    severity = "ERROR",
                    message = "Invalid file path (contains '..' or leading '/')."
                )
            }
            if (secretRegex.containsMatchIn(file.content)) {
                issues += ValidationIssue(
                    filePath = file.path,
                    severity = "ERROR",
                    message = "Potential hardcoded API key detected; secrets must never be embedded in client code."
                )
            }
            when {
                file.path.endsWith(".html", ignoreCase = true) -> {
                    val lower = file.content.lowercase()
                    if (!lower.contains("<html") || !lower.contains("</html>")) {
                        issues += ValidationIssue(file.path, "WARNING", "Missing opening or closing <html> tag.")
                    }
                    if (!lower.contains("<body") || !lower.contains("</body>")) {
                        issues += ValidationIssue(file.path, "WARNING", "Missing opening or closing <body> tag.")
                    }
                    val openScripts = Regex("<script\\b", RegexOption.IGNORE_CASE).findAll(file.content).count()
                    val closeScripts = Regex("</script>", RegexOption.IGNORE_CASE).findAll(file.content).count()
                    if (openScripts != closeScripts) {
                        issues += ValidationIssue(file.path, "ERROR", "Unbalanced <script> tags ($openScripts open vs $closeScripts close).")
                    }
                }
                file.path.endsWith(".css", ignoreCase = true) -> {
                    val openBraces = file.content.count { it == '{' }
                    val closeBraces = file.content.count { it == '}' }
                    if (openBraces != closeBraces) {
                        issues += ValidationIssue(file.path, "ERROR", "Unbalanced CSS braces ($openBraces '{' vs $closeBraces '}').")
                    }
                }
                file.path.endsWith(".js", ignoreCase = true) -> {
                    if (file.content.contains("eval(")) {
                        issues += ValidationIssue(file.path, "WARNING", "Avoid using eval() in generated JavaScript for security.")
                    }
                    val openBraces = file.content.count { it == '{' }
                    val closeBraces = file.content.count { it == '}' }
                    if (kotlin.math.abs(openBraces - closeBraces) > 1) {
                        issues += ValidationIssue(file.path, "WARNING", "Potentially unbalanced JS braces ($openBraces '{' vs $closeBraces '}').")
                    }
                }
            }
        }
        return issues
    }

    private fun parseJsonSafe(raw: String, stage: String, model: String): JSONObject {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            JSONObject(cleaned)
        } catch (e: Exception) {
            throw NovaAiException(
                NovaErrorItem(
                    id = "err_${UUID.randomUUID().toString().take(8)}",
                    title = "Invalid Structured JSON Response",
                    category = ErrorCategory.JSON_PARSING_ERROR,
                    stage = stage,
                    modelName = model,
                    explanation = "The AI returned output that could not be parsed as valid JSON.",
                    technicalDetails = "${e.message}\n\nRaw preview:\n${raw.take(1500)}",
                    suggestedResolution = "Retry the generation or switch to gemini-4-hydrogen / gemini-3.5-flash-lite.",
                    timestampLabel = nowLabel(),
                    retryable = true
                )
            )
        }
    }

    private fun parseAnalysisJson(raw: String, stage: String, model: String): ProjectAnalysis {
        val o = parseJsonSafe(raw, stage, model)
        return ProjectAnalysis(
            projectName = o.optString("projectName", "Nova Web App"),
            category = o.optString("category", "Web Application"),
            summary = o.optString("summary"),
            targetAudience = o.optString("targetAudience"),
            userRoles = o.optJSONArray("userRoles").toList(),
            mainFeatures = o.optJSONArray("mainFeatures").toList(),
            plannedScreens = o.optJSONArray("plannedScreens").toList(),
            navigationStructure = o.optString("navigationStructure"),
            dataRequirements = o.optString("dataRequirements"),
            apiRequirements = o.optString("apiRequirements"),
            authRequirements = o.optString("authRequirements"),
            uiDirection = o.optString("uiDirection"),
            responsiveRequirements = o.optString("responsiveRequirements"),
            accessibilityRequirements = o.optString("accessibilityRequirements"),
            securityConsiderations = o.optString("securityConsiderations"),
            technicalApproach = o.optString("technicalApproach"),
            dependencies = o.optJSONArray("dependencies").toList(),
            potentialLimitations = o.optJSONArray("potentialLimitations").toList()
        )
    }

    private fun parseArchitectureJson(raw: String, stage: String, model: String): ArchitecturePlan {
        val o = parseJsonSafe(raw, stage, model)
        val respArr = o.optJSONArray("fileResponsibilities")
        val respMap = linkedMapOf<String, String>()
        if (respArr != null) {
            for (i in 0 until respArr.length()) {
                val item = respArr.optJSONObject(i) ?: continue
                val p = item.optString("path")
                val r = item.optString("responsibility")
                if (p.isNotBlank()) respMap[p] = r
            }
        }
        return ArchitecturePlan(
            pattern = o.optString("pattern", "Modular Vanilla JS"),
            folderTree = o.optString("folderTree"),
            fileResponsibilities = respMap,
            componentHierarchy = o.optJSONArray("componentHierarchy").toList(),
            dataFlow = o.optString("dataFlow"),
            stateManagementPlan = o.optString("stateManagementPlan"),
            apiIntegrationPlan = o.optString("apiIntegrationPlan"),
            authenticationFlow = o.optString("authenticationFlow"),
            errorHandlingStrategy = o.optString("errorHandlingStrategy"),
            testingStrategy = o.optString("testingStrategy"),
            deploymentConsiderations = o.optString("deploymentConsiderations")
        )
    }

    private fun parseGeneratedFilesJson(raw: String, stage: String, model: String): List<ProjectFile> {
        val o = parseJsonSafe(raw, stage, model)
        val arr = o.optJSONArray("files")
            ?: throw NovaAiException(
                NovaErrorItem(
                    id = "err_${UUID.randomUUID().toString().take(8)}",
                    title = "Missing Files Array in AI Output",
                    category = ErrorCategory.JSON_PARSING_ERROR,
                    stage = stage,
                    modelName = model,
                    explanation = "AI response JSON did not contain a 'files' array.",
                    technicalDetails = raw.take(1500),
                    suggestedResolution = "Retry generation.",
                    timestampLabel = nowLabel(),
                    retryable = true
                )
            )
        val files = (0 until arr.length()).mapNotNull { idx ->
            val item = arr.optJSONObject(idx) ?: return@mapNotNull null
            val path = item.optString("path").trim().trimStart('/')
            val content = item.optString("content")
            if (path.isBlank() || path.contains("..") || content.isBlank()) return@mapNotNull null
            val lang = item.optString("language").ifBlank {
                path.substringAfterLast('.', "txt")
            }
            ProjectFile(path = path, content = content, language = lang)
        }
        if (files.isEmpty()) {
            throw NovaAiException(
                NovaErrorItem(
                    id = "err_${UUID.randomUUID().toString().take(8)}",
                    title = "Zero Valid Files Generated",
                    category = ErrorCategory.GENERATION_ERROR,
                    stage = stage,
                    modelName = model,
                    explanation = "AI returned an empty or invalid file list.",
                    technicalDetails = raw.take(1500),
                    suggestedResolution = "Retry generation with a clearer prompt.",
                    timestampLabel = nowLabel(),
                    retryable = true
                )
            )
        }
        return files
    }

    private fun parseRestHttpError(
        code: Int,
        body: String,
        stage: String,
        modelName: String
    ): NovaErrorItem {
        val message = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").ifBlank { body.take(600) }

        val category = when (code) {
            401, 403 -> ErrorCategory.AUTH_ERROR
            404 -> ErrorCategory.MODEL_ERROR
            429 -> ErrorCategory.RATE_LIMIT_ERROR
            408, 504 -> ErrorCategory.TIMEOUT_ERROR
            else -> ErrorCategory.API_ERROR
        }
        val resolution = when (code) {
            401, 403 -> "Verify your API key is valid and enabled for Gemini API, or switch to Managed Firebase AI Logic."
            404 -> "Selected model '$modelName' was not found or is deprecated. Refresh available models in Model Manager."
            429 -> "Rate limit reached. Wait briefly and retry, or switch to gemini-3.5-flash-lite."
            503, 504 -> "Upstream service temporarily overloaded. Retry in a few seconds."
            else -> "Inspect technical details and verify request parameters."
        }
        return NovaErrorItem(
            id = "err_${UUID.randomUUID().toString().take(8)}",
            title = "HTTP $code from Gemini API",
            category = category,
            stage = stage,
            httpStatus = code,
            modelName = modelName,
            explanation = message.ifBlank { "Gemini API returned HTTP $code." },
            technicalDetails = "HTTP $code | Model: $modelName | Body: ${body.take(2000)}",
            suggestedResolution = resolution,
            timestampLabel = nowLabel(),
            retryable = code in listOf(429, 500, 503, 504)
        )
    }

    fun classifyThrowable(
        e: Throwable,
        stage: String,
        modelName: String,
        secretToRedact: String = ""
    ): NovaErrorItem {
        val rawMsg = (e.message ?: e.toString()).let { msg ->
            if (secretToRedact.isNotBlank()) msg.replace(secretToRedact, "[REDACTED]") else msg
        }
        val lower = rawMsg.lowercase()
        val httpCode = HTTP_STATUS_REGEX.find(rawMsg)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val category = when {
            e is TimeoutCancellationException || e is RequestTimeoutException || e is SocketTimeoutException ->
                ErrorCategory.TIMEOUT_ERROR
            e is QuotaExceededException || httpCode == 429 || "quota" in lower || "rate limit" in lower ->
                ErrorCategory.RATE_LIMIT_ERROR
            "app check" in lower || httpCode == 401 || httpCode == 403 || "api key" in lower ->
                ErrorCategory.AUTH_ERROR
            "not found" in lower || "no longer available" in lower || "deprecated" in lower || httpCode == 404 ->
                ErrorCategory.MODEL_ERROR
            e is IOException || "unable to resolve host" in lower || "network" in lower ->
                ErrorCategory.NETWORK_ERROR
            else -> ErrorCategory.API_ERROR
        }

        val resolution = when (category) {
            ErrorCategory.TIMEOUT_ERROR -> "The request exceeded the timeout window. Retry or choose gemini-3.5-flash-lite."
            ErrorCategory.RATE_LIMIT_ERROR -> "Quota or rate limit hit. Wait a moment before retrying."
            ErrorCategory.AUTH_ERROR -> "Check App Check / sign-in status, or verify your API configuration in API Manager."
            ErrorCategory.MODEL_ERROR -> "Select a supported active model (e.g. gemini-4-hydrogen) in Model Manager."
            ErrorCategory.NETWORK_ERROR -> "Verify device internet connectivity and retry."
            else -> "Review technical details and retry the operation."
        }

        return NovaErrorItem(
            id = "err_${UUID.randomUUID().toString().take(8)}",
            title = "${category.label}${if (httpCode > 0) " (HTTP $httpCode)" else ""}",
            category = category,
            stage = stage,
            httpStatus = httpCode,
            modelName = modelName,
            explanation = rawMsg.take(500).ifBlank { "An AI service error occurred." },
            technicalDetails = "${e::class.java.simpleName}: $rawMsg\n${e.stackTraceToString().take(2000)}",
            suggestedResolution = resolution,
            timestampLabel = nowLabel(),
            retryable = true
        )
    }

    private fun JSONArray?.toList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }

    fun nowLabel(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
