package com.example.ui.inspector

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.OverlayBitmapRenderer
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.PipShape
import com.example.model.StickerCategory
import com.example.model.StickerKind
import com.example.model.VideoProject
import com.example.ui.formatTimecode
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonEmerald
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
    onToggleOverlayFlipH: (String) -> Unit,
    onToggleOverlayFlipV: (String) -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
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
                text = "ভিডিওতে বাংলা বা English টাইটেল, গ্লো, শ্যাডো ও যেকোনো কালার টেক্সট যোগ করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }

        if (selectedOverlay != null && selectedOverlay.type == OverlayType.TEXT) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StyleToggleButton(Icons.Default.FormatBold, selectedOverlay.isBold, "Bold") {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(isBold = !it.isBold) }
                    }
                    StyleToggleButton(Icons.Default.FormatItalic, selectedOverlay.isItalic, "Italic") {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(isItalic = !it.isItalic) }
                    }
                    StyleToggleButton(Icons.Default.FormatUnderlined, selectedOverlay.isUnderline, "Underline") {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(isUnderline = !it.isUnderline) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignLeft, selectedOverlay.textAlign == 0, "Left") {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(textAlign = 0) }
                    }
                    StyleToggleButton(Icons.Default.FormatAlignCenter, selectedOverlay.textAlign == 1, "Center") {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(textAlign = 1) }
                    }
                    StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignRight, selectedOverlay.textAlign == 2, "Right") {
                        onUpdateOverlay(selectedOverlay.id) { it.copy(textAlign = 2) }
                    }
                }
            }

            SharedOverlayAdjustmentCard(
                project = project,
                selectedOverlay = selectedOverlay,
                onEditTextOverlay = onEditTextOverlay,
                onUpdateOverlay = onUpdateOverlay,
                onToggleFlipH = { onToggleOverlayFlipH(selectedOverlay.id) },
                onToggleFlipV = { onToggleOverlayFlipV(selectedOverlay.id) },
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
    onToggleOverlayFlipH: (String) -> Unit,
    onToggleOverlayFlipV: (String) -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var selectedCategory by remember { mutableStateOf(StickerCategory.ALL) }

    val filteredStickers = remember(selectedCategory) {
        if (selectedCategory == StickerCategory.ALL) StickerKind.entries
        else StickerKind.entries.filter { it.category == selectedCategory }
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

        filteredStickers.chunked(4).forEach { rowStickers ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowStickers.forEach { kind ->
                    val previewBmp = remember(kind) {
                        OverlayBitmapRenderer.renderStickerThumbnail(context, kind)
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAddStickerOverlay(kind) }
                            .testTag("sticker_chip_${kind.name.lowercase()}"),
                        color = cs.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline)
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
                                color = cs.onSurface,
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
                onToggleFlipH = { onToggleOverlayFlipH(selectedOverlay.id) },
                onToggleFlipV = { onToggleOverlayFlipV(selectedOverlay.id) },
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
    onToggleOverlayFlipH: (String) -> Unit,
    onToggleOverlayFlipV: (String) -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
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
                color = cs.onSurfaceVariant
            )
        }

        if (selectedOverlay != null && selectedOverlay.type == OverlayType.IMAGE) {
            Text("PIP শেপ মাস্ক", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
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

            SharedOverlayAdjustmentCard(
                project = project,
                selectedOverlay = selectedOverlay,
                onEditTextOverlay = {},
                onUpdateOverlay = onUpdateOverlay,
                onToggleFlipH = { onToggleOverlayFlipH(selectedOverlay.id) },
                onToggleFlipV = { onToggleOverlayFlipV(selectedOverlay.id) },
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
    onToggleFlipH: () -> Unit,
    onToggleFlipV: () -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.background,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline),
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
                    text = "ওভারলে কন্ট্রোল (বক্সের কর্নারে ধরে ছোট-বড়/ফ্লিপ)",
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletPulse
                )
                Row {
                    if (selectedOverlay.type == OverlayType.TEXT) {
                        IconButton(
                            onClick = { onEditTextOverlay(selectedOverlay) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "এডিট", tint = cs.onSurface, modifier = Modifier.size(18.dp))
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

            // Flip H / Flip V + Quick Position Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallToolActionButton(
                    icon = Icons.Default.Flip,
                    label = "ফ্লিপ H",
                    tint = if (selectedOverlay.isFlippedH) NeonEmerald else cs.onSurface,
                    onClick = onToggleFlipH
                )
                SmallToolActionButton(
                    icon = Icons.Default.SwapVert,
                    label = "ফ্লিপ V",
                    tint = if (selectedOverlay.isFlippedV) NeonEmerald else cs.onSurface,
                    onClick = onToggleFlipV
                )
                listOf("বাম" to 0.22f, "মাঝে" to 0.5f, "ডান" to 0.78f).forEach { (lbl, nx) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdateOverlay(selectedOverlay.id) { it.copy(centerX = nx) } },
                        color = cs.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                        }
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
                    valueRange = 0.25f..3.0f,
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
                    valueRange = 0.1f..1f,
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
