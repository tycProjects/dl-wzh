package com.example.ui.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ClipAnimation
import com.example.model.ColorFilterPreset
import com.example.model.OverlayAnimation
import com.example.model.OverlayItem
import com.example.model.VideoClip
import com.example.model.VideoEffectPreset
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.VioletPulse
import kotlin.math.roundToInt

@Composable
fun EffectToolsSection(
    selectedClip: VideoClip?,
    onUpdateClipEffect: (String, VideoEffectPreset) -> Unit,
    onApplyEffectToAll: (VideoEffectPreset) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    if (selectedClip == null) {
        Text("ইফেক্ট ব্যবহার করতে প্রথমে একটি ভিডিও বা ছবি ক্লিপ যোগ করুন।", color = cs.onSurfaceVariant)
        return
    }

    var selectedCategory by remember { mutableStateOf("সব") }
    val categories = listOf("সব", "ট্রেন্ডিং", "বেসিক", "ব্লিং", "পার্টি", "নেচার")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ভিডিও ইফেক্ট (${VideoEffectPreset.entries.size - 1}টি)", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { onApplyEffectToAll(selectedClip.effect) }) {
                Text("সব ক্লিপে দিন", color = NeonEmerald)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald,
                        selectedLabelColor = Color(0xFF04140B)
                    )
                )
            }
        }

        val filtered = VideoEffectPreset.entries.filter {
            selectedCategory == "সব" || it.category == selectedCategory
        }

        filtered.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { preset ->
                    val active = selectedClip.effect == preset
                    val accent = Color(preset.accentHex)
                    val icon = when (preset) {
                        VideoEffectPreset.FIRE -> Icons.Default.LocalFireDepartment
                        VideoEffectPreset.SHAKE -> Icons.Default.Vibration
                        VideoEffectPreset.SOFT_FOCUS, VideoEffectPreset.SMOKE -> Icons.Default.BlurOn
                        VideoEffectPreset.GOLDEN_HOUR -> Icons.Default.WbSunny
                        VideoEffectPreset.FILM, VideoEffectPreset.VINTAGE -> Icons.Default.MovieFilter
                        VideoEffectPreset.BLING_SPARK, VideoEffectPreset.GLOW -> Icons.Default.Flare
                        else -> Icons.Default.AutoAwesome
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdateClipEffect(selectedClip.id, preset) }
                            .testTag("video_effect_${preset.name.lowercase()}"),
                        color = if (active) accent.copy(alpha = 0.22f) else cs.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            if (active) 2.dp else 1.dp,
                            if (active) NeonEmerald else cs.outline
                        )
                    ) {
                        Box(modifier = Modifier.padding(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(accent.copy(alpha = 0.72f), Color(0xFF0B1014))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            if (active) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "নির্বাচিত",
                                    tint = NeonEmerald,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(15.dp)
                                )
                            }
                            Text(
                                text = preset.labelBn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) NeonEmerald else cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AnimationToolsSection(
    selectedClip: VideoClip?,
    selectedOverlay: OverlayItem?,
    onUpdateClipAnimation: (String, ClipAnimation) -> Unit,
    onUpdateOverlayAnimation: (String, OverlayAnimation) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var targetMode by remember(selectedOverlay?.id) {
        mutableIntStateOf(if (selectedOverlay != null) 1 else 0)
    }
    var selectedCategory by remember { mutableStateOf("সব") }
    val categories = listOf("সব", "ট্রেন্ডিং", "বেসিক", "জুম", "মোশন", "ক্যামেরা", "থ্রি-ডি")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = targetMode == 0,
                onClick = { targetMode = 0 },
                label = { Text("ভিডিও ট্রানজিশন (${ClipAnimation.entries.size - 1})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonEmerald.copy(alpha = 0.22f),
                    selectedLabelColor = NeonEmerald
                )
            )
            FilterChip(
                selected = targetMode == 1,
                onClick = { targetMode = 1 },
                label = { Text("ওভারলে অ্যানিমেশন (${OverlayAnimation.entries.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VioletPulse.copy(alpha = 0.22f),
                    selectedLabelColor = VioletPulse
                )
            )
        }

        if (targetMode == 0) {
            if (selectedClip == null) {
                Text("অ্যানিমেশন যোগ করতে প্রথমে একটি ভিডিও বা ছবি ক্লিপ নির্বাচন করুন।", color = cs.onSurfaceVariant)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonEmerald,
                                selectedLabelColor = Color(0xFF04140B)
                            )
                        )
                    }
                }
                val filtered = ClipAnimation.entries.filter {
                    selectedCategory == "সব" || it.category == selectedCategory
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered) { anim ->
                        val active = selectedClip.animation == anim
                        val accent = Color(anim.accentHex)
                        Surface(
                            modifier = Modifier
                                .width(108.dp)
                                .height(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onUpdateClipAnimation(selectedClip.id, anim) }
                                .testTag("clip_anim_${anim.name.lowercase()}"),
                            color = if (active) accent.copy(alpha = 0.24f) else cs.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                if (active) 2.dp else 1.dp,
                                if (active) NeonEmerald else cs.outline
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.Animation,
                                    contentDescription = null,
                                    tint = if (active) NeonEmerald else accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = anim.labelBn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) NeonEmerald else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (selectedOverlay == null) {
                Text("ওভারলে অ্যানিমেশন যোগ করতে প্রথমে একটি টেক্সট, স্টিকার বা PIP নির্বাচন করুন।", color = cs.onSurfaceVariant)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(OverlayAnimation.entries) { anim ->
                        val active = selectedOverlay.animation == anim
                        Surface(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onUpdateOverlayAnimation(selectedOverlay.id, anim) }
                                .testTag("overlay_anim_${anim.name.lowercase()}"),
                            color = if (active) VioletPulse.copy(alpha = 0.22f) else cs.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (active) VioletPulse else cs.outline
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = anim.labelBn,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) VioletPulse else cs.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilterToolsSection(
    selectedClip: VideoClip?,
    onUpdateClipFilter: (String, ColorFilterPreset) -> Unit,
    onApplyFilterToAll: (ColorFilterPreset) -> Unit,
    onUpdateClipAdjustments: (String, Float, Float, Float, Float) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    if (selectedClip == null) {
        Text("ফিল্টার ব্যবহার করতে প্রথমে একটি ভিডিও বা ছবি ক্লিপ যোগ করুন।", color = cs.onSurfaceVariant)
        return
    }

    var selectedCategory by remember { mutableStateOf("সব") }
    val categories = listOf("সব", "গ্লো", "নিওন", "সিনেমা")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("কালার ফিল্টার ও টোন", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { onApplyFilterToAll(selectedClip.filter) }) {
                Text("সব ক্লিপে দিন", color = NeonEmerald)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald,
                        selectedLabelColor = Color(0xFF04140B)
                    )
                )
            }
        }

        val filtered = ColorFilterPreset.entries.filter {
            selectedCategory == "সব" || it.category == selectedCategory
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered) { preset ->
                val active = selectedClip.filter == preset
                val swatchColor = when (preset) {
                    ColorFilterPreset.NORMAL -> Color(0xFF8E9AAF)
                    ColorFilterPreset.CINEMA_WARM -> Color(0xFFFF8C42)
                    ColorFilterPreset.COOL_TEAL -> Color(0xFF2EE6D6)
                    ColorFilterPreset.BW_NOIR -> Color(0xFF4B5563)
                    ColorFilterPreset.VIVID -> Color(0xFFE11D74)
                    ColorFilterPreset.VINTAGE -> Color(0xFFD4A373)
                    ColorFilterPreset.SOFT_DREAM -> Color(0xFF9D7BFF)
                    ColorFilterPreset.FIRE_GLOW -> Color(0xFFFF5263)
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onUpdateClipFilter(selectedClip.id, preset) }
                        .testTag("filter_chip_${preset.name.lowercase()}"),
                    color = if (active) swatchColor.copy(alpha = 0.2f) else cs.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        if (active) swatchColor else cs.outline
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                        )
                        Text(
                            text = preset.labelBn,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) swatchColor else cs.onSurface
                        )
                    }
                }
            }
        }

        // Pro Color Adjustments (Brightness, Contrast, Saturation, Vignette)
        var brightness by remember(selectedClip.id, selectedClip.brightness) { mutableFloatStateOf(selectedClip.brightness) }
        var contrast by remember(selectedClip.id, selectedClip.contrast) { mutableFloatStateOf(selectedClip.contrast) }
        var saturation by remember(selectedClip.id, selectedClip.saturation) { mutableFloatStateOf(selectedClip.saturation) }
        var vignette by remember(selectedClip.id, selectedClip.vignette) { mutableFloatStateOf(selectedClip.vignette) }

        Surface(
            color = cs.surfaceVariant.copy(alpha = 0.4f),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("অ্যাডজাস্টমেন্ট (Adjust)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        brightness = 0f; contrast = 1f; saturation = 1f; vignette = 0f
                        onUpdateClipAdjustments(selectedClip.id, 0f, 1f, 1f, 0f)
                    }) {
                        Text("রিসেট", color = NeonEmerald)
                    }
                }

                AdjustmentSliderRow("উজ্জ্বলতা ${(brightness * 100).roundToInt()}", brightness, -0.45f..0.45f, { brightness = it }) {
                    onUpdateClipAdjustments(selectedClip.id, brightness, contrast, saturation, vignette)
                }
                AdjustmentSliderRow("কনট্রাস্ট ${(contrast * 100).roundToInt()}%", contrast, 0.45f..1.8f, { contrast = it }) {
                    onUpdateClipAdjustments(selectedClip.id, brightness, contrast, saturation, vignette)
                }
                AdjustmentSliderRow("স্যাচুরেশন ${(saturation * 100).roundToInt()}%", saturation, 0f..2f, { saturation = it }) {
                    onUpdateClipAdjustments(selectedClip.id, brightness, contrast, saturation, vignette)
                }
                AdjustmentSliderRow("ভিনিয়েট ${(vignette * 100).roundToInt()}%", vignette, 0f..1f, { vignette = it }) {
                    onUpdateClipAdjustments(selectedClip.id, brightness, contrast, saturation, vignette)
                }
            }
        }
    }
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(106.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onCommit,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
        )
    }
}
