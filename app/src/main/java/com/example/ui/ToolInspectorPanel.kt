package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AspectRatioPreset
import com.example.model.CanvasBackgroundMode
import com.example.model.ClipAnimation
import com.example.model.ColorFilterPreset
import com.example.model.OverlayItem
import com.example.model.StickerKind
import com.example.model.VideoClip
import com.example.model.VideoEffectPreset
import com.example.ui.inspector.AnimationToolsSection
import com.example.ui.inspector.AudioToolsSection
import com.example.ui.inspector.CutoutChromaSection
import com.example.ui.inspector.EditorSettingSection
import com.example.ui.inspector.EffectToolsSection
import com.example.ui.inspector.FilterToolsSection
import com.example.ui.inspector.MediaToolsSection
import com.example.ui.inspector.PipToolsSection
import com.example.ui.inspector.StickerGallerySection
import com.example.ui.inspector.TextOverlayDialog
import com.example.ui.inspector.TextOverlayFormResult
import com.example.ui.inspector.TextToolsSection
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.VioletPulse
import com.example.viewmodel.AppSettingsState
import com.example.viewmodel.EditorToolTab
import com.example.viewmodel.EditorUiState

fun EditorToolTab.icon(): ImageVector = when (this) {
    EditorToolTab.MEDIA -> Icons.Default.Movie
    EditorToolTab.AUDIO -> Icons.Default.AudioFile
    EditorToolTab.TEXT -> Icons.Default.TextFields
    EditorToolTab.STICKER -> Icons.Default.EmojiEmotions
    EditorToolTab.EFFECT -> Icons.Default.AutoAwesome
    EditorToolTab.ANIMATION -> Icons.Default.Animation
    EditorToolTab.FILTER -> Icons.Default.FilterVintage
    EditorToolTab.CUTOUT -> Icons.Default.AutoFixHigh
    EditorToolTab.PIP -> Icons.Default.PictureInPictureAlt
    EditorToolTab.SETTING -> Icons.Default.Settings
}

fun EditorToolTab.label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn

fun EditorToolTab.accentColor(): Color = when (this) {
    EditorToolTab.MEDIA -> NeonEmerald
    EditorToolTab.AUDIO -> ElectricCyan
    EditorToolTab.TEXT -> VioletPulse
    EditorToolTab.STICKER -> Color(0xFFFFC857)
    EditorToolTab.EFFECT -> NeonEmerald
    EditorToolTab.ANIMATION -> Color(0xFFF97316)
    EditorToolTab.FILTER -> Color(0xFF38BDF8)
    EditorToolTab.CUTOUT -> Color(0xFF10B981)
    EditorToolTab.PIP -> NeonEmerald
    EditorToolTab.SETTING -> Color(0xFF94A3B8)
}

@Composable
fun StudioSidebarRail(
    activeTab: EditorToolTab,
    isBangla: Boolean,
    onSelectTab: (EditorToolTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .width(74.dp)
            .fillMaxHeight()
            .background(cs.background)
            .border(0.5.dp, cs.outline)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EditorToolTab.entries.forEach { tab ->
            val selected = activeTab == tab
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTab(tab) }
                    .testTag("rail_tab_${tab.name.lowercase()}"),
                color = if (selected) NeonEmerald else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = tab.icon(),
                        contentDescription = tab.label(isBangla),
                        tint = if (selected) Color(0xFF04140B) else cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tab.label(isBangla),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) Color(0xFF04140B) else cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun BottomClipQuickBar(
    hasSelectedClip: Boolean,
    onSplit: () -> Unit,
    onSpeed: () -> Unit,
    onVolume: () -> Unit,
    onAnimation: () -> Unit,
    onCutout: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onCrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.surface)
            .border(0.5.dp, cs.outline)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickBarActionItem(Icons.Default.ContentCut, "স্প্লিট", hasSelectedClip, onSplit, "quick_split_btn")
        QuickBarActionItem(Icons.Default.AutoFixHigh, "কাটআউট", hasSelectedClip, onCutout, "quick_cutout_btn", tint = NeonEmerald)
        QuickBarActionItem(Icons.Default.Speed, "স্পিড", hasSelectedClip, onSpeed, "quick_speed_btn")
        QuickBarActionItem(Icons.AutoMirrored.Filled.VolumeUp, "ভলিউম", hasSelectedClip, onVolume, "quick_volume_btn")
        QuickBarActionItem(Icons.Default.Animation, "অ্যানিমেশন", hasSelectedClip, onAnimation, "quick_anim_btn")
        QuickBarActionItem(Icons.Default.Delete, "ডিলিট", hasSelectedClip, onDelete, "quick_delete_btn", tint = ErrorRed)
        QuickBarActionItem(Icons.Default.ContentCopy, "ডুপ্লিকেট", hasSelectedClip, onDuplicate, "quick_dup_btn")
        QuickBarActionItem(Icons.Default.Crop, "ক্রপ", true, onCrop, "quick_crop_btn")
    }
}

