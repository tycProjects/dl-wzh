package com.example.ui.inspector

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackItem
import com.example.model.VideoClip
import com.example.model.VideoProject
import com.example.ui.formatTimecode
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AppSettingsState
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaToolsSection(
    project: VideoProject,
    selectedClip: VideoClip?,
    onAddVideoClick: () -> Unit,
    onMoveClip: (String, Int) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onRotateClip: (String) -> Unit,
    onUpdateClipTrim: (String, Long, Long) -> Unit,
    onUpdateClipVolume: (String, Float, Boolean) -> Unit,
    onUpdateClipSpeed: (String, Float) -> Unit,
    onUpdateAspectRatio: (AspectRatioPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddVideoClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("panel_add_video_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B))
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("ভিডিও / ছবি যোগ করুন", fontWeight = FontWeight.Bold)
            }

            if (selectedClip != null) {
                Text(
                    text = "${selectedClip.displayName.take(14)} (${formatTimecode(selectedClip.effectiveDurationMs)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Aspect ratio quick crop strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("অনুপাত:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            AspectRatioPreset.entries.forEach { ratio ->
                FilterChip(
                    selected = project.aspectRatio == ratio,
                    onClick = { onUpdateAspectRatio(ratio) },
                    label = { Text(ratio.ratioLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald.copy(alpha = 0.22f),
                        selectedLabelColor = NeonEmerald
                    )
                )
            }
        }

        if (selectedClip == null) {
            Text(
                text = "প্রথমে একটি ভিডিও বা ছবি ক্লিপ যোগ করুন। এরপর ট্রিম, স্পিড, ভলিউম ও রোটেশন এডিট করতে পারবেন।",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val clipIdx = project.clips.indexOfFirst { it.id == selectedClip.id }
            SmallToolActionButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                label = "বামে",
                enabled = clipIdx > 0,
                onClick = { onMoveClip(selectedClip.id, -1) }
            )
            SmallToolActionButton(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                label = "ডানে",
                enabled = clipIdx in 0 until project.clips.lastIndex,
                onClick = { onMoveClip(selectedClip.id, 1) }
            )
            SmallToolActionButton(
                icon = Icons.Default.RotateRight,
                label = "ঘোরান ${selectedClip.rotationDegrees.toInt()}°",
                onClick = { onRotateClip(selectedClip.id) }
            )
            SmallToolActionButton(
                icon = Icons.Default.ContentCopy,
                label = "ডুপ্লিকেট",
                onClick = { onDuplicateClip(selectedClip.id) }
            )
            SmallToolActionButton(
                icon = Icons.Default.Delete,
                label = "মুছুন",
                tint = ErrorRed,
                onClick = { onDeleteClip(selectedClip.id) }
            )
        }

        if (selectedClip.isImage) {
            var imgDur by remember(selectedClip.id, selectedClip.trimEndMs) {
                mutableFloatStateOf(selectedClip.trimEndMs.toFloat())
            }
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ছবির স্থায়িত্ব", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${String.format(java.util.Locale.US, "%.1f", imgDur / 1000f)}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonEmerald
                    )
                }
                Slider(
                    value = imgDur,
                    onValueChange = { imgDur = it },
                    onValueChangeFinished = {
                        onUpdateClipTrim(selectedClip.id, 0L, imgDur.toLong())
                    },
                    valueRange = 1000f..12000f,
                    colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
                )
            }
        } else if (selectedClip.sourceDurationMs > 600L) {
            var trimRange by remember(selectedClip.id, selectedClip.trimStartMs, selectedClip.trimEndMs) {
                mutableStateOf(selectedClip.trimStartMs.toFloat()..selectedClip.trimEndMs.toFloat())
            }
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ভিডিও ট্রিম (শুরু - শেষ)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${formatTimecode(trimRange.start.toLong())} - ${formatTimecode(trimRange.endInclusive.toLong())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonEmerald
                    )
                }
                RangeSlider(
                    value = trimRange,
                    onValueChange = { newRange ->
                        if (newRange.endInclusive - newRange.start >= 400f) {
                            trimRange = newRange
                        }
                    },
                    onValueChangeFinished = {
                        onUpdateClipTrim(
                            selectedClip.id,
                            trimRange.start.toLong(),
                            trimRange.endInclusive.toLong()
                        )
                    },
                    valueRange = 0f..selectedClip.sourceDurationMs.toFloat()
                )
            }
        }

        if (!selectedClip.isImage) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("স্পিড:", style = MaterialTheme.typography.titleSmall)
                listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                    FilterChip(
                        selected = abs(selectedClip.speed - spd) < 0.05f,
                        onClick = { onUpdateClipSpeed(selectedClip.id, spd) },
                        label = { Text("${spd}x") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonEmerald.copy(alpha = 0.22f),
                            selectedLabelColor = NeonEmerald
                        )
                    )
                }
            }

            var vol by remember(selectedClip.id, selectedClip.volume) {
                mutableFloatStateOf(selectedClip.volume)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onUpdateClipVolume(selectedClip.id, selectedClip.volume, !selectedClip.isMuted) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (selectedClip.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "মিউট",
                        tint = if (selectedClip.isMuted) ErrorRed else ElectricCyan
                    )
                }
                Text("ভলিউম ${(vol * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(88.dp))
                Slider(
                    value = if (selectedClip.isMuted) 0f else vol,
                    onValueChange = { vol = it },
                    onValueChangeFinished = {
                        onUpdateClipVolume(selectedClip.id, vol, vol <= 0.01f)
                    },
                    valueRange = 0f..1.5f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioToolsSection(
    project: VideoProject,
    selectedAudio: AudioTrackItem?,
    isRecordingVoiceOver: Boolean,
    voiceOverElapsedMs: Long,
    onAddAudioClick: () -> Unit,
    onStartVoiceOver: () -> Unit,
    onStopVoiceOver: () -> Unit,
    onCancelVoiceOver: () -> Unit,
    onSelectAudio: (String) -> Unit,
    onUpdateAudioTrim: (String, Long, Long) -> Unit,
    onUpdateAudioVolume: (String, Float, Boolean) -> Unit,
    onToggleAudioLoop: (String) -> Unit,
    onDeleteAudio: (String) -> Unit
) {
    val context = LocalContext.current
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onStartVoiceOver()
        } else {
            permissionDeniedNote = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddAudioClick,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("panel_add_audio_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF061A19))
            ) {
                Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("মিউজিক", fontWeight = FontWeight.Bold)
            }

            if (isRecordingVoiceOver) {
                Button(
                    onClick = onStopVoiceOver,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("stop_voiceover_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("থামান (${formatTimecode(voiceOverElapsedMs)})", fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            onStartVoiceOver()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_voiceover_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = Color(0xFFE11D74), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("ভয়েস ওভার", color = Color.White)
                }
            }
        }

        if (isRecordingVoiceOver) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ErrorRed.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("মাইক্রোফোন রেকর্ড চলছে...", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                TextButton(onClick = onCancelVoiceOver) { Text("বাতিল", color = Color.White) }
            }
        }

        if (permissionDeniedNote) {
            Text(
                text = "ভয়েস ওভার রেকর্ড করতে মাইক্রোফোন পারমিশন প্রয়োজন।",
                style = MaterialTheme.typography.bodySmall,
                color = ErrorRed
            )
        }

        if (project.audioTracks.isEmpty()) {
            Text(
                text = "ডিভাইস থেকে গান/অডিও যোগ করুন অথবা মাইক্রোফোনে সরাসরি ভয়েস ওভার রেকর্ড করুন।",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            return
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(project.audioTracks, key = { it.id }) { track ->
                FilterChip(
                    selected = track.id == selectedAudio?.id,
                    onClick = { onSelectAudio(track.id) },
                    label = { Text(track.displayName.take(18), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ElectricCyan
                    )
                )
            }
        }

        if (selectedAudio != null) {
            var vol by remember(selectedAudio.id, selectedAudio.volume) {
                mutableFloatStateOf(selectedAudio.volume)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onUpdateAudioVolume(selectedAudio.id, selectedAudio.volume, !selectedAudio.isMuted) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (selectedAudio.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "মিউট",
                        tint = if (selectedAudio.isMuted) ErrorRed else ElectricCyan
                    )
                }
                Text("ভলিউম ${(vol * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(86.dp))
                Slider(
                    value = if (selectedAudio.isMuted) 0f else vol,
                    onValueChange = { vol = it },
                    onValueChangeFinished = {
                        onUpdateAudioVolume(selectedAudio.id, vol, vol <= 0.01f)
                    },
                    valueRange = 0f..1.5f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                )
            }

            if (selectedAudio.sourceDurationMs > 800L) {
                var range by remember(selectedAudio.id, selectedAudio.trimStartMs, selectedAudio.trimEndMs) {
                    mutableStateOf(selectedAudio.trimStartMs.toFloat()..selectedAudio.trimEndMs.toFloat())
                }
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("অডিও ট্রিম", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${formatTimecode(range.start.toLong())} - ${formatTimecode(range.endInclusive.toLong())}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    RangeSlider(
                        value = range,
                        onValueChange = { r ->
                            if (r.endInclusive - r.start >= 500f) range = r
                        },
                        onValueChangeFinished = {
                            onUpdateAudioTrim(selectedAudio.id, range.start.toLong(), range.endInclusive.toLong())
                        },
                        valueRange = 0f..selectedAudio.sourceDurationMs.toFloat()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Loop, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("পুরো ভিডিও জুড়ে লুপ করুন", style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = selectedAudio.loopToFill,
                        onCheckedChange = { onToggleAudioLoop(selectedAudio.id) }
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { onDeleteAudio(selectedAudio.id) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "অডিও মুছুন", tint = ErrorRed)
                    }
                }
            }
        }
    }
}

@Composable
fun EditorSettingSection(
    project: VideoProject,
    settings: AppSettingsState,
    onUpdateTitle: (String) -> Unit,
    onUpdateAspectRatio: (AspectRatioPreset) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleAutoSave: () -> Unit,
    onToggleWatermark: () -> Unit,
    onToggleNotifications: () -> Unit
) {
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

        Text("ক্যানভাস রেশিও", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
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

        Surface(
            color = ObsidianBg,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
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

@Composable
fun SmallToolActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = ObsidianSurfaceHigh,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (enabled) tint else TextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) tint else TextSecondary.copy(alpha = 0.4f)
            )
        }
    }
}
