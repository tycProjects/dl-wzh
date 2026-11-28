package com.example.domain.model

enum class TaskExecutionState(val label: String) {
    QUEUED("Queued"),
    RUNNING("Running"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
}

data class JarvisTask(
    val id: String,
    val title: String,
    val description: String,
    val state: TaskExecutionState,
    val createdAtLabel: String,
)
