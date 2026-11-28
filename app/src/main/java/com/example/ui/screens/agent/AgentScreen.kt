package com.example.ui.screens.agent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.JarvisTask
import com.example.domain.model.TaskExecutionState
import com.example.ui.components.EmergencyStopBar
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.LocalJarvisColors

@Composable
fun AgentScreen(
    uiState: AgentUiState,
    onSelectMode: (AgentWorkspaceMode) -> Unit,
    onNewTaskTitleChange: (String) -> Unit,
    onNewTaskDescriptionChange: (String) -> Unit,
    onCreateTask: () -> Unit,
    onAdvanceTask: (String) -> Unit,
    onCancelTask: (String) -> Unit,
    onEmergencyStop: () -> Unit,
    onResumeSystem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("agent_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "agent_header") {
            GlassHudCard(
                title = "AGENT WORKSPACE",
                trailingHeader = {
                    Text(
                        text = uiState.aiStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = jarvisColors.electricAccent,
                    )
                },
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AgentWorkspaceMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = uiState.mode == mode,
                            onClick = { onSelectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = AgentWorkspaceMode.entries.size,
                            ),
                            modifier = Modifier.testTag("agent_mode_${mode.name.lowercase()}"),
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }

        if (uiState.mode == AgentWorkspaceMode.SCREEN_ASSISTANT) {
            item(key = "screen_assistant_panel") {
                GlassHudCard(
                    title = "SCREEN ASSISTANT",
                    trailingHeader = {
                        Text(
                            text = "PHASE 2 MODULE",
                            style = MaterialTheme.typography.labelSmall,
                            color = jarvisColors.orbitalAmber,
                        )
                    },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CenterFocusStrong,
                                contentDescription = null,
                                tint = jarvisColors.electricAccent,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "Screen Context & Vision Pipeline",
                                style = MaterialTheme.typography.titleMedium,
                                color = jarvisColors.textPrimary,
                            )
                        }
                        Text(
                            text = "Screen Assistant is staged in the Phase 1 foundation. No background screen capture or accessibility permissions are requested until Phase 2 vision integration.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = jarvisColors.textSecondary,
                        )
                    }
                }
            }
        } else {
            item(key = "create_task_card") {
                GlassHudCard(title = "QUEUE LOCAL SESSION TASK") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = uiState.newTaskTitle,
                            onValueChange = onNewTaskTitleChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("agent_task_title_input"),
                            label = { Text("Task title") },
                            placeholder = { Text("e.g., Inspect network telemetry") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = jarvisColors.electricAccent,
                                unfocusedBorderColor = jarvisColors.glassBorder,
                            ),
                        )
                        OutlinedTextField(
                            value = uiState.newTaskDescription,
                            onValueChange = onNewTaskDescriptionChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("agent_task_desc_input"),
                            label = { Text("Notes (optional)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = jarvisColors.electricAccent,
                                unfocusedBorderColor = jarvisColors.glassBorder,
                            ),
                        )
                        Button(
                            onClick = onCreateTask,
                            enabled = uiState.newTaskTitle.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("agent_create_task_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = jarvisColors.electricAccent,
                                contentColor = jarvisColors.backgroundStart,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddTask,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Queue Task", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (uiState.tasks.isEmpty()) {
                item(key = "empty_tasks") {
                    GlassHudCard(title = "SESSION TASK QUEUE") {
                        Text(
                            text = "No tasks queued in this session yet. Add a task above to test Home dashboard sync and lifecycle controls.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = jarvisColors.textSecondary,
                        )
                    }
                }
            } else {
                items(items = uiState.tasks, key = { it.id }) { task ->
                    AgentTaskRow(
                        task = task,
                        onAdvance = { onAdvanceTask(task.id) },
                        onCancel = { onCancelTask(task.id) },
                    )
                }
            }
        }

        item(key = "agent_emergency_stop") {
            EmergencyStopBar(
                status = uiState.aiStatus,
                onEmergencyStop = onEmergencyStop,
                onResumeSystem = onResumeSystem,
            )
        }

        item(key = "agent_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AgentTaskRow(
    task: JarvisTask,
    onAdvance: () -> Unit,
    onCancel: () -> Unit,
) {
    val jarvisColors = LocalJarvisColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agent_task_item_${task.id}"),
        shape = RoundedCornerShape(16.dp),
        color = jarvisColors.glassSurfaceElevated,
        border = BorderStroke(1.dp, jarvisColors.glassBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = jarvisColors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = task.state.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = when (task.state) {
                        TaskExecutionState.RUNNING -> jarvisColors.onlineGreen
                        TaskExecutionState.QUEUED -> jarvisColors.electricAccent
                        TaskExecutionState.COMPLETED -> jarvisColors.textSecondary
                        TaskExecutionState.CANCELLED -> jarvisColors.emergencyRed
                    },
                )
            }
            Text(
                text = "${task.createdAtLabel} • ${task.description}",
                style = MaterialTheme.typography.bodySmall,
                color = jarvisColors.textSecondary,
            )
            if (task.state != TaskExecutionState.COMPLETED) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onAdvance,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, jarvisColors.electricAccent),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when (task.state) {
                                TaskExecutionState.QUEUED -> "Run"
                                TaskExecutionState.RUNNING -> "Complete"
                                TaskExecutionState.CANCELLED -> "Requeue"
                                TaskExecutionState.COMPLETED -> "Done"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (task.state != TaskExecutionState.CANCELLED) {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, jarvisColors.emergencyRed.copy(alpha = 0.7f)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cancel,
                                contentDescription = null,
                                tint = jarvisColors.emergencyRed,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelMedium,
                                color = jarvisColors.emergencyRed,
                            )
                        }
                    }
                }
            }
        }
    }
}
