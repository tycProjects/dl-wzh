package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ApiConfigRepository
import com.example.data.AppLauncherRepository
import com.example.data.DeviceTelemetryRepository
import com.example.data.ElevenLabsService
import com.example.data.GeminiService
import com.example.data.JarvisContainer
import com.example.data.JarvisSessionStore
import com.example.data.SettingsRepository
import com.example.domain.model.ApiConfig
import com.example.domain.model.AppShortcutItem
import com.example.domain.model.BatteryStatus
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionTransport
import com.example.domain.model.DeviceTelemetry
import com.example.domain.model.ElevenLabsVoiceOption
import com.example.domain.model.JarvisSettings
import com.example.domain.model.MemoryStatus
import com.example.domain.model.NetworkStatus
import com.example.domain.model.ShortcutIconType
import com.example.domain.model.StorageStatus
import com.example.ui.JarvisApp
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.LocalJarvisColors
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class JarvisCommandCenterRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createTestContainer(): JarvisContainer {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fakeSettingsRepo = object : SettingsRepository {
            private val state = MutableStateFlow(JarvisSettings(hudAnimationsEnabled = false))
            override val settingsFlow: Flow<JarvisSettings> = state
            override suspend fun setDarkThemeEnabled(enabled: Boolean) {
                state.value = state.value.copy(darkThemeEnabled = enabled)
            }
            override suspend fun setVoiceFeedbackEnabled(enabled: Boolean) {
                state.value = state.value.copy(voiceFeedbackEnabled = enabled)
            }
            override suspend fun setHudAnimationsEnabled(enabled: Boolean) {
                state.value = state.value.copy(hudAnimationsEnabled = enabled)
            }
            override suspend fun setConfirmBeforeActions(enabled: Boolean) {
                state.value = state.value.copy(confirmBeforeActions = enabled)
            }
        }
        val testTelemetry = DeviceTelemetry(
            network = NetworkStatus(isOnline = true, transport = ConnectionTransport.WIFI),
            battery = BatteryStatus(levelPercent = 82, isCharging = false),
            memory = MemoryStatus(usedMb = 2048, totalMb = 8192, usedPercent = 25),
            storage = StorageStatus(usedGb = 32.0f, totalGb = 128.0f, usedPercent = 25),
            uptimeFormatted = "1h 15m",
            deviceModel = "Test Pixel",
            androidVersion = "Android 16",
        )
        val telemetryRepo = object : DeviceTelemetryRepository {
            override fun observeTelemetry(): Flow<DeviceTelemetry> = flowOf(testTelemetry)
            override fun readSnapshot(): DeviceTelemetry = testTelemetry
        }
        val appLauncherRepo = object : AppLauncherRepository {
            override fun getShortcuts(): List<AppShortcutItem> = listOf(
                AppShortcutItem("browser", "Browser", ShortcutIconType.BROWSER, Intent(), true),
                AppShortcutItem("settings", "Device OS", ShortcutIconType.SETTINGS, Intent(), true),
            )
            override fun launchShortcut(shortcut: AppShortcutItem): Boolean = true
        }
        val fakeApiConfigRepo = object : ApiConfigRepository {
            private val state = MutableStateFlow(ApiConfig())
            override val apiConfigFlow: Flow<ApiConfig> = state
            override suspend fun saveGeminiConfig(apiKey: String, model: String) {
                state.value = state.value.copy(geminiApiKey = apiKey, geminiModel = model)
            }
            override suspend fun clearGeminiKey() {
                state.value = state.value.copy(geminiApiKey = "")
            }
            override suspend fun saveElevenLabsConfig(apiKey: String, voiceId: String) {
                state.value = state.value.copy(elevenLabsApiKey = apiKey, elevenLabsVoiceId = voiceId)
            }
            override suspend fun clearElevenLabsKey() {
                state.value = state.value.copy(elevenLabsApiKey = "")
            }
        }
        val fakeGeminiService = object : GeminiService {
            override suspend fun testConnection(apiKey: String, model: String): Result<String> =
                Result.success("Connected to $model")
            override suspend fun generateReply(
                apiKey: String,
                model: String,
                history: List<ChatMessage>,
                prompt: String,
            ): Result<String> = Result.success("Gemini reply for: $prompt")
        }
        val fakeElevenLabsService = object : ElevenLabsService {
            override suspend fun testConnection(apiKey: String): Result<List<ElevenLabsVoiceOption>> =
                Result.success(ApiConfig.ELEVENLABS_PRESET_VOICES)
            override suspend fun speakText(apiKey: String, voiceId: String, text: String): Result<Unit> =
                Result.success(Unit)
            override fun stopPlayback() {}
        }
        return JarvisContainer(
            context = context,
            telemetryRepository = telemetryRepo,
            appLauncherRepository = appLauncherRepo,
            settingsRepository = fakeSettingsRepo,
            apiConfigRepository = fakeApiConfigRepo,
            geminiService = fakeGeminiService,
            elevenLabsService = fakeElevenLabsService,
            sessionStore = JarvisSessionStore(),
        )
    }

    @Test
    fun `bottom navigation renders and switches across all five screens`() {
        val container = createTestContainer()
        composeTestRule.setContent {
            JarvisApp(container = container)
        }
        composeTestRule.waitForIdle()

        // Home is initial screen
        composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("jarvis_header_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("online_status_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_core_orb").assertIsDisplayed()

        // Chat
        composeTestRule.onNodeWithTag("nav_chat").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_screen").assertIsDisplayed()

        // Agent
        composeTestRule.onNodeWithTag("nav_agent").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agent_screen").assertIsDisplayed()

        // History
        composeTestRule.onNodeWithTag("nav_history").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_screen").assertIsDisplayed()

        // Settings
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        // Back to Home
        composeTestRule.onNodeWithTag("nav_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
    }

    @Test
    fun `home status chips and emergency stop update AI core state`() {
        val container = createTestContainer()
        composeTestRule.setContent {
            JarvisApp(container = container)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("status_chip_thinking"))
        composeTestRule.onNodeWithTag("status_chip_thinking").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("ai_core_orb"))
        composeTestRule.onNodeWithTag("ai_core_orb_status_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("THINKING")

        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("emergency_stop_button"))
        composeTestRule.onNodeWithTag("emergency_stop_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("status_chip_stopped"))
        composeTestRule.onNodeWithTag("status_chip_stopped").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("resume_system_button"))
        composeTestRule.onNodeWithTag("resume_system_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("resume_system_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("emergency_stop_button").assertIsDisplayed()
    }

    @Test
    fun `agent task creation syncs with home active tasks card and chat logs commands`() {
        val container = createTestContainer()
        composeTestRule.setContent {
            JarvisApp(container = container)
        }
        composeTestRule.waitForIdle()

        // Create a task in Agent
        composeTestRule.onNodeWithTag("nav_agent").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agent_task_title_input").performTextInput("Run Sensor Audit")
        composeTestRule.onNodeWithTag("agent_create_task_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Run Sensor Audit").assertIsDisplayed()

        // Verify Home shows it
        composeTestRule.onNodeWithTag("nav_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasText("Run Sensor Audit"))
        composeTestRule.onNodeWithText("Run Sensor Audit").assertIsDisplayed()

        // Send message in Chat
        composeTestRule.onNodeWithTag("nav_chat").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_input_field").performTextInput("System check")
        composeTestRule.onNodeWithTag("chat_send_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("System check").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h800dp")
    fun `expanded tablet layout uses navigation rail instead of bottom bar`() {
        val container = createTestContainer()
        composeTestRule.setContent {
            JarvisApp(container = container)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("navigation_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
    }

    @Test
    fun `dark and light themes provide distinct JarvisExtendedColors`() {
        var darkFlag = false
        var lightFlag = true
        composeTestRule.setContent {
            JarvisTheme(darkTheme = true) {
                darkFlag = LocalJarvisColors.current.isDark
            }
            JarvisTheme(darkTheme = false) {
                lightFlag = LocalJarvisColors.current.isDark
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(darkFlag)
        assertFalse(lightFlag)
    }

    @Test
    fun `settings configures gemini and elevenlabs keys and enables live chat reply`() {
        val container = createTestContainer()
        composeTestRule.setContent {
            JarvisApp(container = container)
        }
        composeTestRule.waitForIdle()

        // Navigate to Settings and configure Gemini + ElevenLabs keys
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gemini_api_config_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gemini_api_key_input").performTextInput("test-gemini-key")
        composeTestRule.onNodeWithTag("save_gemini_key_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("elevenlabs_api_key_input").performTextInput("test-eleven-key")
        composeTestRule.onNodeWithTag("save_elevenlabs_key_button").performClick()
        composeTestRule.waitForIdle()

        // Navigate to Chat and verify Gemini response runs
        composeTestRule.onNodeWithTag("nav_chat").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_input_field").performTextInput("Status report")
        composeTestRule.onNodeWithTag("chat_send_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Gemini reply for: Status report").assertIsDisplayed()
    }
}