@Composable
private fun QuickBarActionItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) tint else cs.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) tint else cs.onSurfaceVariant.copy(alpha = 0.35f),
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolInspectorPanel(
    state: EditorUiState,
    settings: AppSettingsState,
    showTabStrip: Boolean,
    onSelectTab: (EditorToolTab) -> Unit,
    onAddVideoClick: () -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onMoveClip: (String, Int) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onRotateClip: (String) -> Unit,
    onToggleClipFlipH: (String) -> Unit,
    onFreezeFrame: () -> Unit,
    onExtractAudio: () -> Unit,
    onUpdateClipOpacity: (String, Float) -> Unit,
    onUpdateClipTrim: (String, Long, Long) -> Unit,
    onUpdateClipVolume: (String, Float, Boolean) -> Unit,
    onUpdateClipSpeed: (String, Float) -> Unit,
    onUpdateClipAnimation: (String, ClipAnimation) -> Unit,
    onUpdateClipEffect: (String, VideoEffectPreset) -> Unit,
    onApplyEffectToAll: (VideoEffectPreset) -> Unit,
    onUpdateClipFilter: (String, ColorFilterPreset) -> Unit,
    onApplyFilterToAll: (ColorFilterPreset) -> Unit,
    onUpdateClipAdjustments: (String, Float, Float, Float, Float) -> Unit,
    onUpdateClipCutoutOrChroma: (String, (VideoClip) -> VideoClip) -> Unit,
    onPickClipCutoutBgImage: (String) -> Unit,
    onUpdatePipCutoutOrChroma: (String, (OverlayItem) -> OverlayItem) -> Unit,
    onAddAudioClick: () -> Unit,
    onStartVoiceOver: () -> Unit,
    onStopVoiceOver: () -> Unit,
    onCancelVoiceOver: () -> Unit,
    onSelectAudio: (String) -> Unit,
    onUpdateAudioTrim: (String, Long, Long) -> Unit,
    onUpdateAudioVolume: (String, Float, Boolean) -> Unit,
    onUpdateAudioFades: (String, Long, Long) -> Unit,
    onToggleAudioLoop: (String) -> Unit,
    onDeleteAudio: (String) -> Unit,
    onAddTextOverlay: (TextOverlayFormResult) -> Unit,
    onAddImageOverlayClick: () -> Unit,
    onAddStickerOverlay: (StickerKind) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onUpdateOverlay: (String, (OverlayItem) -> OverlayItem) -> Unit,
    onToggleOverlayFlipH: (String) -> Unit,
    onToggleOverlayFlipV: (String) -> Unit,
    onDeleteOverlay: (String) -> Unit,
    onUpdateProjectTitle: (String) -> Unit,
    onUpdateAspectRatio: (AspectRatioPreset) -> Unit,
    onUpdateCanvasBackground: (CanvasBackgroundMode, Long, Long) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleAutoSave: () -> Unit,
    onToggleWatermark: () -> Unit,
    onToggleNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var showTextOverlayDialog by remember { mutableStateOf(false) }
    var editingOverlay by remember { mutableStateOf<OverlayItem?>(null) }
    var showAllToolsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.surface)
            .border(0.5.dp, cs.outline)
    ) {
        if (showTabStrip) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.background)
                    .padding(vertical = 6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(EditorToolTab.entries) { tab ->
                    val selected = state.activeTab == tab
                    val accent = tab.accentColor()
                    Surface(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("tool_tab_${tab.name.lowercase()}"),
                        color = if (selected) accent.copy(alpha = 0.22f) else cs.surfaceVariant,
                        shape = RoundedCornerShape(11.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selected) accent else cs.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon(),
                                contentDescription = tab.label(settings.isBanglaLanguage),
                                tint = if (selected) accent else cs.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label(settings.isBanglaLanguage),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) accent else cs.onSurface
                            )
                        }
                    }
                }

                item {
                    Surface(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { showAllToolsSheet = true }
                            .testTag("all_tools_button"),
                        color = cs.surfaceVariant,
                        shape = RoundedCornerShape(11.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.GridView, contentDescription = "সব টুলস", tint = NeonEmerald, modifier = Modifier.size(16.dp))
                            Text("সব টুলস", style = MaterialTheme.typography.labelMedium, color = NeonEmerald)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (state.activeTab) {
                EditorToolTab.MEDIA -> MediaToolsSection(
                    project = state.project,
                    selectedClip = state.selectedClip,
                    onAddVideoClick = onAddVideoClick,
                    onMoveClip = onMoveClip,
                    onDuplicateClip = onDuplicateClip,
                    onDeleteClip = onDeleteClip,
                    onRotateClip = onRotateClip,
                    onToggleFlipH = onToggleClipFlipH,
                    onFreezeFrame = onFreezeFrame,
                    onExtractAudio = onExtractAudio,
                    onUpdateClipOpacity = onUpdateClipOpacity,
                    onUpdateClipTrim = onUpdateClipTrim,
                    onUpdateClipVolume = onUpdateClipVolume,
                    onUpdateClipSpeed = onUpdateClipSpeed,
                    onUpdateAspectRatio = onUpdateAspectRatio
                )
                EditorToolTab.AUDIO -> AudioToolsSection(
                    project = state.project,
                    selectedAudio = state.selectedAudio,
                    isRecordingVoiceOver = state.isRecordingVoiceOver,
                    voiceOverElapsedMs = state.voiceOverElapsedMs,
                    onAddAudioClick = onAddAudioClick,
                    onStartVoiceOver = onStartVoiceOver,
                    onStopVoiceOver = onStopVoiceOver,
                    onCancelVoiceOver = onCancelVoiceOver,
                    onSelectAudio = onSelectAudio,
                    onUpdateAudioTrim = onUpdateAudioTrim,
                    onUpdateAudioVolume = onUpdateAudioVolume,
                    onUpdateAudioFades = onUpdateAudioFades,
                    onToggleAudioLoop = onToggleAudioLoop,
                    onDeleteAudio = onDeleteAudio
                )
                EditorToolTab.TEXT -> TextToolsSection(
                    project = state.project,
                    selectedOverlay = state.selectedOverlay,
                    onOpenTextCreator = {
                        editingOverlay = null
                        showTextOverlayDialog = true
                    },
                    onEditTextOverlay = { overlay ->
                        editingOverlay = overlay
                        showTextOverlayDialog = true
                    },
                    onSelectOverlay = onSelectOverlay,
                    onUpdateOverlay = onUpdateOverlay,
                    onToggleOverlayFlipH = onToggleOverlayFlipH,
                    onToggleOverlayFlipV = onToggleOverlayFlipV,
                    onDeleteOverlay = onDeleteOverlay
                )
                EditorToolTab.STICKER -> StickerGallerySection(
                    project = state.project,
                    selectedOverlay = state.selectedOverlay,
                    onAddStickerOverlay = onAddStickerOverlay,
                    onSelectOverlay = onSelectOverlay,
                    onUpdateOverlay = onUpdateOverlay,
                    onToggleOverlayFlipH = onToggleOverlayFlipH,
                    onToggleOverlayFlipV = onToggleOverlayFlipV,
                    onDeleteOverlay = onDeleteOverlay
                )
                EditorToolTab.EFFECT -> EffectToolsSection(
                    selectedClip = state.selectedClip,
                    onUpdateClipEffect = onUpdateClipEffect,
                    onApplyEffectToAll = onApplyEffectToAll
                )
                EditorToolTab.ANIMATION -> AnimationToolsSection(
                    selectedClip = state.selectedClip,
                    selectedOverlay = state.selectedOverlay,
                    onUpdateClipAnimation = onUpdateClipAnimation,
                    onUpdateOverlayAnimation = { id, anim -> onUpdateOverlay(id) { it.copy(animation = anim) } }
                )
                EditorToolTab.FILTER -> FilterToolsSection(
                    selectedClip = state.selectedClip,
                    onUpdateClipFilter = onUpdateClipFilter,
                    onApplyFilterToAll = onApplyFilterToAll,
                    onUpdateClipAdjustments = onUpdateClipAdjustments
                )
                EditorToolTab.CUTOUT -> CutoutChromaSection(
                    selectedClip = state.selectedClip,
                    selectedOverlay = state.selectedOverlay,
                    isProcessingCutout = state.isProcessingCutout,
                    onUpdateClipCutoutOrChroma = onUpdateClipCutoutOrChroma,
                    onPickClipCutoutBgImage = onPickClipCutoutBgImage,
                    onUpdatePipCutoutOrChroma = onUpdatePipCutoutOrChroma
                )
                EditorToolTab.PIP -> PipToolsSection(
                    project = state.project,
                    selectedOverlay = state.selectedOverlay,
                    onAddImageOverlayClick = onAddImageOverlayClick,
                    onSelectOverlay = onSelectOverlay,
                    onUpdateOverlay = onUpdateOverlay,
                    onToggleOverlayFlipH = onToggleOverlayFlipH,
                    onToggleOverlayFlipV = onToggleOverlayFlipV,
                    onDeleteOverlay = onDeleteOverlay
                )
                EditorToolTab.SETTING -> EditorSettingSection(
                    project = state.project,
                    settings = settings,
                    onUpdateTitle = onUpdateProjectTitle,
                    onUpdateAspectRatio = onUpdateAspectRatio,
                    onUpdateCanvasBackground = onUpdateCanvasBackground,
                    onToggleTheme = onToggleTheme,
                    onToggleLanguage = onToggleLanguage,
                    onToggleAutoSave = onToggleAutoSave,
                    onToggleWatermark = onToggleWatermark,
                    onToggleNotifications = onToggleNotifications
                )
            }
        }

        BottomClipQuickBar(
            hasSelectedClip = state.selectedClip != null,
            onSplit = onSplitAtPlayhead,
            onSpeed = { onSelectTab(EditorToolTab.MEDIA) },
            onVolume = { onSelectTab(EditorToolTab.MEDIA) },
            onAnimation = { onSelectTab(EditorToolTab.ANIMATION) },
            onCutout = { onSelectTab(EditorToolTab.CUTOUT) },
            onDelete = { state.selectedClip?.let { onDeleteClip(it.id) } },
            onDuplicate = { state.selectedClip?.let { onDuplicateClip(it.id) } },
            onCrop = { onSelectTab(EditorToolTab.MEDIA) }
        )
    }

    if (showAllToolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAllToolsSheet = false },
            containerColor = cs.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("সব এডিটিং টুলস", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                val quickGrid = listOf(
                    Triple("মিডিয়া", Icons.Default.Movie) { onSelectTab(EditorToolTab.MEDIA) },
                    Triple("স্প্লিট", Icons.Default.ContentCut) { onSplitAtPlayhead() },
                    Triple("কাটআউট", Icons.Default.AutoFixHigh) { onSelectTab(EditorToolTab.CUTOUT) },
                    Triple("রোটেট", Icons.Default.RotateRight) { state.selectedClip?.let { onRotateClip(it.id) } },
                    Triple("অডিও", Icons.Default.AudioFile) { onSelectTab(EditorToolTab.AUDIO) },
                    Triple("টেক্সট", Icons.Default.TextFields) { onSelectTab(EditorToolTab.TEXT) },
                    Triple("স্টিকার", Icons.Default.EmojiEmotions) { onSelectTab(EditorToolTab.STICKER) },
                    Triple("ইফেক্ট", Icons.Default.AutoAwesome) { onSelectTab(EditorToolTab.EFFECT) },
                    Triple("ট্রানজিশন", Icons.Default.Animation) { onSelectTab(EditorToolTab.ANIMATION) },
                    Triple("ফিল্টার", Icons.Default.FilterVintage) { onSelectTab(EditorToolTab.FILTER) },
                    Triple("PIP ছবি", Icons.Default.Image) { onSelectTab(EditorToolTab.PIP) },
                    Triple("সেটিংস", Icons.Default.Settings) { onSelectTab(EditorToolTab.SETTING) }
                )
                quickGrid.chunked(3).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowItems.forEach { (label, icon, act) ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showAllToolsSheet = false; act() },
                                color = cs.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(6.dp)
                                ) {
                                    Icon(icon, contentDescription = label, tint = NeonEmerald, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.height(5.dp))
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurface, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTextOverlayDialog) {
        TextOverlayDialog(
            initialOverlay = editingOverlay,
            onDismiss = { showTextOverlayDialog = false },
            onConfirm = { form ->
                val existing = editingOverlay
                if (existing != null) {
                    onUpdateOverlay(existing.id) {
                        it.copy(
                            text = form.text,
                            textColorArgb = form.textColorArgb,
                            backgroundColorArgb = form.bgColorArgb,
                            fontSizeSp = form.fontSizeSp,
                            animation = form.animation,
                            isBold = form.isBold,
                            isItalic = form.isItalic,
                            isUnderline = form.isUnderline,
                            textAlign = form.textAlign,
                            hasShadow = form.hasShadow,
                            hasGlow = form.hasGlow,
                            glowColorArgb = form.glowColorArgb,
                            glowRadius = form.glowRadius,
                            hasStroke = form.hasStroke,
                            strokeColorArgb = form.strokeColorArgb
                        )
                    }
                } else {
                    onAddTextOverlay(form)
                }
                showTextOverlayDialog = false
            }
        )
    }
}
