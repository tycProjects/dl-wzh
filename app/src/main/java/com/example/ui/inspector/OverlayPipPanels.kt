package com.example.ui.inspector

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.OverlayBitmapRenderer
import com.example.model.OverlayAnimation
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.PipShape
import com.example.model.StickerCategory
import com.example.model.StickerKind
import com.example.model.VideoProject
import com.example.ui.formatTimecode
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletPulse
import kotlin.math.roundToInt

@Composable
fun TextToolsSection(
    project: VideoProject,
    selectedOverlay: OverlayItem?,
    onOpenTextCreator: () -> Unit,
    onEditTextOverlay: (OverlayItem) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onUpdateOverlay: (String, (OverlayItem) -> OverlayItem) -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    val textOverlays = project.overlays.filter { it.type == OverlayType.TEXT }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onOpenTextCreator,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_text_overlay_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VioletPulse, contentColor = Color.White)
        ) {
            Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("+ নতুন টেক্সট ওভারলে যোগ করুন", fontWeight = FontWeight.Bold)
        }

        if (textOverlays.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(textOverlays, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == selectedOverlay?.id,
                        onClick = { onSelectOverlay(item.id) },
                        label = { Text(item.text.take(14)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VioletPulse.copy(alpha = 0.25f),
                            selectedLabelColor = VioletPulse
                        )
                    )
                }
            }
        } else {
            Text(
                text = "ভিডিওতে বাংলা বা English টাইটেল, ক্যাপশন বা স্টাইলিশ টেক্সট যোগ করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        if (selectedOverlay != null && selectedOverlay.type == OverlayType.TEXT) {
            // Inline Bold / Italic / Underline & Quick Align controls matching mockup
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StyleToggleButton(
                        icon = Icons.Default.FormatBold,
                        active = selectedOverlay.isBold,
                        desc = "Bold",
                        onClick = { onUpdateOverlay(selectedOverlay.id) { it.copy(isBold = !it.isBold) } }
                    )
                    StyleToggleButton(
                        icon = Icons.Default.FormatItalic,
                        active = selectedOverlay.isItalic,
                        desc = "Italic",
                        onClick = { onUpdateOverlay(selectedOverlay.id) { it.copy(isItalic = !it.isItalic) } }
                    )
                    StyleToggleButton(
                        icon = Icons.Default.FormatUnderlined,
                        active = selectedOverlay.isUnderline,
                        desc = "Underline",
                        onClick = { onUpdateOverlay(selectedOverlay.id) { it.copy(isUnderline = !it.isUnderline) } }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StyleToggleButton(
                        icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                        active = selectedOverlay.textAlign == 0,
                        desc = "Left Align",
                        onClick = { onUpdateOverlay(selectedOverlay.id) { it.copy(textAlign = 0) } }
                    )
                    StyleToggleButton(
                        icon = Icons.Default.FormatAlignCenter,
                        active = selectedOverlay.textAlign == 1,
                        desc = "Center Align",
                        onClick = { onUpdateOverlay(selectedOverlay.id) { it.copy(textAlign = 1) } }
                    )
                    StyleToggleButton(
                        icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                        active = selectedOverlay.textAlign == 2,
                        desc = "Right Align",
                        onClick = { onUpdateOverlay(selectedOverlay.id) { it.copy(textAlign = 2) } }
                    )
                }
            }

            SharedOverlayAdjustmentCard(
                project = project,
                selectedOverlay = selectedOverlay,
                onEditTextOverlay = onEditTextOverlay,
                onUpdateOverlay = onUpdateOverlay,
                onDeleteOverlay = onDeleteOverlay
            )
        }
    }
}

