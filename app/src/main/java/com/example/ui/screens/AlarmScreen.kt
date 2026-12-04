package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.PrayerAlarmConfigEntity
import com.example.domain.model.AlarmSoundSource
import com.example.domain.model.PrayerType
import com.example.ui.components.AnimatedTimePickerDialog
import com.example.ui.localization.AppStrings
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.viewmodel.MainUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AlarmScreen(
    uiState: MainUiState,
    onSaveAlarm: (PrayerAlarmConfigEntity) -> Unit,
    onAddCustomAlarm: (label: String, hour: Int, minute: Int, snooze: Int, vibration: Boolean, volume: Int) -> Unit,
    onDeleteCustomAlarm: (String) -> Unit,
    onTogglePreview: (previewId: String, source: AlarmSoundSource, volume: Int) -> Unit,
    onTestAlarm: (PrayerAlarmConfigEntity) -> Unit,
    onRestoreUploadedAdhanForAll: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.forLanguage(uiState.preferences.language)

    var editingTimeForAlarm by remember { mutableStateOf<PrayerAlarmConfigEntity?>(null) }
    var showNewCustomAlarmDialog by remember { mutableStateOf(false) }
    var newCustomLabel by remember { mutableStateOf("Tahajjud Alarm") }
    var newCustomHour by remember { mutableIntStateOf(4) }
    var newCustomMinute by remember { mutableIntStateOf(15) }
    var showNewCustomTimePicker by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewCustomAlarmDialog = true },
                modifier = Modifier.testTag("add_custom_alarm_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Custom Alarm")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("alarm_screen_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(strings.azanAlarmsTitle, style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Default Uploaded Adhan Banner
            item {
                val isGlobalPreview = uiState.isPreviewPlaying && uiState.activePreviewId == "global_uploaded_azan"
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.defaultAzanBanner, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Bundled offline audio • Active default across all five daily prayers",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onTogglePreview("global_uploaded_azan", AlarmSoundSource.UPLOADED_ADHAN, 90) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preview_uploaded_azan_button")
                            ) {
                                Icon(if (isGlobalPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isGlobalPreview) strings.stopPreviewLabel else strings.previewSoundLabel)
                            }
                            if (uiState.alarms.any { it.isPrayerAlarm && it.soundSource != AlarmSoundSource.UPLOADED_ADHAN.name }) {
                                OutlinedButton(onClick = onRestoreUploadedAdhanForAll) {
                                    Text("Use for All 5")
                                }
                            }
                        }
                    }
                }
            }

            // Exact Alarm Warning Banner if permission is missing
            if (!uiState.exactAlarmPermitted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Exact Alarm Permission Needed", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "Exact timing cannot be guaranteed without 'Alarms & Reminders' permission or if battery optimization restricts background services.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    runCatching { context.startActivity(intent) }
                                }
                            ) {
                                Text("Grant Exact Alarm Permission")
                            }
                        }
                    }
                }
            }

            items(uiState.alarms, key = { it.prayerId }) { alarm ->
                PrayerAlarmCard(
                    alarm = alarm,
                    uiState = uiState,
                    strings = strings,
                    onSaveAlarm = onSaveAlarm,
                    onEditTime = { editingTimeForAlarm = alarm },
                    onTogglePreview = {
                        val src = runCatching { AlarmSoundSource.valueOf(alarm.soundSource) }
                            .getOrDefault(AlarmSoundSource.UPLOADED_ADHAN)
                        onTogglePreview("alarm_${alarm.prayerId}", src, alarm.volumePercent)
                    },
                    onTestAlarm = { onTestAlarm(alarm) },
                    onDeleteCustom = { onDeleteCustomAlarm(alarm.prayerId) }
                )
            }

            item { Spacer(modifier = Modifier.height(64.dp)) }
        }
    }

    editingTimeForAlarm?.let { target ->
        val src = runCatching { AlarmSoundSource.valueOf(target.soundSource) }.getOrDefault(AlarmSoundSource.UPLOADED_ADHAN)
        AnimatedTimePickerDialog(
            initialHour24 = target.customHour,
            initialMinute = target.customMinute,
            title = "Set ${target.label} Custom Time",
            isPreviewPlaying = uiState.isPreviewPlaying && uiState.activePreviewId == "picker_${target.prayerId}",
            onPreviewToggle = { onTogglePreview("picker_${target.prayerId}", src, target.volumePercent) },
            onDismiss = { editingTimeForAlarm = null },
            onSave = { h, m ->
                onSaveAlarm(
                    target.copy(
                        useAutoPrayerTime = false,
                        customHour = h,
                        customMinute = m
                    )
                )
                editingTimeForAlarm = null
            }
        )
    }

    if (showNewCustomAlarmDialog) {
        AlertDialog(
            onDismissRequest = { showNewCustomAlarmDialog = false },
            title = { Text("New Custom Azan Alarm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newCustomLabel,
                        onValueChange = { newCustomLabel = it },
                        label = { Text("Alarm Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { showNewCustomTimePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        val amPm = if (newCustomHour >= 12) "PM" else "AM"
                        val h12 = if (newCustomHour % 12 == 0) 12 else newCustomHour % 12
                        Text(String.format(Locale.US, "%02d:%02d %s", h12, newCustomMinute, amPm))
                    }
                    Text(
                        "Default sound: Uploaded Adhan Audio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddCustomAlarm(newCustomLabel, newCustomHour, newCustomMinute, 10, true, 90)
                    showNewCustomAlarmDialog = false
                }) {
                    Text("Save Alarm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCustomAlarmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewCustomTimePicker) {
        AnimatedTimePickerDialog(
            initialHour24 = newCustomHour,
            initialMinute = newCustomMinute,
            title = "Select Alarm Time",
            isPreviewPlaying = uiState.isPreviewPlaying && uiState.activePreviewId == "new_custom",
            onPreviewToggle = { onTogglePreview("new_custom", AlarmSoundSource.UPLOADED_ADHAN, 90) },
            onDismiss = { showNewCustomTimePicker = false },
            onSave = { h, m ->
                newCustomHour = h
                newCustomMinute = m
                showNewCustomTimePicker = false
            }
        )
    }
}

@Composable
private fun PrayerAlarmCard(
    alarm: PrayerAlarmConfigEntity,
    uiState: MainUiState,
    strings: com.example.ui.localization.LocalizedStrings,
    onSaveAlarm: (PrayerAlarmConfigEntity) -> Unit,
    onEditTime: () -> Unit,
    onTogglePreview: () -> Unit,
    onTestAlarm: () -> Unit,
    onDeleteCustom: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val prayerType = if (alarm.isPrayerAlarm) PrayerType.fromId(alarm.prayerId) else null
    val autoTime = prayerType?.let { uiState.dailyPrayerTimes?.entries?.get(it)?.formattedTime }
    val customTimeText = remember(alarm.customHour, alarm.customMinute) {
        val amPm = if (alarm.customHour >= 12) "PM" else "AM"
        val h12 = if (alarm.customHour % 12 == 0) 12 else alarm.customHour % 12
        String.format(Locale.US, "%02d:%02d %s", h12, alarm.customMinute, amPm)
    }
    val shownTime = if (alarm.isPrayerAlarm && alarm.useAutoPrayerTime) autoTime ?: customTimeText else customTimeText
    val soundSource = runCatching { AlarmSoundSource.valueOf(alarm.soundSource) }.getOrDefault(AlarmSoundSource.UPLOADED_ADHAN)
    val isPreviewing = uiState.isPreviewPlaying && uiState.activePreviewId == "alarm_${alarm.prayerId}"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (alarm.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline),
        modifier = Modifier.testTag("alarm_card_${alarm.prayerId}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).clickable { expanded = !expanded }) {
                    Text(
                        text = prayerType?.localizedName(uiState.preferences.language) ?: alarm.label,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "$shownTime • ${if (alarm.useAutoPrayerTime && alarm.isPrayerAlarm) "Auto Prayer Time" else "Custom Time"}",
                        fontFamily = JetBrainsMonoFont,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = soundSource.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Expand alarm settings"
                    )
                }
                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = { onSaveAlarm(alarm.copy(enabled = it)) },
                    modifier = Modifier.testTag("alarm_switch_${alarm.prayerId}")
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Time Mode (Auto vs Custom)
                    if (alarm.isPrayerAlarm) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = alarm.useAutoPrayerTime,
                                onClick = { onSaveAlarm(alarm.copy(useAutoPrayerTime = true)) },
                                label = { Text("Auto Prayer Time") }
                            )
                            FilterChip(
                                selected = !alarm.useAutoPrayerTime,
                                onClick = onEditTime,
                                label = { Text("Custom: $customTimeText") }
                            )
                        }
                    } else {
                        OutlinedButton(onClick = onEditTime, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Schedule, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Change Time ($customTimeText)")
                        }
                    }

                    // Sound Source Selection
                    Text("Alarm Sound", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = soundSource == AlarmSoundSource.UPLOADED_ADHAN,
                            onClick = { onSaveAlarm(alarm.copy(soundSource = AlarmSoundSource.UPLOADED_ADHAN.name)) },
                            label = { Text("Uploaded Adhan (Default)") }
                        )
                        FilterChip(
                            selected = soundSource == AlarmSoundSource.STANDARD_SYSTEM,
                            onClick = { onSaveAlarm(alarm.copy(soundSource = AlarmSoundSource.STANDARD_SYSTEM.name)) },
                            label = { Text("Standard Alarm") }
                        )
                    }

                    // Volume Slider
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Volume ${alarm.volumePercent}%", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(92.dp))
                        Slider(
                            value = alarm.volumePercent / 100f,
                            onValueChange = {
                                onSaveAlarm(alarm.copy(volumePercent = (it * 100).roundToInt().coerceIn(5, 100)))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Vibration & Repeat Daily
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Vibration, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Vibration", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = alarm.vibrationEnabled,
                            onCheckedChange = { onSaveAlarm(alarm.copy(vibrationEnabled = it)) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Repeat Daily", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = alarm.repeatDaily,
                            onCheckedChange = { onSaveAlarm(alarm.copy(repeatDaily = it)) }
                        )
                    }

                    // Reminder Before Prayer
                    Text("Pre-Prayer Reminder", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = alarm.reminderMinutesBefore == mins,
                                onClick = { onSaveAlarm(alarm.copy(reminderMinutesBefore = mins)) },
                                label = { Text(if (mins == 0) "Off" else "${mins}m") }
                            )
                        }
                    }

                    // Snooze Duration
                    Text("Snooze Duration", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 20, 30).forEach { mins ->
                            FilterChip(
                                selected = alarm.snoozeMinutes == mins,
                                onClick = { onSaveAlarm(alarm.copy(snoozeMinutes = mins)) },
                                label = { Text("${mins}m") }
                            )
                        }
                    }

                    // Preview & Test Alarm Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onTogglePreview, modifier = Modifier.weight(1f)) {
                            Icon(if (isPreviewing) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPreviewing) strings.stopPreviewLabel else "Preview")
                        }
                        Button(
                            onClick = onTestAlarm,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_alarm_${alarm.prayerId}")
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.testAlarmLabel)
                        }
                    }

                    if (!alarm.isPrayerAlarm) {
                        TextButton(
                            onClick = onDeleteCustom,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete Custom Alarm", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
