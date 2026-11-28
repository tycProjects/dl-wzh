package com.example.data

import com.example.domain.model.AiCoreStatus
import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatSender
import com.example.domain.model.CommandHistoryEvent
import com.example.domain.model.EventCategory
import com.example.domain.model.IntegrationConnector
import com.example.domain.model.JarvisTask
import com.example.domain.model.TaskExecutionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class JarvisSessionStore(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _aiCoreStatus = MutableStateFlow(AiCoreStatus.IDLE)
    val aiCoreStatus: StateFlow<AiCoreStatus> = _aiCoreStatus.asStateFlow()

    private val _tasks = MutableStateFlow<List<JarvisTask>>(emptyList())
    val tasks: StateFlow<List<JarvisTask>> = _tasks.asStateFlow()

    private val _historyEvents = MutableStateFlow(
        listOf(
            CommandHistoryEvent(
                id = "boot_init",
                timestampLabel = formatTime(timeProvider()),
                category = EventCategory.SYSTEM,
                title = "Command Center Initialized",
                detail = "Phase 1 Foundation UI & live Android telemetry online.",
            ),
        ),
    )
    val historyEvents: StateFlow<List<CommandHistoryEvent>> = _historyEvents.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "sys_welcome",
                sender = ChatSender.SYSTEM,
                text = "J.A.R.V.I.S. Command Terminal ready. Configure your Gemini API and ElevenLabs API keys in Settings to enable live AI reasoning and neural voice output.",
                timestampLabel = formatTime(timeProvider()),
            ),
        ),
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    // Honest Phase 1 integration inventory: zero fake connected services
    val plannedConnectors: List<IntegrationConnector> = listOf(
        IntegrationConnector(id = "calendar", name = "Calendar", capability = "Schedule & briefing access"),
        IntegrationConnector(id = "email", name = "Email", capability = "Inbox triage & drafts"),
        IntegrationConnector(id = "smarthome", name = "Device Controls", capability = "Automated Android routines"),
        IntegrationConnector(id = "cloud_ai", name = "Cloud AI Core", capability = "LLM reasoning & memory"),
    )

    fun setAiCoreStatus(status: AiCoreStatus, reason: String? = null) {
        val previous = _aiCoreStatus.value
        if (previous == status && reason == null) return
        _aiCoreStatus.value = status
        logEvent(
            category = EventCategory.CORE,
            title = "AI Core -> ${status.label}",
            detail = reason ?: status.subtitle,
        )
    }

    fun triggerEmergencyStop() {
        _aiCoreStatus.value = AiCoreStatus.STOPPED
        _tasks.update { list ->
            list.map { task ->
                if (task.state == TaskExecutionState.QUEUED || task.state == TaskExecutionState.RUNNING) {
                    task.copy(state = TaskExecutionState.CANCELLED)
                } else {
                    task
                }
            }
        }
        logEvent(
            category = EventCategory.EMERGENCY,
            title = "Emergency Stop Activated",
            detail = "All active routines halted and queued tasks cancelled.",
        )
    }

    fun resumeSystem() {
        _aiCoreStatus.value = AiCoreStatus.IDLE
        logEvent(
            category = EventCategory.CORE,
            title = "System Resumed",
            detail = "AI Core restored to IDLE standby.",
        )
    }

    fun addTask(title: String, description: String) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return
        val newTask = JarvisTask(
            id = UUID.randomUUID().toString(),
            title = trimmedTitle,
            description = description.trim().ifEmpty { "Local Phase 1 session task" },
            state = TaskExecutionState.QUEUED,
            createdAtLabel = formatTime(timeProvider()),
        )
        _tasks.update { listOf(newTask) + it }
        logEvent(
            category = EventCategory.TASKS,
            title = "Task Queued: $trimmedTitle",
            detail = newTask.description,
        )
    }

    fun advanceTaskState(taskId: String) {
        var updatedTitle = ""
        var nextStateLabel = ""
        _tasks.update { list ->
            list.map { task ->
                if (task.id != taskId) {
                    task
                } else {
                    val next = when (task.state) {
                        TaskExecutionState.QUEUED -> TaskExecutionState.RUNNING
                        TaskExecutionState.RUNNING -> TaskExecutionState.COMPLETED
                        TaskExecutionState.COMPLETED -> TaskExecutionState.COMPLETED
                        TaskExecutionState.CANCELLED -> TaskExecutionState.QUEUED
                    }
                    updatedTitle = task.title
                    nextStateLabel = next.label
                    task.copy(state = next)
                }
            }
        }
        if (updatedTitle.isNotEmpty()) {
            if (nextStateLabel == TaskExecutionState.RUNNING.label && _aiCoreStatus.value != AiCoreStatus.STOPPED) {
                _aiCoreStatus.value = AiCoreStatus.EXECUTING
            } else if (nextStateLabel == TaskExecutionState.COMPLETED.label &&
                _tasks.value.none { it.state == TaskExecutionState.RUNNING } &&
                _aiCoreStatus.value == AiCoreStatus.EXECUTING
            ) {
                _aiCoreStatus.value = AiCoreStatus.IDLE
            }
            logEvent(
                category = EventCategory.TASKS,
                title = "Task $nextStateLabel: $updatedTitle",
                detail = "Updated from Agent workspace.",
            )
        }
    }

    fun cancelTask(taskId: String) {
        var removedTitle = ""
        _tasks.update { list ->
            list.map { task ->
                if (task.id == taskId) {
                    removedTitle = task.title
                    task.copy(state = TaskExecutionState.CANCELLED)
                } else {
                    task
                }
            }
        }
        if (removedTitle.isNotEmpty()) {
            if (_tasks.value.none { it.state == TaskExecutionState.RUNNING } &&
                _aiCoreStatus.value == AiCoreStatus.EXECUTING
            ) {
                _aiCoreStatus.value = AiCoreStatus.IDLE
            }
            logEvent(
                category = EventCategory.TASKS,
                title = "Task Cancelled: $removedTitle",
                detail = "Cancelled by operator.",
            )
        }
    }

    fun appendUserMessage(text: String, source: String = "Terminal") {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val now = formatTime(timeProvider())
        _chatMessages.update { current ->
            current + ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = ChatSender.USER,
                text = clean,
                timestampLabel = now,
            )
        }
        logEvent(
            category = EventCategory.CORE,
            title = "$source Command Sent",
            detail = clean,
        )
    }

    fun appendJarvisMessage(text: String, isError: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val now = formatTime(timeProvider())
        _chatMessages.update { current ->
            current + ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = if (isError) ChatSender.SYSTEM else ChatSender.JARVIS,
                text = clean,
                timestampLabel = now,
                isError = isError,
            )
        }
        if (isError) {
            logEvent(
                category = EventCategory.SYSTEM,
                title = "AI Response Error",
                detail = clean,
            )
        }
    }

    fun submitCommandInput(text: String, source: String = "Terminal") {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val now = formatTime(timeProvider())

        _chatMessages.update { current ->
            current + ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = ChatSender.USER,
                text = clean,
                timestampLabel = now,
            ) + ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = ChatSender.SYSTEM,
                text = "Gemini API key is not configured yet. Open Settings -> API & Voice Configuration to add your Gemini API key.",
                timestampLabel = now,
            )
        }

        logEvent(
            category = EventCategory.CORE,
            title = "$source Command Logged",
            detail = clean,
        )
    }

    fun clearChat() {
        val now = formatTime(timeProvider())
        _chatMessages.value = listOf(
            ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = ChatSender.SYSTEM,
                text = "Terminal buffer cleared. Ready for Phase 1 command input.",
                timestampLabel = now,
            ),
        )
    }

    fun logEvent(category: EventCategory, title: String, detail: String) {
        val event = CommandHistoryEvent(
            id = UUID.randomUUID().toString(),
            timestampLabel = formatTime(timeProvider()),
            category = category,
            title = title,
            detail = detail,
        )
        _historyEvents.update { listOf(event) + it.take(99) }
    }

    fun clearHistory() {
        _historyEvents.value = listOf(
            CommandHistoryEvent(
                id = UUID.randomUUID().toString(),
                timestampLabel = formatTime(timeProvider()),
                category = EventCategory.SYSTEM,
                title = "Audit Log Cleared",
                detail = "Session event history reset by operator.",
            ),
        )
    }

    private fun formatTime(millis: Long): String = timeFormat.format(Date(millis))
}