@Composable
fun StickerGallerySection(
    project: VideoProject,
    selectedOverlay: OverlayItem?,
    onAddStickerOverlay: (StickerKind) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onUpdateOverlay: (String, (OverlayItem) -> OverlayItem) -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(StickerCategory.ALL) }

    val filteredStickers = remember(selectedCategory) {
        if (selectedCategory == StickerCategory.ALL) {
            StickerKind.entries
        } else {
            StickerKind.entries.filter { it.category == selectedCategory }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "স্টিকার গ্যালারি (${StickerKind.entries.size}টি) — ট্যাপ করে যোগ করুন",
            style = MaterialTheme.typography.titleSmall
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(StickerCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.labelBn) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonEmerald,
                        selectedLabelColor = Color(0xFF04140B)
                    )
                )
            }
        }

        // 4-column visual sticker grid matching mockup
        filteredStickers.chunked(4).forEach { rowStickers ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowStickers.forEach { kind ->
                    val previewBmp = remember(kind) {
                        OverlayBitmapRenderer.renderStickerBitmap(context, kind)
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAddStickerOverlay(kind) }
                            .testTag("sticker_chip_${kind.name.lowercase()}"),
                        color = ObsidianSurfaceHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = kind.labelBn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                contentScale = ContentScale.Fit
                            )
                            Text(
                                text = kind.labelBn,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(4 - rowStickers.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }

        val stickerOverlays = project.overlays.filter { it.type == OverlayType.STICKER }
        if (stickerOverlays.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stickerOverlays, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == selectedOverlay?.id,
                        onClick = { onSelectOverlay(item.id) },
                        label = { Text(item.stickerKind?.labelBn ?: "স্টিকার") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VioletPulse.copy(alpha = 0.25f),
                            selectedLabelColor = VioletPulse
                        )
                    )
                }
            }
        }

        if (selectedOverlay != null && selectedOverlay.type == OverlayType.STICKER) {
            SharedOverlayAdjustmentCard(
                project = project,
                selectedOverlay = selectedOverlay,
                onEditTextOverlay = {},
                onUpdateOverlay = onUpdateOverlay,
                onDeleteOverlay = onDeleteOverlay
            )
        }
    }
}

