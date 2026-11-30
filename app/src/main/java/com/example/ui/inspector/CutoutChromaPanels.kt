package com.example.ui.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CutoutBgMode
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.VideoClip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.VioletPulse
import kotlin.math.roundToInt

@Composable
fun CutoutChromaSection(
    selectedClip: VideoClip?,
    selectedOverlay: OverlayItem?,
    isProcessingCutout: Boolean,
    onUpdateClipCutoutOrChroma: (String, (VideoClip) -> VideoClip) -> Unit,
    onPickClipCutoutBgImage: (String) -> Unit,
    onUpdatePipCutoutOrChroma: (String, (OverlayItem) -> OverlayItem) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val pipImageOverlay = selectedOverlay?.takeIf { it.type == OverlayType.IMAGE }
    var targetIndex by remember(pipImageOverlay?.id, selectedClip?.id) {
        mutableIntStateOf(if (pipImageOverlay != null && selectedClip == null) 1 else 0)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (pipImageOverlay != null && selectedClip != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = targetIndex == 0,
                    onClick = { targetIndex = 0 },
                    label = { Text("মূল ক্লিপ (${if (selectedClip.isImage) "ছবি" else "ভিডিও"})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald.copy(alpha = 0.22f),
                        selectedLabelColor = NeonEmerald
                    )
                )
                FilterChip(
                    selected = targetIndex == 1,
                    onClick = { targetIndex = 1 },
                    label = { Text("PIP ছবি") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VioletPulse.copy(alpha = 0.22f),
                        selectedLabelColor = VioletPulse
                    )
                )
            }
        }

        if (isProcessingCutout) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonEmerald.copy(alpha = 0.14f))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NeonEmerald)
                Text("ব্যাকগ্রাউন্ড কাটআউট প্রসেস হচ্ছে...", style = MaterialTheme.typography.bodySmall)
            }
        }

        if (targetIndex == 1 && pipImageOverlay != null) {
            PipCutoutChromaCard(
                overlay = pipImageOverlay,
                onUpdate = { transform -> onUpdatePipCutoutOrChroma(pipImageOverlay.id, transform) }
            )
        } else if (selectedClip != null) {
            ClipCutoutChromaCard(
                clip = selectedClip,
                onUpdate = { transform -> onUpdateClipCutoutOrChroma(selectedClip.id, transform) },
                onPickBgImage = { onPickClipCutoutBgImage(selectedClip.id) }
            )
        } else {
            Text(
                text = "কাটআউট বা ক্রোমাকি ব্যবহার করতে প্রথমে একটি ভিডিও, ছবি বা PIP যোগ করুন।",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ClipCutoutChromaCard(
    clip: VideoClip,
    onUpdate: ((VideoClip) -> VideoClip) -> Unit,
    onPickBgImage: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val keyPresets = listOf(
        "সবুজ" to 0xFF00B140L,
        "নীল" to 0xFF0047BBL,
        "সাদা" to 0xFFFFFFFFL,
        "কালো" to 0xFF000000L
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Character Cutout Block
        Surface(
            color = cs.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.PersonOutline, contentDescription = null, tint = NeonEmerald)
                        Column {
                            Text("ক্যারেক্টার কাটআউট", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("সাবজেক্ট রেখে ব্যাকগ্রাউন্ড সরান", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = clip.cutoutEnabled,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(cutoutEnabled = enabled) }
                        },
                        modifier = Modifier.testTag("clip_cutout_switch")
                    )
                }

                var sensitivity by remember(clip.id, clip.cutoutSensitivity) { mutableFloatStateOf(clip.cutoutSensitivity) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("সেন্সিটিভিটি ${(sensitivity * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(114.dp))
                    Slider(
                        value = sensitivity,
                        onValueChange = { sensitivity = it },
                        onValueChangeFinished = {
                            onUpdate { it.copy(cutoutEnabled = true, cutoutSensitivity = sensitivity) }
                        },
                        valueRange = 0.12f..0.85f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
                    )
                }

                Button(
                    onClick = { onUpdate { it.copy(cutoutEnabled = true) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("apply_cutout_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B))
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ব্যাকগ্রাউন্ড রিমুভ প্রয়োগ করুন", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Chroma Key Block
        Surface(
            color = cs.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("ক্রোমাকি (Chroma Key)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("গ্রিন স্ক্রিন / যেকোনো রঙ রিমুভ", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                    Switch(
                        checked = clip.chromaKeyEnabled,
                        onCheckedChange = { enabled -> onUpdate { it.copy(chromaKeyEnabled = enabled) } },
                        modifier = Modifier.testTag("clip_chroma_switch")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    keyPresets.forEach { (name, argb) ->
                        val active = clip.chromaKeyColorArgb == argb
                        FilterChip(
                            selected = active,
                            onClick = { onUpdate { it.copy(chromaKeyEnabled = true, chromaKeyColorArgb = argb) } },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(1.dp, cs.outline, CircleShape)
                                )
                            },
                            label = { Text(name) }
                        )
                    }
                }

                ColorSelectorRow(
                    label = "কাস্টম ক্রোমা রঙ",
                    selectedArgb = clip.chromaKeyColorArgb,
                    allowTransparent = false,
                    onColorSelected = { argb -> onUpdate { it.copy(chromaKeyEnabled = true, chromaKeyColorArgb = argb) } }
                )

                var sim by remember(clip.id, clip.chromaKeySimilarity) { mutableFloatStateOf(clip.chromaKeySimilarity) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("সাদৃশ্য ${(sim * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(98.dp))
                    Slider(
                        value = sim,
                        onValueChange = { sim = it },
                        onValueChangeFinished = {
                            onUpdate { it.copy(chromaKeyEnabled = true, chromaKeySimilarity = sim) }
                        },
                        valueRange = 0.05f..0.75f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan)
                    )
                }

                var smooth by remember(clip.id, clip.chromaKeySmoothness) { mutableFloatStateOf(clip.chromaKeySmoothness) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("মসৃণতা ${(smooth * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(98.dp))
                    Slider(
                        value = smooth,
                        onValueChange = { smooth = it },
                        onValueChangeFinished = {
                            onUpdate { it.copy(chromaKeyEnabled = true, chromaKeySmoothness = smooth) }
                        },
                        valueRange = 0.02f..0.45f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Background Replacement Block
        Surface(
            color = cs.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("কাটআউট ব্যাকগ্রাউন্ড পরিবর্তন", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CutoutBgMode.entries.forEach { mode ->
                        if (mode == CutoutBgMode.IMAGE && !clip.isImage) return@forEach
                        FilterChip(
                            selected = clip.cutoutBgMode == mode,
                            onClick = {
                                if (mode == CutoutBgMode.IMAGE) {
                                    onPickBgImage()
                                } else {
                                    onUpdate { it.copy(cutoutBgMode = mode) }
                                }
                            },
                            label = { Text(mode.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonEmerald.copy(alpha = 0.22f),
                                selectedLabelColor = NeonEmerald
                            )
                        )
                    }
                }

                if (clip.cutoutBgMode == CutoutBgMode.SOLID || clip.cutoutBgMode == CutoutBgMode.GRADIENT) {
                    ColorSelectorRow(
                        label = "ব্যাকগ্রাউন্ড রঙ ১",
                        selectedArgb = clip.cutoutBgColorArgb,
                        onColorSelected = { argb -> onUpdate { it.copy(cutoutBgColorArgb = argb) } }
                    )
                }
                if (clip.cutoutBgMode == CutoutBgMode.GRADIENT) {
                    ColorSelectorRow(
                        label = "ব্যাকগ্রাউন্ড রঙ ২",
                        selectedArgb = clip.cutoutBgSecondaryColorArgb,
                        onColorSelected = { argb -> onUpdate { it.copy(cutoutBgSecondaryColorArgb = argb) } }
                    )
                }
                if (clip.isImage) {
                    OutlinedButton(onClick = onPickBgImage, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("গ্যালারি থেকে ব্যাকগ্রাউন্ড ছবি বাছুন")
                    }
                }
                OutlinedButton(
                    onClick = {
                        onUpdate {
                            it.copy(
                                cutoutEnabled = false,
                                chromaKeyEnabled = false,
                                cutoutBgMode = CutoutBgMode.SOLID,
                                cutoutProcessedPath = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("কাটআউট রিসেট করুন")
                }
            }
        }
    }
}

@Composable
private fun PipCutoutChromaCard(
    overlay: OverlayItem,
    onUpdate: ((OverlayItem) -> OverlayItem) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("PIP ক্যারেক্টার কাটআউট", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Switch(
                    checked = overlay.cutoutEnabled,
                    onCheckedChange = { enabled -> onUpdate { it.copy(cutoutEnabled = enabled, cutoutBgMode = CutoutBgMode.TRANSPARENT) } }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("PIP ক্রোমাকি", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Switch(
                    checked = overlay.chromaKeyEnabled,
                    onCheckedChange = { enabled -> onUpdate { it.copy(chromaKeyEnabled = enabled, cutoutBgMode = CutoutBgMode.TRANSPARENT) } }
                )
            }
            ColorSelectorRow(
                label = "PIP ক্রোমা রঙ",
                selectedArgb = overlay.chromaKeyColorArgb,
                onColorSelected = { argb -> onUpdate { it.copy(chromaKeyEnabled = true, chromaKeyColorArgb = argb, cutoutBgMode = CutoutBgMode.TRANSPARENT) } }
            )
            var sim by remember(overlay.id, overlay.chromaKeySimilarity) { mutableFloatStateOf(overlay.chromaKeySimilarity) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("সাদৃশ্য ${(sim * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(96.dp))
                Slider(
                    value = sim,
                    onValueChange = { sim = it },
                    onValueChangeFinished = { onUpdate { it.copy(chromaKeySimilarity = sim) } },
                    valueRange = 0.05f..0.75f,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedButton(
                onClick = { onUpdate { it.copy(cutoutEnabled = false, chromaKeyEnabled = false, cutoutProcessedPath = null) } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("PIP কাটআউট রিসেট করুন")
            }
        }
    }
}
