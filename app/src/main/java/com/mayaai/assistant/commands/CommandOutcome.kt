package com.mayaai.assistant.commands

import com.mayaai.assistant.contacts.ContactMatch
import com.mayaai.assistant.network.MayaError

/** Screens a voice command may open. */
enum class NavTarget { CAMERA, PHOTO, SETTINGS, MEMORY, HISTORY }

/** Sensitive actions that need an explicit yes before anything leaves the app. */
sealed interface PendingAction {
    val prompt: String

    data class ConfirmCall(val contact: ContactMatch) : PendingAction {
        override val prompt: String get() = "${contact.name} ko call karna hai? Haan ya na bolein."
    }

    /** Prepares a message in WhatsApp or the SMS app. The user still has to press Send. */
    data class ConfirmMessage(val contact: ContactMatch, val message: String?, val app: MessageApp) : PendingAction {
        private val appName get() = if (app == MessageApp.SMS) "SMS" else "WhatsApp"
        override val prompt: String
            get() = if (message.isNullOrBlank()) {
                "${contact.name} ka $appName chat kholun? Haan ya na bolein."
            } else {
                "${contact.name} ko $appName par ye message taiyar karun: \"$message\"? Haan ya na bolein."
            }
    }

    data class ChooseContact(val options: List<ContactMatch>, val original: ParsedCommand) : PendingAction {
        override val prompt: String
            get() = "Kai contacts mile: " + options.take(4).joinToString(", ") { it.name } +
                ". Screen par se sahi contact chuniye."
    }
}

sealed interface CommandOutcome {
    /** Action finished (or was prepared); [spoken] is what MAYA AI says. */
    data class Done(val spoken: String) : CommandOutcome
    data class Navigate(val target: NavTarget, val spoken: String) : CommandOutcome
    data class Confirm(val action: PendingAction) : CommandOutcome
    data class NeedsPermission(val permission: String, val spoken: String) : CommandOutcome
    /** The user asked MAYA AI to stop ("band karo", "stop"); [spoken] is the farewell, then the loop ends. */
    data class StopConversation(val spoken: String) : CommandOutcome
    data class Failed(val error: MayaError) : CommandOutcome
}