@Composable
fun PipToolsSection(
    project: VideoProject,
    selectedOverlay: OverlayItem?,
    onAddImageOverlayClick: () -> Unit,
    onSelectOverlay: (String) -> Unit,
    onUpdateOverlay: (String, (OverlayItem) -> OverlayItem) -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    val pipOverlays = project.overlays.filter { it.type == OverlayType.IMAGE }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onAddImageOverlayClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_image_overlay_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = Color(0xFF04140B))
        ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("+ PIP ছবি যোগ করুন", fontWeight = FontWeight.Bold)
        }

        if (pipOverlays.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pipOverlays, key = { it.id }) { item ->
                    FilterChip(
                        selected = item.id == selectedOverlay?.id,
                        onClick = { onSelectOverlay(item.id) },
                        label = { Text("PIP (${item.pipShape.labelBn})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonEmerald.copy(alpha = 0.22f),
                            selectedLabelColor = NeonEmerald
                        )
                    )
                }
            }
        } else {
            Text(
                text = "ভিডিওর উপরে লোগো বা অতিরিক্ত ছবি (Picture-in-Picture) বসাতে উপরের বাটনে ট্যাপ করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        if (selectedOverlay != null && selectedOverlay.type == OverlayType.IMAGE) {
            Text("PIP শেপ মাস্ক", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PipShape.entries) { shape ->
                    FilterChip(
                        selected = selectedOverlay.pipShape == shape,
                        onClick = { onUpdateOverlay(selectedOverlay.id) { it.copy(pipShape = shape) } },
                        label = { Text(shape.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonEmerald.copy(alpha = 0.22f),
                            selectedLabelColor = NeonEmerald
                        )
                    )
                }
            }

            // Quick position snap buttons matching mockup
            Text("দ্রুত অবস্থান", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("বাম", 0.22f, selectedOverlay.centerY),
                    Triple("মাঝে", 0.5f, 0.5f),
                    Triple("ডান", 0.78f, selectedOverlay.centerY),
                    Triple("উপরে", selectedOverlay.centerX, 0.22f),
                    Triple("নিচে", selectedOverlay.centerX, 0.78f)
                ).forEach { (label, nx, ny) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onUpdateOverlay(selectedOverlay.id) {
                                    it.copy(centerX = nx, centerY = ny)
                                }
                            },
                        color = ObsidianSurfaceHigh,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }

            SharedOverlayAdjustmentCard(
                project = project,
                selectedOverlay = selectedOverlay,
                onEditTextOverlay = {},
                onUpdateOverlay = onUpdateOverlay,
                onDeleteOverlay = onDeleteOverlay
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedOverlayAdjustmentCard(
    project: VideoProject,
    selectedOverlay: OverlayItem,
    onEditTextOverlay: (OverlayItem) -> Unit,
    onUpdateOverlay: (String, (OverlayItem) -> OverlayItem) -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    Surface(
        color = ObsidianBg,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ওভারলে সেটিংস (প্রিভিউতে ড্র্যাগ করে সরান)",
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletPulse
                )
                Row {
                    if (selectedOverlay.type == OverlayType.TEXT) {
                        IconButton(
                            onClick = { onEditTextOverlay(selectedOverlay) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "এডিট", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(
                        onClick = { onDeleteOverlay(selectedOverlay.id) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = ErrorRed, modifier = Modifier.size(18.dp))
                    }
                }
            }

            var scaleVal by remember(selectedOverlay.id, selectedOverlay.scale) {
                mutableFloatStateOf(selectedOverlay.scale)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("সাইজ ${(scaleVal * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(82.dp))
                Slider(
                    value = scaleVal,
                    onValueChange = { scaleVal = it },
                    onValueChangeFinished = {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(scale = scaleVal) }
                    },
                    valueRange = 0.35f..2.2f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = NeonEmerald, activeTrackColor = NeonEmerald)
                )
            }

            var alphaVal by remember(selectedOverlay.id, selectedOverlay.opacity) {
                mutableFloatStateOf(selectedOverlay.opacity)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("অপাসিটি ${(alphaVal * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(86.dp))
                Slider(
                    value = alphaVal,
                    onValueChange = { alphaVal = it },
                    onValueChangeFinished = {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(opacity = alphaVal) }
                    },
                    valueRange = 0.15f..1f,
                    modifier = Modifier.weight(1f)
                )
            }

            var rotVal by remember(selectedOverlay.id, selectedOverlay.rotationDegrees) {
                mutableFloatStateOf(selectedOverlay.rotationDegrees)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("রোটেশন ${rotVal.roundToInt()}°", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(86.dp))
                Slider(
                    value = rotVal,
                    onValueChange = { rotVal = it },
                    onValueChangeFinished = {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(rotationDegrees = rotVal) }
                    },
                    valueRange = -180f..180f,
                    modifier = Modifier.weight(1f)
                )
            }

            val totalDur = project.totalDurationMs.coerceAtLeast(selectedOverlay.endTimeMs).coerceAtLeast(1000L)
            var timingRange by remember(selectedOverlay.id, selectedOverlay.startTimeMs, selectedOverlay.endTimeMs, totalDur) {
                mutableStateOf(
                    selectedOverlay.startTimeMs.toFloat().coerceIn(0f, totalDur.toFloat())..
                        selectedOverlay.endTimeMs.toFloat().coerceIn(0f, totalDur.toFloat())
                )
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("দেখানোর সময়", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${formatTimecode(timingRange.start.toLong())} - ${formatTimecode(timingRange.endInclusive.toLong())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = VioletPulse
                    )
                }
                RangeSlider(
                    value = timingRange,
                    onValueChange = { r ->
                        if (r.endInclusive - r.start >= 400f) timingRange = r
                    },
                    onValueChangeFinished = {
                        onUpdateOverlay(selectedOverlay.id) {
                            it.copy(startTimeMs = timingRange.start.toLong(), endTimeMs = timingRange.endInclusive.toLong())
                        }
                    },
                    valueRange = 0f..totalDur.toFloat()
                )
            }
        }
    }
}

@Composable
private fun StyleToggleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    desc: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (active) NeonEmerald.copy(alpha = 0.25f) else ObsidianSurfaceHigh,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) NeonEmerald else ObsidianBorder
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = if (active) NeonEmerald else Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

data class TextOverlayFormResult(
    val text: String,
    val textColorArgb: Long,
    val bgColorArgb: Long,
    val fontSizeSp: Float,
    val animation: OverlayAnimation,
    val isBold: Boolean,
    val isItalic: Boolean,
    val isUnderline: Boolean,
    val textAlign: Int,
    val hasShadow: Boolean
)

