package com.example.ui.screens.agent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JarvisSessionStore
import com.example.domain.model.AiCoreStatus
import com.example.domain.model.EventCategory
import com.example.domain.model.IntegrationConnector
import com.example.domain.model.JarvisTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class AgentWorkspaceMode(val label: String) {
    AGENT("Agent Tasks"),
    SCREEN_ASSISTANT("Screen Assistant"),
}

data class AgentUiState(
    val mode: AgentWorkspaceMode = AgentWorkspaceMode.AGENT,
    val aiStatus: AiCoreStatus = AiCoreStatus.IDLE,
    val tasks: List<JarvisTask> = emptyList(),
    val connectors: List<IntegrationConnector> = emptyList(),
    val newTaskTitle: String = "",
    val newTaskDescription: String = "",
)

class AgentViewModel(
    private val sessionStore: JarvisSessionStore,
    initialMode: AgentWorkspaceMode = AgentWorkspaceMode.AGENT,
) : ViewModel() {

    private val workspaceMode = MutableStateFlow(initialMode)
    private val newTaskTitle = MutableStateFlow("")
    private val newTaskDescription = MutableStateFlow("")

    val uiState: StateFlow<AgentUiState> = combine(
        workspaceMode,
        sessionStore.aiCoreStatus,
        sessionStore.tasks,
        newTaskTitle,
        newTaskDescription,
    ) { mode, status, tasks, title, desc ->
        AgentUiState(
            mode = mode,
            aiStatus = status,
            tasks = tasks,
            connectors = sessionStore.plannedConnectors,
            newTaskTitle = title,
            newTaskDescription = desc,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AgentUiState(
            mode = initialMode,
            aiStatus = sessionStore.aiCoreStatus.value,
            tasks = sessionStore.tasks.value,
            connectors = sessionStore.plannedConnectors,
        ),
    )

    fun selectMode(mode: AgentWorkspaceMode) {
        workspaceMode.value = mode
        sessionStore.logEvent(
            category = EventCategory.SYSTEM,
            title = "Workspace -> ${mode.label}",
            detail = "Switched Agent workspace view.",
        )
    }

    fun onNewTaskTitleChange(value: String) {
        newTaskTitle.value = value
    }

    fun onNewTaskDescriptionChange(value: String) {
        newTaskDescription.value = value
    }

    fun createTask() {
        val title = newTaskTitle.value.trim()
        if (title.isEmpty()) return
        sessionStore.addTask(title = title, description = newTaskDescription.value)
        newTaskTitle.value = ""
        newTaskDescription.value = ""
    }

    fun advanceTask(taskId: String) {
        sessionStore.advanceTaskState(taskId)
    }

    fun cancelTask(taskId: String) {
        sessionStore.cancelTask(taskId)
    }

    fun triggerEmergencyStop() {
        sessionStore.triggerEmergencyStop()
    }

    fun resumeSystem() {
        sessionStore.resumeSystem()
    }
}
