package com.example.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.ui.screens.agent.AgentViewModel
import com.example.ui.screens.agent.AgentWorkspaceMode
import com.example.ui.screens.chat.ChatViewModel
import com.example.ui.screens.history.HistoryViewModel
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.settings.SettingsViewModel

class JarvisViewModelFactory(
    private val container: JarvisContainer,
    private val initialAgentMode: AgentWorkspaceMode = AgentWorkspaceMode.AGENT,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(
                telemetryRepository = container.telemetryRepository,
                appLauncherRepository = container.appLauncherRepository,
                settingsRepository = container.settingsRepository,
                apiConfigRepository = container.apiConfigRepository,
                geminiService = container.geminiService,
                elevenLabsService = container.elevenLabsService,
                sessionStore = container.sessionStore,
            ) as T

            modelClass.isAssignableFrom(ChatViewModel::class.java) -> ChatViewModel(
                sessionStore = container.sessionStore,
                apiConfigRepository = container.apiConfigRepository,
                settingsRepository = container.settingsRepository,
                geminiService = container.geminiService,
                elevenLabsService = container.elevenLabsService,
            ) as T

            modelClass.isAssignableFrom(AgentViewModel::class.java) -> AgentViewModel(
                sessionStore = container.sessionStore,
                initialMode = initialAgentMode,
            ) as T

            modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(
                sessionStore = container.sessionStore,
            ) as T

            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(
                settingsRepository = container.settingsRepository,
                apiConfigRepository = container.apiConfigRepository,
                geminiService = container.geminiService,
                elevenLabsService = container.elevenLabsService,
                telemetryRepository = container.telemetryRepository,
                sessionStore = container.sessionStore,
            ) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