@Composable
fun TextOverlayDialog(
    initialOverlay: OverlayItem?,
    onDismiss: () -> Unit,
    onConfirm: (TextOverlayFormResult) -> Unit
) {
    var text by remember { mutableStateOf(initialOverlay?.text ?: "") }
    var textColor by remember { mutableLongStateOf(initialOverlay?.textColorArgb ?: 0xFFFFFFFF) }
    var bgColor by remember { mutableLongStateOf(initialOverlay?.backgroundColorArgb ?: 0xCC101512) }
    var fontSize by remember { mutableFloatStateOf(initialOverlay?.fontSizeSp ?: 30f) }
    var animation by remember { mutableStateOf(initialOverlay?.animation ?: OverlayAnimation.FADE) }
    var isBold by remember { mutableStateOf(initialOverlay?.isBold ?: true) }
    var isItalic by remember { mutableStateOf(initialOverlay?.isItalic ?: false) }
    var isUnderline by remember { mutableStateOf(initialOverlay?.isUnderline ?: false) }
    var textAlign by remember { mutableIntStateOf(initialOverlay?.textAlign ?: 1) }
    var hasShadow by remember { mutableStateOf(initialOverlay?.hasShadow ?: true) }

    val textColors = listOf(0xFFFFFFFFL, 0xFF00E676L, 0xFFFFC857L, 0xFFFF2E54L, 0xFF2EE6D6L, 0xFF070A08L)
    val bgColors = listOf(0x00000000L, 0xCC101512L, 0xE600E676L, 0xE68B5CF6L, 0xE6FFFFFFL)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Text(if (initialOverlay == null) "টেক্সট ওভারলে যোগ করুন" else "টেক্সট এডিট করুন")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("এখানে লিখুন (বাংলা বা English)") },
                    placeholder = { Text("উদাহরণ: Deshi Edit") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_overlay_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StyleToggleButton(Icons.Default.FormatBold, isBold, "Bold") { isBold = !isBold }
                        StyleToggleButton(Icons.Default.FormatItalic, isItalic, "Italic") { isItalic = !isItalic }
                        StyleToggleButton(Icons.Default.FormatUnderlined, isUnderline, "Underline") { isUnderline = !isUnderline }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignLeft, textAlign == 0, "Left") { textAlign = 0 }
                        StyleToggleButton(Icons.Default.FormatAlignCenter, textAlign == 1, "Center") { textAlign = 1 }
                        StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignRight, textAlign == 2, "Right") { textAlign = 2 }
                    }
                }

                Text("টেক্সটের রঙ", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    textColors.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (textColor == argb) 3.dp else 1.dp,
                                    color = if (textColor == argb) ElectricCyan else ObsidianBorder,
                                    shape = CircleShape
                                )
                                .clickable { textColor = argb }
                        )
                    }
                }

                Text("ব্যাকগ্রাউন্ড বক্স", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bgColors.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (argb == 0L) ObsidianBg else Color(argb))
                                .border(
                                    width = if (bgColor == argb) 3.dp else 1.dp,
                                    color = if (bgColor == argb) ElectricCyan else ObsidianBorder,
                                    shape = CircleShape
                                )
                                .clickable { bgColor = argb },
                            contentAlignment = Alignment.Center
                        ) {
                            if (argb == 0L) {
                                Text("×", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("সাইজ ${fontSize.roundToInt()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(68.dp))
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 18f..54f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("টেক্সট শ্যাডো", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = hasShadow, onCheckedChange = { hasShadow = it })
                }

                Text("অ্যানিমেশন", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OverlayAnimation.entries) { anim ->
                        FilterChip(
                            selected = animation == anim,
                            onClick = { animation = anim },
                            label = { Text(anim.labelBn) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        TextOverlayFormResult(
                            text = text.ifBlank { "Deshi Edit" },
                            textColorArgb = textColor,
                            bgColorArgb = bgColor,
                            fontSizeSp = fontSize,
                            animation = animation,
                            isBold = isBold,
                            isItalic = isItalic,
                            isUnderline = isUnderline,
                            textAlign = textAlign,
                            hasShadow = hasShadow
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_text_overlay_button"),
                colors = ButtonDefaults.buttonColors(containerColor = VioletPulse, contentColor = Color.White)
            ) {
                Text("যোগ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}
