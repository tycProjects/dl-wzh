package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AccentColorOption
import com.example.domain.model.AlarmSoundSource
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeStyle
import com.example.domain.model.AsrMethod
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityLocation
import com.example.domain.model.HighLatitudeMethod
import com.example.domain.model.PrayerAdjustment
import com.example.domain.model.ThemeMode
import com.example.ui.localization.AppStrings
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    uiState: MainUiState,
    openNotificationsInitially: Boolean = false,
    onUpdateThemeStyle: (AppThemeStyle) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onUpdateAccentColor: (AccentColorOption) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateLocation: (CityLocation) -> Unit,
    onUpdateCalcMethod: (CalculationMethod) -> Unit,
    onUpdateAsrMethod: (AsrMethod) -> Unit,
    onUpdateHighLatMethod: (HighLatitudeMethod) -> Unit,
    onUpdateHijriOffset: (Int) -> Unit,
    onUpdateFajrAdjustment: (Int) -> Unit,
    onUpdateNotifyPref: (prePrayer: Boolean?, azan: Boolean?, hadith: Boolean?, dua: Boolean?, custom: Boolean?) -> Unit,
    onUpdateReduceMotion: (Boolean) -> Unit,
    onUpdatePrivateMode: (Boolean) -> Unit,
    onTogglePreviewUploadedAdhan: () -> Unit,
    onRestoreUploadedAdhanForAll: () -> Unit,
    onMarkNotificationsRead: () -> Unit,
    onClearNotifications: () -> Unit,
    onExportBackupJson: suspend () -> String,
    onRestoreBackupJson: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = uiState.preferences
    val strings = AppStrings.forLanguage(prefs.language)

    var showCityPicker by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember(openNotificationsInitially) { mutableStateOf(openNotificationsInitially) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showHireMeDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportBackupJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let(onRestoreBackupJson)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium)
        }

        // Uploaded Adhan Sound Information Card
        item {
            val isPreview = uiState.isPreviewPlaying && uiState.activePreviewId == "settings_uploaded_azan"
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.defaultAzanBanner, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Source: Bundled Offline Resource (res/raw/uploaded_azan.mp3). Used automatically for all five prayer alarms unless changed per prayer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onTogglePreviewUploadedAdhan, modifier = Modifier.weight(1f)) {
                            Icon(if (isPreview) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPreview) strings.stopPreviewLabel else strings.previewSoundLabel)
                        }
                        OutlinedButton(onClick = onRestoreUploadedAdhanForAll, modifier = Modifier.weight(1f)) {
                            Text("Reset All Alarms")
                        }
                    }
                }
            }
        }

        // Theme & Accent
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance & Themes", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppThemeStyle.entries) { style ->
                            FilterChip(
                                selected = prefs.themeStyle == style,
                                onClick = { onUpdateThemeStyle(style) },
                                label = { Text(style.label) },
                                modifier = Modifier.testTag("theme_style_${style.name.lowercase()}")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onUpdateThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text("Custom Accent Color", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentColorOption.entries.forEach { option ->
                            val selected = prefs.accentColor == option
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(option.hex))
                                    .clickable { onUpdateAccentColor(option) }
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reduce Motion Animations", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.reduceMotionOverride, onCheckedChange = onUpdateReduceMotion)
                    }
                }
            }
        }

        // Language
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Language", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = prefs.language == lang,
                                onClick = { onUpdateLanguage(lang) },
                                label = { Text(lang.nativeName) },
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }
                }
            }
        }

        // Location & Prayer Calculation
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Prayer Calculation & Location", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { showCityPicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Location: ${prefs.location.name}, ${prefs.location.country}")
                    }
                    Text("Calculation Method", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CalculationMethod.entries) { method ->
                            FilterChip(
                                selected = prefs.calculationMethod == method,
                                onClick = { onUpdateCalcMethod(method) },
                                label = { Text(method.name.replace('_', ' ')) }
                            )
                        }
                    }
                    Text("Asr Juristic Method", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsrMethod.entries.forEach { asr ->
                            FilterChip(
                                selected = prefs.asrMethod == asr,
                                onClick = { onUpdateAsrMethod(asr) },
                                label = { Text(if (asr == AsrMethod.STANDARD) "Standard" else "Hanafi") }
                            )
                        }
                    }
                    Text("High-Latitude Rule", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HighLatitudeMethod.entries) { hl ->
                            FilterChip(
                                selected = prefs.highLatitudeMethod == hl,
                                onClick = { onUpdateHighLatMethod(hl) },
                                label = { Text(hl.title) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hijri Offset: ${prefs.hijriAdjustmentDays} days", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onUpdateHijriOffset((prefs.hijriAdjustmentDays - 1).coerceAtLeast(-3)) }) { Text("-") }
                            OutlinedButton(onClick = { onUpdateHijriOffset((prefs.hijriAdjustmentDays + 1).coerceAtMost(3)) }) { Text("+") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fajr Manual Adjust: ${prefs.adjustments.fajrMin}m", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onUpdateFajrAdjustment((prefs.adjustments.fajrMin - 1).coerceAtLeast(-30)) }) { Text("-") }
                            OutlinedButton(onClick = { onUpdateFajrAdjustment((prefs.adjustments.fajrMin + 1).coerceAtMost(30)) }) { Text("+") }
                        }
                    }
                }
            }
        }

        // Notification Center
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Notification Center", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = { showNotificationsDialog = true }) {
                            Text("History (${uiState.notificationHistory.size})")
                        }
                    }
                    SettingSwitch("Pre-Prayer Reminders", prefs.notifyPrePrayer) { onUpdateNotifyPref(it, null, null, null, null) }
                    SettingSwitch("Azan Alarm Alerts", prefs.notifyAzan) { onUpdateNotifyPref(null, it, null, null, null) }
                    SettingSwitch("Daily Hadith", prefs.notifyDailyHadith) { onUpdateNotifyPref(null, null, it, null, null) }
                    SettingSwitch("Daily Dua", prefs.notifyDailyDua) { onUpdateNotifyPref(null, null, null, it, null) }
                    SettingSwitch("Custom Reminders", prefs.notifyCustomReminders) { onUpdateNotifyPref(null, null, null, null, it) }
                }
            }
        }

        // Privacy & Backup/Restore
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy & Local Backup", style = MaterialTheme.typography.titleMedium)
                    }
                    SettingSwitch("Private Offline Mode", prefs.privateMode, onUpdatePrivateMode)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("man_of_fajar_backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Backup")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    TextButton(onClick = { showPrivacyDialog = true }) {
                        Text("View Privacy Policy")
                    }
                }
            }
        }

        // About Developer (ANVEX™ / ANAN)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.testTag("about_developer_card")
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.man_of_fajar_emblem),
                            contentDescription = "MAN OF FAJAR",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("MAN OF FAJAR™", style = MaterialTheme.typography.titleLarge)
                            Text("Version 1.0.0 • Rise With Faith. Live With Purpose.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Designed & Developed by ANVEX™", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Developer: ANAN", style = MaterialTheme.typography.bodyMedium)
                            Text("Telegram: @ANVEX_7", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/ANVEX_7"))
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("@ANVEX_7")
                        }
                        Button(
                            onClick = { showHireMeDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hire_me_button")
                        ) {
                            Icon(Icons.Filled.Work, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hire Me")
                        }
                    }
                }
            }
        }
    }

    if (showCityPicker) {
        CityPickerDialog(
            currentCity = prefs.location,
            onDismiss = { showCityPicker = false },
            onSelect = {
                onUpdateLocation(it)
                showCityPicker = false
            }
        )
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            title = { Text("Notification History") },
            text = {
                if (uiState.notificationHistory.isEmpty()) {
                    Text("No notifications logged yet.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.notificationHistory) { n ->
                            val timeStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(n.timestampMillis))
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    Text(n.title, style = MaterialTheme.typography.titleMedium)
                                    Text(n.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${n.category} • $timeStr", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onMarkNotificationsRead()
                    showNotificationsDialog = false
                }) { Text("Done") }
            },
            dismissButton = {
                if (uiState.notificationHistory.isNotEmpty()) {
                    TextButton(onClick = onClearNotifications) { Text("Clear") }
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy — MAN OF FAJAR™") },
            text = {
                Text(
                    "MAN OF FAJAR™ operates primarily offline. All prayer logs, Fajr challenge streaks, alarm preferences, and notification history are stored strictly on your device using Android Room Database and DataStore. Device location is used solely on-device to compute solar prayer times and Qibla direction. No private prayer history is uploaded or shared without your explicit backup export action.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showHireMeDialog) {
        AlertDialog(
            onDismissRequest = { showHireMeDialog = false },
            title = { Text("Hire ANAN — ANVEX™ Studio") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mobile & Full-Stack Engineering", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Looking to build a premium Android Jetpack Compose application, Islamic lifestyle product, or custom mobile solution? Connect directly with ANAN via Telegram.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text("Telegram: @ANVEX_7", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/ANVEX_7"))
                    runCatching { context.startActivity(intent) }
                    showHireMeDialog = false
                }) { Text("Message @ANVEX_7") }
            },
            dismissButton = {
                TextButton(onClick = { showHireMeDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
