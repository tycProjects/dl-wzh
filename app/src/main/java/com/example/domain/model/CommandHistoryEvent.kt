package com.example.domain.model

enum class EventCategory(val label: String) {
    CORE("Core"),
    TASKS("Tasks"),
    SYSTEM("System"),
    EMERGENCY("Emergency"),
}

data class CommandHistoryEvent(
    val id: String,
    val timestampLabel: String,
    val category: EventCategory,
    val title: String,
    val detail: String,
)
