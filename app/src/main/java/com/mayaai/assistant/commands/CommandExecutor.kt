package com.mayaai.assistant.commands

import android.Manifest
import com.mayaai.assistant.actions.AppLauncher
import com.mayaai.assistant.actions.SystemActions
import com.mayaai.assistant.calling.CallManager
import com.mayaai.assistant.calling.CallMode
import com.mayaai.assistant.contacts.ContactMatch
import com.mayaai.assistant.contacts.ContactsRepository
import com.mayaai.assistant.memory.MemoryRepository
import com.mayaai.assistant.messaging.WhatsAppMessenger
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.toMayaError
import com.mayaai.assistant.settings.AppSettings
import com.mayaai.assistant.utils.PermissionChecker
import com.mayaai.assistant.youtube.YouTubeLauncher
import com.mayaai.assistant.youtube.YouTubeTarget
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Validates and executes parsed commands via official Android intents. Sensitive actions (calls, messages) are
 * never run directly: [execute] returns [CommandOutcome.Confirm] and only [perform] (after the user said yes) acts.
 */
@Singleton
class CommandExecutor @Inject constructor(
    private val appLauncher: AppLauncher,
    private val contacts: ContactsRepository,
    private val callManager: CallManager,
    private val messenger: WhatsAppMessenger,
    private val youtube: YouTubeLauncher,
    private val systemActions: SystemActions,
    private val memory: MemoryRepository,
    private val permissions: PermissionChecker,
    private val settings: AppSettings,
) {

    suspend fun execute(cmd: ParsedCommand): CommandOutcome = when (cmd.type) {
        CommandType.CHAT -> CommandOutcome.Done("")
        CommandType.OPEN_APP -> openApp(cmd.target)
        CommandType.CALL_CONTACT, CommandType.SEND_MESSAGE -> resolveContact(cmd)
        CommandType.PLAY_YOUTUBE -> playYoutube(cmd.target)
        CommandType.MEMORY -> memoryCommand(cmd)
        CommandType.CAMERA ->
            CommandOutcome.Navigate(NavTarget.CAMERA, "Camera Vision khol raha hoon. Photo lene ke liye capture dabaiye.")
        CommandType.IMAGE_ANALYSIS ->
            CommandOutcome.Navigate(NavTarget.PHOTO, "Photo Analysis khol raha hoon. Gallery se photo chuniye.")
        CommandType.SETTINGS -> CommandOutcome.Navigate(NavTarget.SETTINGS, "Settings khol raha hoon.")
        CommandType.SYSTEM_ACTION -> systemAction(cmd.systemAction)
    }

    /** Runs a confirmed [PendingAction]. [choice] is the index picked for [PendingAction.ChooseContact]. */
    suspend fun perform(action: PendingAction, choice: Int? = null): CommandOutcome = when (action) {
        is PendingAction.ConfirmCall -> callManager.placeCall(action.contact.number).fold(
            onSuccess = { mode ->
                CommandOutcome.Done(
                    when (mode) {
                        CallMode.DIRECT_CALL -> "${action.contact.name} ko call laga raha hoon."
                        CallMode.DIALER_OPENED ->
                            "Dialer khol diya hai. ${action.contact.name} ko call karne ke liye call button dabaiye."
                    },
                )
            },
            onFailure = { CommandOutcome.Failed(it.toMayaError()) },
        )
        is PendingAction.ConfirmMessage -> {
            val result = if (action.app == MessageApp.SMS) {
                messenger.openSms(action.contact.number, action.message)
            } else {
                messenger.openChat(action.contact.number, action.message)
            }
            val appName = if (action.app == MessageApp.SMS) "SMS app" else "WhatsApp"
            result.fold(
                onSuccess = {
                    CommandOutcome.Done(
                        "$appName khol diya hai. ${action.contact.name} ke liye message taiyar hai, " +
                            "bhejne ke liye aapko Send dabana hoga.",
                    )
                },
                onFailure = { CommandOutcome.Failed(it.toMayaError()) },
            )
        }
        is PendingAction.ChooseContact -> {
            val picked = choice?.let { action.options.getOrNull(it) }
            if (picked == null) CommandOutcome.Done("Theek hai, cancel kar diya.") else confirmationFor(action.original, picked)
        }
    }

    private fun confirmationFor(cmd: ParsedCommand, contact: ContactMatch): CommandOutcome =
        if (cmd.type == CommandType.CALL_CONTACT) {
            CommandOutcome.Confirm(PendingAction.ConfirmCall(contact))
        } else {
            CommandOutcome.Confirm(PendingAction.ConfirmMessage(contact, cmd.body, cmd.messageApp ?: MessageApp.WHATSAPP))
        }

    private fun openApp(target: String?): CommandOutcome {
        if (target.isNullOrBlank()) return CommandOutcome.Done("Sir, kaunsa app kholna hai?")
        return when (val r = appLauncher.open(target)) {
            is AppLauncher.Result.Launched -> CommandOutcome.Done("${r.label} khol diya.")
            AppLauncher.Result.NotFound -> CommandOutcome.Failed(MayaError.AppMissing(target))
        }
    }

    private suspend fun resolveContact(cmd: ParsedCommand): CommandOutcome {
        val name = cmd.target?.takeIf { it.isNotBlank() }
            ?: return CommandOutcome.Done("Sir, kis contact ko bolna hai?")
        if (!permissions.hasContacts()) {
            return CommandOutcome.NeedsPermission(
                Manifest.permission.READ_CONTACTS,
                "Contact dhoondhne ke liye contacts permission chahiye. Kripya allow kijiye.",
            )
        }
        val matches = try {
            contacts.search(name)
        } catch (e: SecurityException) {
            return CommandOutcome.Failed(MayaError.ContactsPermission())
        }
        return when {
            matches.isEmpty() -> CommandOutcome.Done("Sir, $name naam ka contact nahi mila.")
            matches.size == 1 -> confirmationFor(cmd, matches.first())
            else -> CommandOutcome.Confirm(PendingAction.ChooseContact(matches.take(6), cmd))
        }
    }

    private fun playYoutube(query: String?): CommandOutcome {
        if (query.isNullOrBlank()) return openApp("YouTube")
        return youtube.search(query).fold(
            onSuccess = { target ->
                CommandOutcome.Done(
                    when (target) {
                        YouTubeTarget.APP ->
                            "YouTube par \"$query\" ke search results khol diye. Video aapko khud chunna hoga."
                        YouTubeTarget.BROWSER ->
                            "YouTube app nahi mila, browser mein \"$query\" ke search results khol diye."
                    },
                )
            },
            onFailure = { CommandOutcome.Failed(it.toMayaError()) },
        )
    }

    private suspend fun memoryCommand(cmd: ParsedCommand): CommandOutcome = when (cmd.memoryOp) {
        MemoryOp.OPEN_MEMORY -> CommandOutcome.Navigate(NavTarget.MEMORY, "Memory Management khol raha hoon.")
        MemoryOp.OPEN_HISTORY -> CommandOutcome.Navigate(NavTarget.HISTORY, "Conversation History khol raha hoon.")
        MemoryOp.REMEMBER, null -> remember(cmd.target)
    }

    private suspend fun remember(fact: String?): CommandOutcome {
        if (fact.isNullOrBlank()) return CommandOutcome.Done("Sir, kya yaad rakhna hai?")
        if (!settings.value.memoryEnabled) {
            return CommandOutcome.Done("Memory band hai, isliye main ye save nahi kar sakti. Settings mein memory on kijiye.")
        }
        val error = memory.addFact(fact)
        return if (error != null) CommandOutcome.Failed(error) else CommandOutcome.Done("Theek hai, maine ye yaad rakh liya: $fact")
    }

    private fun systemAction(action: SystemAction?): CommandOutcome {
        if (action == SystemAction.STOP_CONVERSATION) {
            return CommandOutcome.StopConversation("Theek hai, main ruk gayi. Dobara baat karne ke liye mic dabaiye.")
        }
        val label = action?.let { systemActions.open(it) }
        return if (label != null) {
            CommandOutcome.Done("$label settings khol di hain. Badlav aapko khud karna hoga.")
        } else {
            CommandOutcome.Failed(MayaError.Unknown("this system action is not supported"))
        }
    }
}
