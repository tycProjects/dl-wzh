package com.example.domain.model

enum class AiCoreStatus(
    val label: String,
    val subtitle: String,
) {
    IDLE("IDLE", "Standby • Ready for command"),
    LISTENING("LISTENING", "Voice channel open"),
    THINKING("THINKING", "Analyzing command parameters"),
    EXECUTING("EXECUTING", "Running active routine"),
    STOPPED("STOPPED", "Halted via Emergency Stop"),
}
