package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalStudioStrings
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.VioletPulse
import com.example.viewmodel.EditorToolTab
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.delay

@Composable
fun EditorScreen(
    projectId: String,
    viewModel: EditorViewModel,
    onOpenCamera: () -> Unit,
    onOpenAiTools: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        viewModel.pausePlayback()
        onBack()
    }

    LaunchedEffect(projectId) {
        if (viewModel.uiState.value.projectId != projectId) {
            viewModel.loadProject(projectId)
        }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val strings = LocalStudioStrings.current
    var showExportDialog by remember { mutableStateOf(false) }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addVisualMedia(uris)
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.addAudioMedia(uri)
    }

    LaunchedEffect(state.statusBanner) {
        if (state.statusBanner != null) {
            delay(2400L)
            viewModel.dismissBanner()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Studio Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = {
                    viewModel.pausePlayback()
                    onBack()
                },
                modifier = Modifier
                    .size(44.dp)
                    .testTag("editor_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.projectTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.document.aspectRatio.label} • ${state.document.fps.label} • Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
            }

            IconButton(
                onClick = { viewModel.undo() },
                enabled = state.canUndo,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("editor_undo_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
            }

            IconButton(
                onClick = { viewModel.redo() },
                enabled = state.canRedo,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("editor_redo_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
            }

            IconButton(
                onClick = {
                    viewModel.pausePlayback()
                    onOpenAiTools()
                },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("editor_ai_button")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI Tools", tint = VioletPulse)
            }

            Button(
                onClick = {
                    viewModel.pausePlayback()
                    viewModel.exportEngine.reset()
                    showExportDialog = true
                },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = Color(0xFF0A0D12)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("editor_export_button")
            ) {
                Text(strings.exportBtn, fontWeight = FontWeight.Bold)
            }
        }

        // Transient status toast banner
        state.statusBanner?.let { banner ->
            Surface(
                color = ElectricCyan.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
        }

        // 2. Live Preview Monitor
        VideoPreviewCanvas(
            document = state.document,
            playheadMs = state.playheadMs,
            isPlaying = state.isPlaying,
            selectedTextId = state.selectedTextId,
            selectedStickerId = state.selectedStickerId,
            onSelectText = { viewModel.selectTextOverlay(it) },
            onMoveText = { id, nx, ny -> viewModel.moveTextOverlay(id, nx, ny) },
            onSelectSticker = { viewModel.selectStickerOverlay(it) },
            onMoveSticker = { id, nx, ny -> viewModel.moveStickerOverlay(id, nx, ny) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // 3. Playback Transport Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    viewModel.pausePlayback()
                    onOpenCamera()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Outlined.Videocam, contentDescription = "Record clip")
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { viewModel.stepFrame(-500L) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "Step back")
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ElectricCyan)
                        .clickable { viewModel.togglePlayback() }
                        .testTag("editor_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = Color(0xFF0A0D12),
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = { viewModel.stepFrame(500L) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = "Step forward")
                }
            }

            IconButton(
                onClick = { viewModel.toggleLoop() },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = "Loop playback",
                    tint = if (state.isLooping) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4. Multi-Track Timeline Workspace
        TimelineWorkspace(
            document = state.document,
            playheadMs = state.playheadMs,
            timelineZoom = state.timelineZoom,
            selectedVideoClipId = state.selectedVideoClipId,
            selectedAudioClipId = state.selectedAudioClipId,
            selectedTextId = state.selectedTextId,
            selectedStickerId = state.selectedStickerId,
            onSeek = { viewModel.seekTo(it) },
            onZoomChange = { viewModel.setTimelineZoom(it) },
            onSelectVideoClip = { viewModel.selectVideoClip(it) },
            onSelectAudioClip = { viewModel.selectAudioClip(it) },
            onSelectText = { viewModel.selectTextOverlay(it) },
            onSelectSticker = { viewModel.selectStickerOverlay(it) },
            onAddMediaClick = {
                visualMediaPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            }
        )

        // 5. Context Tool Inspector Panel
        EditorToolPanels(
            state = state,
            viewModel = viewModel,
            onImportAudioClick = { audioPicker.launch(arrayOf("audio/*")) }
        )

        // 6. Bottom NLE Category Bar
        val tabs = listOf(
            Triple(EditorToolTab.EDIT, strings.editTool, Icons.Outlined.ContentCut),
            Triple(EditorToolTab.AUDIO, strings.audioTool, Icons.Outlined.Audiotrack),
            Triple(EditorToolTab.TEXT, strings.textTool, Icons.Outlined.TextFields),
            Triple(EditorToolTab.STICKERS, strings.stickersTool, Icons.Outlined.EmojiEmotions),
            Triple(EditorToolTab.FILTERS, strings.filtersTool, Icons.Outlined.FilterVintage),
            Triple(EditorToolTab.EFFECTS, strings.effectsTool, Icons.Outlined.AutoFixHigh),
            Triple(EditorToolTab.TRANSITIONS, strings.transitionsTool, Icons.Outlined.Compare),
            Triple(EditorToolTab.ANIMATE, strings.animateTool, Icons.Outlined.Animation),
            Triple(EditorToolTab.MASK, strings.maskTool, Icons.Outlined.Layers),
            Triple(EditorToolTab.CANVAS, strings.canvasTool, Icons.Outlined.AspectRatio)
        )

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(tabs) { (tab, label, icon) ->
                ToolTabChip(
                    icon = icon,
                    label = label,
                    selected = state.activeToolTab == tab,
                    onClick = { viewModel.selectToolTab(tab) },
                    tag = "editor_tab_${tab.name.lowercase()}"
                )
            }
        }
    }

    if (showExportDialog) {
        ExportDialog(
            initialResolution = state.document.resolution,
            initialFps = state.document.fps,
            initialWatermark = state.document.watermarkEnabled,
            exportState = exportState,
            onStartExport = { res, fps, wm ->
                viewModel.exportProjectOffline(res, fps, wm)
            },
            onCancelExport = { viewModel.exportEngine.cancelExport() },
            onDismiss = {
                viewModel.exportEngine.reset()
                showExportDialog = false
            }
        )
    }
}

@Composable
private fun ToolTabChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) ElectricCyan.copy(alpha = 0.18f) else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
