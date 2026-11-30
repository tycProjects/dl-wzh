package com.example.ui.inspector

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.model.AspectRatioPreset
import com.example.model.CanvasBackgroundMode
import com.example.model.VideoProject
import com.example.ui.theme.NeonEmerald
import com.example.viewmodel.AppSettingsState

@Composable
fun EditorSettingSection(
    project: VideoProject,
    settings: AppSettingsState,
    onUpdateTitle: (String) -> Unit,
    onUpdateAspectRatio: (AspectRatioPreset) -> Unit,
    onUpdateCanvasBackground: (CanvasBackgroundMode, Long, Long) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleAutoSave: () -> Unit,
    onToggleWatermark: () -> Unit,
    onToggleNotifications: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var titleText by remember(project.id, project.title) { mutableStateOf(project.title) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = titleText,
            onValueChange = {
                titleText = it
                onUpdateTitle(it)
            },
            label = { Text("প্রজেক্টের নাম") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("ক্যানভাস রেশিও", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                FilterChip(
                    selected = project.aspectRatio == preset,
                    onClick = { onUpdateAspectRatio(preset) },
                    label = { Text("${preset.ratioLabel} • ${preset.labelBn}") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald.copy(alpha = 0.24f),
                        selectedLabelColor = NeonEmerald
                    )
                )
            }
        }

        Text("ক্যানভাস ব্যাকগ্রাউন্ড", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CanvasBackgroundMode.entries.forEach { mode ->
                FilterChip(
                    selected = project.canvasBgMode == mode,
                    onClick = { onUpdateCanvasBackground(mode, project.canvasBgColorArgb, project.canvasBgSecondaryArgb) },
                    label = { Text(mode.labelBn) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald.copy(alpha = 0.24f),
                        selectedLabelColor = NeonEmerald
                    )
                )
            }
        }
        if (project.canvasBgMode == CanvasBackgroundMode.SOLID || project.canvasBgMode == CanvasBackgroundMode.GRADIENT) {
            ColorSelectorRow(
                label = "ক্যানভাস রঙ ১",
                selectedArgb = project.canvasBgColorArgb,
                onColorSelected = { c1 -> onUpdateCanvasBackground(project.canvasBgMode, c1, project.canvasBgSecondaryArgb) }
            )
        }
        if (project.canvasBgMode == CanvasBackgroundMode.GRADIENT) {
            ColorSelectorRow(
                label = "ক্যানভাস রঙ ২",
                selectedArgb = project.canvasBgSecondaryArgb,
                onColorSelected = { c2 -> onUpdateCanvasBackground(project.canvasBgMode, project.canvasBgColorArgb, c2) }
            )
        }

        Surface(
            color = cs.background,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                SettingSwitchRow(
                    icon = Icons.Default.DarkMode,
                    title = "ডার্ক থিম",
                    checked = settings.isDarkTheme,
                    onToggle = onToggleTheme
                )
                SettingSwitchRow(
                    icon = Icons.Default.Language,
                    title = "বাংলা ভাষা",
                    checked = settings.isBanglaLanguage,
                    onToggle = onToggleLanguage
                )
                SettingSwitchRow(
                    icon = Icons.Default.Save,
                    title = "অটো সেভ",
                    checked = settings.autoSaveEnabled,
                    onToggle = onToggleAutoSave
                )
                SettingSwitchRow(
                    icon = Icons.Default.BrandingWatermark,
                    title = "ওয়াটারমার্ক",
                    checked = project.includeWatermark,
                    onToggle = onToggleWatermark
                )
                SettingSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = "নোটিফিকেশন",
                    checked = settings.notificationsEnabled,
                    onToggle = onToggleNotifications
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
