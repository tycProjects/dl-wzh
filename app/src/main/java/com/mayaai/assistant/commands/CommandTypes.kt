package com.mayaai.assistant.commands

enum class CommandType {
    OPEN_APP,
    CALL_CONTACT,
    SEND_MESSAGE,
    PLAY_YOUTUBE,
    CHAT,
    MEMORY,
    CAMERA,
    IMAGE_ANALYSIS,
    SETTINGS,
    SYSTEM_ACTION,
}

enum class SystemAction {
    STOP_CONVERSATION,
    WIFI_SETTINGS,
    BLUETOOTH_SETTINGS,
    LOCATION_SETTINGS,
    SOUND_SETTINGS,
    DISPLAY_SETTINGS,
}

enum class MessageApp { WHATSAPP, SMS }

enum class MemoryOp { REMEMBER, OPEN_MEMORY, OPEN_HISTORY }

/**
 * Result of parsing one utterance.
 * [raw] is the utterance with the wake word ("MAYA AI") removed, original capitalisation kept.
 * [target] is the app name, contact name, YouTube query or fact to remember, depending on [type].
 * [body] is the message text for SEND_MESSAGE.
 */
data class ParsedCommand(
    val type: CommandType,
    val raw: String,
    val target: String? = null,
    val body: String? = null,
    val systemAction: SystemAction? = null,
    val messageApp: MessageApp? = null,
    val memoryOp: MemoryOp? = null,
)
