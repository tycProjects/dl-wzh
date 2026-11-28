package com.example.ui.screens.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.CommandHistoryEvent
import com.example.domain.model.EventCategory
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.LocalJarvisColors

@Composable
fun HistoryScreen(
    uiState: HistoryUiState,
    onSelectCategory: (EventCategory?) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("history_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassHudCard(
            title = "AUDIT & COMMAND HISTORY",
            trailingHeader = {
                Text(
                    text = "${uiState.events.size} EVENTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = jarvisColors.electricAccent,
                )
                IconButton(
                    onClick = onClearHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("history_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Clear history",
                        tint = jarvisColors.textSecondary,
                    )
                }
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = uiState.selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = jarvisColors.electricAccent.copy(alpha = 0.2f),
                        selectedLabelColor = jarvisColors.electricAccent,
                    ),
                )
                EventCategory.entries.forEach { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = jarvisColors.electricAccent.copy(alpha = 0.2f),
                            selectedLabelColor = jarvisColors.electricAccent,
                        ),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items = uiState.events, key = { it.id }) { event ->
                HistoryEventCard(event = event)
            }
            item(key = "history_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HistoryEventCard(event: CommandHistoryEvent) {
    val jarvisColors = LocalJarvisColors.current
    val categoryColor = when (event.category) {
        EventCategory.CORE -> jarvisColors.electricAccent
        EventCategory.TASKS -> jarvisColors.onlineGreen
        EventCategory.SYSTEM -> jarvisColors.secondaryGlow
        EventCategory.EMERGENCY -> jarvisColors.emergencyRed
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = jarvisColors.glassSurface,
        border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = event.category.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = categoryColor,
                )
                Text(
                    text = event.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = jarvisColors.textSecondary,
                )
            }
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleMedium,
                color = jarvisColors.textPrimary,
            )
            Text(
                text = event.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = jarvisColors.textSecondary,
            )
        }
    }
}
