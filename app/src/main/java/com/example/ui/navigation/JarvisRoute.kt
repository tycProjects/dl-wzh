package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable
sealed interface JarvisRoute {
    @Serializable
    data object Home : JarvisRoute

    @Serializable
    data object Chat : JarvisRoute

    @Serializable
    data class Agent(val initialTab: String = TAB_AGENT) : JarvisRoute {
        companion object {
            const val TAB_AGENT = "agent"
            const val TAB_SCREEN_ASSISTANT = "screen_assistant"
        }
    }

    @Serializable
    data object History : JarvisRoute

    @Serializable
    data object Settings : JarvisRoute
}

enum class TopLevelDestination(
    val route: JarvisRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(
        route = JarvisRoute.Home,
        label = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home",
    ),
    CHAT(
        route = JarvisRoute.Chat,
        label = "Chat",
        selectedIcon = Icons.AutoMirrored.Filled.Chat,
        unselectedIcon = Icons.AutoMirrored.Outlined.Chat,
        testTag = "nav_chat",
    ),
    AGENT(
        route = JarvisRoute.Agent(),
        label = "Agent",
        selectedIcon = Icons.Filled.Memory,
        unselectedIcon = Icons.Outlined.Memory,
        testTag = "nav_agent",
    ),
    HISTORY(
        route = JarvisRoute.History,
        label = "History",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history",
    ),
    SETTINGS(
        route = JarvisRoute.Settings,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
}
