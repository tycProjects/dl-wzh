package com.example.ui.navigation

object Routes {
    const val FEED = "feed"
    const val DISCOVER = "discover"
    const val CREATE = "create"
    const val INBOX = "inbox"
    const val PROFILE = "profile"
    const val CHAT_THREAD = "chat_thread/{conversationId}"
    const val CREATOR_STUDIO = "creator_studio"
    const val WALLET = "wallet"
    const val LIVE_HUB = "live_hub"
    const val SETTINGS = "settings"
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val HELP_CENTER = "help_center"

    fun chatThread(conversationId: String): String = "chat_thread/$conversationId"
}
