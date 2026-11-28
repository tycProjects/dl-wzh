package com.example.domain.model

enum class ChatSender {
    USER,
    JARVIS,
    SYSTEM,
}

data class ChatMessage(
    val id: String,
    val sender: ChatSender,
    val text: String,
    val timestampLabel: String,
    val isError: Boolean = false,
)
