package com.kiwii.browser.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "kiwii://newtab",
    val title: String = "New Tab",
    val isIncognito: Boolean = false,
    val isPinned: Boolean = false,
    val desktopMode: Boolean = false,
    val readerMode: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val blockedTrackersCount: Int = 0
)

@Serializable
data class BookmarkItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val folder: String = "Bookmarks",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class HistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Serializable
data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val url: String,
    val mimeType: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "Completed"
)

@Serializable
data class GoogleAccountProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val givenName: String? = null,
    val familyName: String? = null,
    val photoUrl: String? = null,
    val idTokenPreview: String? = null,
    val autoFillEnabled: Boolean = true,
    val syncThemeAndBookmarks: Boolean = true,
    val signedInAt: Long = System.currentTimeMillis()
)

@Serializable
data class AccountState(
    val activeAccountId: String? = null,
    val accounts: List<GoogleAccountProfile> = emptyList(),
    val quickGoogleLoginOnWebsites: Boolean = true,
    val passwordlessPasskeyPrompt: Boolean = true
) {
    val activeAccount: GoogleAccountProfile?
        get() = accounts.firstOrNull { it.id == activeAccountId } ?: accounts.firstOrNull()
}
