package com.example.ui.editor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.model.AspectRatioOption
import com.example.model.AudioEqPreset
import com.example.model.EffectType
import com.example.model.FilterPreset
import com.example.model.MaskType
import com.example.model.TextAnimationType
import com.example.model.TextFontOption
import com.example.model.TransitionType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.StudioCoral
import com.example.viewmodel.EditorToolTab
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.formatTimecode

private val StickerCatalog = listOf(
    "✨" to "Sparkle",
    "🔥" to "Fire",
    "🎬" to "Cinema",
    "🎵" to "Music",
    "⚡" to "Energy",
    "❤️" to "Love",
    "🚀" to "Launch",
    "🌟" to "Star",
    "🎥" to "Rec",
    "💯" to "100",
    "🌍" to "Travel",
    "👑" to "Crown",
    "🎉" to "Party",
    "☕" to "Vibe"
)

private val ColorSwatches = listOf(
    0xFFFFFFFFL,
    0xFF00E5FFL,
    0xFFFF4D6DL,
    0xFFFFB84DL,
    0xFF2EE59DL,
    0xFF9D7BFFL,
    0xFF0A0D12L
)

@Composable
fun EditorToolPanels(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onImportAudioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceoverRecording()
    }

    val selectedClip = state.document.videoClips.firstOrNull { it.id == state.selectedVideoClipId }
        ?: state.document.videoClips.firstOrNull()
    val selectedAudio = state.document.audioClips.firstOrNull { it.id == state.selectedAudioClipId }
        ?: state.document.audioClips.firstOrNull()
    val selectedText = state.document.textOverlays.firstOrNull { it.id == state.selectedTextId }
        ?: state.document.textOverlays.firstOrNull()
    val selectedSticker = state.document.stickerOverlays.firstOrNull { it.id == state.selectedStickerId }
        ?: state.document.stickerOverlays.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(172.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (state.activeToolTab) {
            EditorToolTab.EDIT -> {
                if (selectedClip == null) {
                    EmptyInspectorHint("Add a video or photo clip to use Edit controls.")
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { ToolActionButton(Icons.Outlined.ContentCut, "Split", "tool_split") { viewModel.splitSelectedClipAtPlayhead() } }
                        item { ToolActionButton(Icons.Outlined.RotateRight, "Rotate", "tool_rotate") { viewModel.rotateSelectedClip90() } }
                        item { ToolActionButton(Icons.Outlined.Flip, "Flip H", "tool_flip_h") { viewModel.flipSelectedClipH() } }
                        item { ToolActionButton(Icons.Outlined.ContentCopy, "Duplicate", "tool_dup") { viewModel.duplicateSelectedClip() } }
                        item { ToolActionButton(Icons.Outlined.AcUnit, if (selectedClip.isFrozen) "Unfreeze" else "Freeze", "tool_freeze") { viewModel.toggleClipFreeze() } }
                        item { ToolActionButton(Icons.Outlined.History, if (selectedClip.isReversed) "Normal" else "Reverse", "tool_reverse") { viewModel.toggleClipReverse() } }
                        item { ToolActionButton(if (selectedClip.isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp, if (selectedClip.isMuted) "Unmute" else "Mute", "tool_mute") { viewModel.toggleClipMute() } }
                        item { ToolActionButton(Icons.Outlined.ArrowBack, "Move L", "tool_move_l") { viewModel.moveSelectedClip(-1) } }
                        item { ToolActionButton(Icons.Outlined.ArrowForward, "Move R", "tool_move_r") { viewModel.moveSelectedClip(1) } }
                        item { ToolActionButton(Icons.Outlined.DeleteOutline, "Delete", "tool_delete", tint = StudioCoral) { viewModel.deleteSelectedClip() } }
                    }

                    CompactSlider(
                        label = "Speed ${String.format("%.2fx", selectedClip.speed)}",
                        value = selectedClip.speed,
                        range = 0.25f..4f,
                        onChange = { viewModel.setClipSpeed(it) }
                    )
                    CompactSlider(
                        label = "Zoom / Crop ${String.format("%.2fx", selectedClip.scale)}",
                        value = selectedClip.scale,
                        range = 0.6f..2.5f,
                        onChange = { viewModel.setClipScale(it) }
                    )
                    if (!selectedClip.isImage) {
                        CompactSlider(
                            label = "Trim End (${formatTimecode(selectedClip.trimEndMs).substringBefore(".")})",
                            value = selectedClip.trimEndMs.toFloat(),
                            range = (selectedClip.trimStartMs + 400L).toFloat()..selectedClip.sourceDurationMs.coerceAtLeast(selectedClip.trimStartMs + 500L).toFloat(),
                            onChange = { viewModel.trimSelectedClip(selectedClip.trimStartMs, it.toLong()) }
                        )
                    }
                }
            }

            EditorToolTab.AUDIO -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onImportAudioClick,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint, contentColor = Color(0xFF0A0D12)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_import_button")
                    ) {
                        Icon(Icons.Outlined.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Audio")
                    }

                    Button(
                        onClick = {
                            if (state.isRecordingVoiceover) {
                                viewModel.stopVoiceoverRecording()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.startVoiceoverRecording()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isRecordingVoiceover) StudioCoral else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_voiceover_button")
                    ) {
                        Icon(
                            if (state.isRecordingVoiceover) Icons.Outlined.Stop else Icons.Outlined.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.isRecordingVoiceover) "Stop ${formatTimecode(state.voiceoverElapsedMs).substringBefore(".")}"
                            else "Voiceover"
                        )
                    }
                }

                if (selectedAudio != null) {
                    CompactSlider(
                        label = "Track Volume ${(selectedAudio.volume * 100).toInt()}%",
                        value = selectedAudio.volume,
                        range = 0f..1.5f,
                        onChange = { vol -> viewModel.updateSelectedAudio { it.copy(volume = vol) } }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AudioEqPreset.entries) { eq ->
                            FilterChip(
                                selected = selectedAudio.eqPreset == eq,
                                onClick = { viewModel.setAudioEq(eq) },
                                label = { Text(eq.label) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedAudio.noiseReduction,
                                onClick = { viewModel.updateSelectedAudio { it.copy(noiseReduction = !it.noiseReduction) } },
                                label = { Text("Denoise") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.deleteSelectedAudio() },
                                label = { Text("Remove", color = StudioCoral) }
                            )
                        }
                    }
                } else {
                    EmptyInspectorHint("Import local music or record a live voiceover completely offline.")
                }
            }

            EditorToolTab.TEXT -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.addTextOverlay("NEW TITLE", isSubtitle = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF0A0D12)),
                        modifier = Modifier.testTag("add_title_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Title")
                    }
                    OutlinedButton(
                        onClick = { viewModel.addTextOverlay("Subtitle caption...", isSubtitle = true) },
                        modifier = Modifier.testTag("add_subtitle_button")
                    ) {
                        Text("+ Subtitle")
                    }
                    if (selectedText != null) {
                        OutlinedButton(onClick = { viewModel.deleteSelectedText() }) {
                            Text("Delete", color = StudioCoral)
                        }
                    }
                }

                if (selectedText != null) {
                    OutlinedTextField(
                        value = selectedText.text,
                        onValueChange = { txt -> viewModel.updateSelectedText { it.copy(text = txt) } },
                        label = { Text("Caption Text (Drag on preview to position)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("text_layer_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TextFontOption.entries) { font ->
                            FilterChip(
                                selected = selectedText.font == font,
                                onClick = { viewModel.updateSelectedText { it.copy(font = font) } },
                                label = { Text(font.label) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ColorSwatches.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb.toInt()))
                                    .border(
                                        width = if (selectedText.colorArgb == argb) 2.5.dp else 1.dp,
                                        color = if (selectedText.colorArgb == argb) ElectricCyan else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { viewModel.updateSelectedText { it.copy(colorArgb = argb) } }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TextAnimationType.entries) { anim ->
                            FilterChip(
                                selected = selectedText.animation == anim,
                                onClick = { viewModel.updateSelectedText { it.copy(animation = anim) } },
                                label = { Text(anim.label) }
                            )
                        }
                    }

                    CompactSlider(
                        label = "Size ${selectedText.fontSizeSp.toInt()}sp",
                        value = selectedText.fontSizeSp,
                        range = 14f..54f,
                        onChange = { sz -> viewModel.updateSelectedText { it.copy(fontSizeSp = sz) } }
                    )
                }
            }

            EditorToolTab.STICKERS -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StickerCatalog) { (emoji, label) ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.addStickerOverlay(emoji, label) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(emoji, fontSize = 22.sp)
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if (selectedSticker != null) {
                    CompactSlider(
                        label = "Sticker Scale ${String.format("%.1fx", selectedSticker.scale)}",
                        value = selectedSticker.scale,
                        range = 0.5f..2.5f,
                        onChange = { sc -> viewModel.updateSelectedSticker { it.copy(scale = sc) } }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.deleteSelectedSticker() }) {
                            Text("Remove Selected Sticker", color = StudioCoral)
                        }
                    }
                }
            }

            EditorToolTab.FILTERS -> {
                if (selectedClip == null) {
                    EmptyInspectorHint("Select a video or photo clip to color grade.")
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FilterPreset.entries) { preset ->
                            FilterChip(
                                selected = selectedClip.colorGrading.filterPreset == preset,
                                onClick = { viewModel.applyFilterPreset(preset) },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("filter_${preset.name}")
                            )
                        }
                    }
                    CompactSlider(
                        label = "Brightness ${(selectedClip.colorGrading.brightness * 100).toInt()}",
                        value = selectedClip.colorGrading.brightness,
                        range = -0.6f..0.6f,
                        onChange = { v -> viewModel.updateColorGrading { it.copy(brightness = v) } }
                    )
                    CompactSlider(
                        label = "Contrast ${(selectedClip.colorGrading.contrast * 100).toInt()}",
                        value = selectedClip.colorGrading.contrast,
                        range = -0.6f..0.8f,
                        onChange = { v -> viewModel.updateColorGrading { it.copy(contrast = v) } }
                    )
                    CompactSlider(
                        label = "Saturation ${(selectedClip.colorGrading.saturation * 100).toInt()}",
                        value = selectedClip.colorGrading.saturation,
                        range = -1f..1f,
                        onChange = { v -> viewModel.updateColorGrading { it.copy(saturation = v) } }
                    )
                    CompactSlider(
                        label = "Temperature ${(selectedClip.colorGrading.temperature * 100).toInt()}",
                        value = selectedClip.colorGrading.temperature,
                        range = -0.8f..0.8f,
                        onChange = { v -> viewModel.updateColorGrading { it.copy(temperature = v) } }
                    )
                }
            }

            EditorToolTab.EFFECTS -> {
                if (selectedClip == null) {
                    EmptyInspectorHint("Select a clip to apply visual FX.")
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EffectType.entries) { fx ->
                            FilterChip(
                                selected = selectedClip.effectType == fx,
                                onClick = { viewModel.setEffect(fx) },
                                label = { Text(fx.label) }
                            )
                        }
                    }
                    CompactSlider(
                        label = "Effect Intensity ${(selectedClip.effectIntensity * 100).toInt()}%",
                        value = selectedClip.effectIntensity,
                        range = 0f..1f,
                        onChange = { viewModel.setEffect(selectedClip.effectType, it) }
                    )
                }
            }

            EditorToolTab.TRANSITIONS -> {
                if (selectedClip == null) {
                    EmptyInspectorHint("Select a clip to customize its entrance transition.")
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TransitionType.entries) { tr ->
                            FilterChip(
                                selected = selectedClip.transitionIn == tr,
                                onClick = { viewModel.setTransition(tr) },
                                label = { Text(tr.label) }
                            )
                        }
                    }
                    CompactSlider(
                        label = "Duration ${selectedClip.transitionDurationMs} ms",
                        value = selectedClip.transitionDurationMs.toFloat(),
                        range = 200f..1500f,
                        onChange = { viewModel.setTransition(selectedClip.transitionIn, it.toLong()) }
                    )
                }
            }

            EditorToolTab.ANIMATE -> {
                if (selectedClip == null) {
                    EmptyInspectorHint("Select a clip to animate keyframes.")
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { viewModel.addKeyframeAtPlayhead() },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF0A0D12)),
                            modifier = Modifier.testTag("add_keyframe_button")
                        ) {
                            Icon(Icons.Outlined.Diamond, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Keyframe (${selectedClip.keyframes.size})")
                        }
                        if (selectedClip.keyframes.isNotEmpty()) {
                            OutlinedButton(onClick = { viewModel.clearKeyframesOnSelected() }) {
                                Text("Clear All", color = StudioCoral)
                            }
                        }
                    }
                    CompactSlider(
                        label = "Keyframe Scale ${String.format("%.2fx", selectedClip.scale)}",
                        value = selectedClip.scale,
                        range = 0.6f..2.4f,
                        onChange = { viewModel.setClipScale(it) }
                    )
                    Text(
                        text = "Move playhead, adjust Zoom/Rotate, then tap Add Keyframe for smooth cubic motion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            EditorToolTab.MASK -> {
                if (selectedClip == null) {
                    EmptyInspectorHint("Select a clip to apply Masks or Chroma Key.")
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MaskType.entries) { mask ->
                            FilterChip(
                                selected = selectedClip.maskType == mask,
                                onClick = { viewModel.setMask(mask) },
                                label = { Text(mask.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Chroma Key (Green/Blue Screen)", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = selectedClip.chromaKey.enabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateChromaKey { it.copy(enabled = enabled) }
                            }
                        )
                    }
                    if (selectedClip.chromaKey.enabled) {
                        CompactSlider(
                            label = "Key Sensitivity ${(selectedClip.chromaKey.sensitivity * 100).toInt()}%",
                            value = selectedClip.chromaKey.sensitivity,
                            range = 0.1f..0.95f,
                            onChange = { v -> viewModel.updateChromaKey { it.copy(sensitivity = v) } }
                        )
                    }
                }
            }

            EditorToolTab.CANVAS -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AspectRatioOption.entries) { ratio ->
                        FilterChip(
                            selected = state.document.aspectRatio == ratio,
                            onClick = { viewModel.setAspectRatio(ratio) },
                            label = { Text(ratio.label) },
                            modifier = Modifier.testTag("aspect_${ratio.name}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Burn-in VeloCut Watermark", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = state.document.watermarkEnabled,
                        onCheckedChange = { viewModel.setWatermarkEnabled(it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolActionButton(
    icon: ImageVector,
    label: String,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun CompactSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

@Composable
private fun EmptyInspectorHint(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
