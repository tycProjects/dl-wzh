package com.example.ytlist.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

enum class Tab(val label: String, val icon: ImageVector) {
    Trends("Тренды", Icons.Filled.TrendingUp),
    Saved("Позже", Icons.Filled.Bookmark),
    Stats("Статистика", Icons.Filled.BarChart),
}

@Composable
fun AppRoot() {
    var current by rememberSaveable { mutableStateOf(Tab.Trends) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == current,
                        onClick = { current = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = current,
            modifier = Modifier.padding(padding),
            label = "tabs",
        ) { tab ->
            when (tab) {
                Tab.Trends -> TrendsScreen()
                Tab.Saved -> SavedScreen()
                Tab.Stats -> StatsScreen()
            }
        }
    }
}
