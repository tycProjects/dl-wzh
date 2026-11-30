package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.OverlayType
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.viewmodel.EditorToolTab
import com.example.viewmodel.StudioViewModel

@Composable
fun VideoEditorScreen(
    projectId: String,
    initialTabName: String?,
    viewModel: StudioViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.editorState.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showExportSettings by remember { mutableStateOf(false) }

    LaunchedEffect(projectId, initialTabName) {
        val tab = initialTabName?.let { name ->
            EditorToolTab.entries.firstOrNull { it.name == name }
        }
        viewModel.openProject(projectId, initialTab = tab)
    }

    val player = remember { viewModel.ensurePlayer() }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.releasePlayer()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.pausePlayback()
    }

    BackHandler {
        viewModel.pausePlayback()
        onNavigateBack()
    }

    LaunchedEffect(state.statusMessage, state.playerError) {
        val msg = state.playerError ?: state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addVisualMedia(uris)
        }
    }

    val overlayImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addImageOverlay(uri)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addAudioTrack(uri)
        }
    }

    val launchVisualPicker = {
        visualMediaPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }
    val launchOverlayImagePicker = {
        overlayImagePicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }
    val launchAudioPicker = {
        audioPicker.launch(arrayOf("audio/*"))
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Top Studio Bar matching Deshi Edit mockup
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .border(0.5.dp, ObsidianBorder)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            viewModel.pausePlayback()
                            onNavigateBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "ফিরে যান",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.deshi_edit_icon),
                        contentDescription = null,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                append("Deshi ")
                            }
                            withStyle(SpanStyle(color = NeonEmerald, fontWeight = FontWeight.Bold)) {
                                append("Edit")
                            }
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = state.project.clips.isNotEmpty()) {
                                showExportSettings = true
                            },
                        color = ObsidianSurfaceHigh,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${state.project.exportResolution.label} ▾",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    Button(
                        onClick = { showExportSettings = true },
                        enabled = state.project.clips.isNotEmpty(),
                        modifier = Modifier
                            .height(42.dp)
                            .padding(end = 4.dp)
                            .testTag("export_video_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonEmerald,
                            contentColor = Color(0xFF04140B)
                        )
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("এক্সপোর্ট", fontWeight = FontWeight.Bold)
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val isWide = maxWidth >= 680.dp && maxWidth > maxHeight
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Left Vertical Studio Rail matching tablet mockup
                        StudioSidebarRail(
                            activeTab = state.activeTab,
                            onSelectTab = { viewModel.setActiveTab(it) }
                        )
                        Column(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        ) {
                            VideoPreviewStage(
                                project = state.project,
                                player = player,
                                isPlaying = state.isPlaying,
                                currentPositionMs = state.currentPositionMs,
                                canUndo = state.canUndo,
                                canRedo = state.canRedo,
                                selectedOverlayId = state.selectedOverlayId,
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onUndo = { viewModel.undo() },
                                onRedo = { viewModel.redo() },
                                onAddVideoClick = launchVisualPicker,
                                onSelectOverlay = { overlayId ->
                                    viewModel.selectOverlay(overlayId)
                                    val ov = state.project.overlays.firstOrNull { it.id == overlayId }
                                    viewModel.setActiveTab(
                                        when (ov?.type) {
                                            OverlayType.TEXT -> EditorToolTab.TEXT
                                            OverlayType.IMAGE -> EditorToolTab.PIP
                                            else -> EditorToolTab.STICKER
                                        }
                                    )
                                },
                                onDragOverlay = { id, x, y, commit ->
                                    viewModel.updateOverlayPosition(id, x, y, commit)
                                },
                                modifier = Modifier.weight(0.56f)
                            )
                            MultiTrackTimeline(
                                project = state.project,
                                currentPositionMs = state.currentPositionMs,
                                selectedClipId = state.selectedClipId,
                                selectedAudioId = state.selectedAudioId,
                                selectedOverlayId = state.selectedOverlayId,
                                onSeek = { viewModel.seekTo(it) },
                                onToggleMuteAll = { viewModel.toggleAllClipsMute() },
                                onSelectClip = {
                                    viewModel.selectClip(it)
                                    viewModel.setActiveTab(EditorToolTab.MEDIA)
                                },
                                onSelectAudio = {
                                    viewModel.selectAudio(it)
                                    viewModel.setActiveTab(EditorToolTab.AUDIO)
                                },
                                onSelectOverlay = { overlayId ->
                                    viewModel.selectOverlay(overlayId)
                                    val ov = state.project.overlays.firstOrNull { it.id == overlayId }
                                    viewModel.setActiveTab(
                                        when (ov?.type) {
                                            OverlayType.TEXT -> EditorToolTab.TEXT
                                            OverlayType.IMAGE -> EditorToolTab.PIP
                                            else -> EditorToolTab.STICKER
                                        }
                                    )
                                },
                                onAddClipClick = launchVisualPicker,
                                onAddAudioClick = launchAudioPicker,
                                onAddOverlayClick = { viewModel.setActiveTab(EditorToolTab.TEXT) }
                            )
                        }
                        ToolInspectorPanel(
                            state = state,
                            settings = settings,
                            showTabStrip = false,
                            onSelectTab = { viewModel.setActiveTab(it) },
                            onAddVideoClick = launchVisualPicker,
                            onSplitAtPlayhead = { viewModel.splitSelectedClipAtPlayhead() },
                            onMoveClip = { id, d -> viewModel.moveClip(id, d) },
                            onDuplicateClip = { viewModel.duplicateClip(it) },
                            onDeleteClip = { viewModel.deleteClip(it) },
                            onRotateClip = { viewModel.rotateClip(it) },
                            onUpdateClipTrim = { id, s, e -> viewModel.updateClipTrim(id, s, e) },
                            onUpdateClipVolume = { id, v, m -> viewModel.updateClipVolume(id, v, m) },
                            onUpdateClipSpeed = { id, sp -> viewModel.updateClipSpeed(id, sp) },
                            onUpdateClipAnimation = { id, anim -> viewModel.updateClipAnimation(id, anim) },
                            onUpdateClipEffect = { id, eff -> viewModel.updateClipEffect(id, eff) },
                            onApplyEffectToAll = { viewModel.applyEffectToAllClips(it) },
                            onUpdateClipFilter = { id, flt -> viewModel.updateClipFilter(id, flt) },
                            onApplyFilterToAll = { viewModel.applyFilterToAllClips(it) },
                            onAddAudioClick = launchAudioPicker,
                            onStartVoiceOver = { viewModel.startVoiceOverRecording() },
                            onStopVoiceOver = { viewModel.stopAndAttachVoiceOver() },
                            onCancelVoiceOver = { viewModel.cancelVoiceOverRecording() },
                            onSelectAudio = { viewModel.selectAudio(it) },
                            onUpdateAudioTrim = { id, s, e -> viewModel.updateAudioTrim(id, s, e) },
                            onUpdateAudioVolume = { id, v, m -> viewModel.updateAudioVolume(id, v, m) },
                            onToggleAudioLoop = { viewModel.toggleAudioLoop(it) },
                            onDeleteAudio = { viewModel.deleteAudio(it) },
                            onAddTextOverlay = { form ->
                                viewModel.addTextOverlay(
                                    text = form.text,
                                    textColorArgb = form.textColorArgb,
                                    bgColorArgb = form.bgColorArgb,
                                    fontSizeSp = form.fontSizeSp,
                                    animation = form.animation,
                                    isBold = form.isBold,
                                    isItalic = form.isItalic,
                                    isUnderline = form.isUnderline,
                                    textAlign = form.textAlign,
                                    hasShadow = form.hasShadow
                                )
                            },
                            onAddImageOverlayClick = launchOverlayImagePicker,
                            onAddStickerOverlay = { viewModel.addStickerOverlay(it) },
                            onSelectOverlay = { viewModel.selectOverlay(it) },
                            onUpdateOverlay = { id, tr -> viewModel.updateOverlay(id, tr) },
                            onDeleteOverlay = { viewModel.deleteOverlay(it) },
                            onUpdateProjectTitle = { viewModel.updateProjectTitle(it) },
                            onUpdateAspectRatio = { viewModel.updateAspectRatio(it) },
                            onToggleTheme = { viewModel.toggleTheme() },
                            onToggleLanguage = { viewModel.toggleLanguage() },
                            onToggleAutoSave = { viewModel.toggleAutoSave() },
                            onToggleWatermark = { viewModel.toggleWatermark() },
                            onToggleNotifications = { viewModel.toggleNotifications() },
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        VideoPreviewStage(
                            project = state.project,
                            player = player,
                            isPlaying = state.isPlaying,
                            currentPositionMs = state.currentPositionMs,
                            canUndo = state.canUndo,
                            canRedo = state.canRedo,
                            selectedOverlayId = state.selectedOverlayId,
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() },
                            onAddVideoClick = launchVisualPicker,
                            onSelectOverlay = { overlayId ->
                                viewModel.selectOverlay(overlayId)
                                val ov = state.project.overlays.firstOrNull { it.id == overlayId }
                                viewModel.setActiveTab(
                                    when (ov?.type) {
                                        OverlayType.TEXT -> EditorToolTab.TEXT
                                        OverlayType.IMAGE -> EditorToolTab.PIP
                                        else -> EditorToolTab.STICKER
                                    }
                                )
                            },
                            onDragOverlay = { id, x, y, commit ->
                                viewModel.updateOverlayPosition(id, x, y, commit)
                            },
                            modifier = Modifier.weight(0.39f)
                        )
                        MultiTrackTimeline(
                            project = state.project,
                            currentPositionMs = state.currentPositionMs,
                            selectedClipId = state.selectedClipId,
                            selectedAudioId = state.selectedAudioId,
                            selectedOverlayId = state.selectedOverlayId,
                            onSeek = { viewModel.seekTo(it) },
                            onToggleMuteAll = { viewModel.toggleAllClipsMute() },
                            onSelectClip = {
                                viewModel.selectClip(it)
                                viewModel.setActiveTab(EditorToolTab.MEDIA)
                            },
                            onSelectAudio = {
                                viewModel.selectAudio(it)
                                viewModel.setActiveTab(EditorToolTab.AUDIO)
                            },
                            onSelectOverlay = { overlayId ->
                                viewModel.selectOverlay(overlayId)
                                val ov = state.project.overlays.firstOrNull { it.id == overlayId }
                                viewModel.setActiveTab(
                                    when (ov?.type) {
                                        OverlayType.TEXT -> EditorToolTab.TEXT
                                        OverlayType.IMAGE -> EditorToolTab.PIP
                                        else -> EditorToolTab.STICKER
                                    }
                                )
                            },
                            onAddClipClick = launchVisualPicker,
                            onAddAudioClick = launchAudioPicker,
                            onAddOverlayClick = { viewModel.setActiveTab(EditorToolTab.TEXT) }
                        )
                        ToolInspectorPanel(
                            state = state,
                            settings = settings,
                            showTabStrip = true,
                            onSelectTab = { viewModel.setActiveTab(it) },
                            onAddVideoClick = launchVisualPicker,
                            onSplitAtPlayhead = { viewModel.splitSelectedClipAtPlayhead() },
                            onMoveClip = { id, d -> viewModel.moveClip(id, d) },
                            onDuplicateClip = { viewModel.duplicateClip(it) },
                            onDeleteClip = { viewModel.deleteClip(it) },
                            onRotateClip = { viewModel.rotateClip(it) },
                            onUpdateClipTrim = { id, s, e -> viewModel.updateClipTrim(id, s, e) },
                            onUpdateClipVolume = { id, v, m -> viewModel.updateClipVolume(id, v, m) },
                            onUpdateClipSpeed = { id, sp -> viewModel.updateClipSpeed(id, sp) },
                            onUpdateClipAnimation = { id, anim -> viewModel.updateClipAnimation(id, anim) },
                            onUpdateClipEffect = { id, eff -> viewModel.updateClipEffect(id, eff) },
                            onApplyEffectToAll = { viewModel.applyEffectToAllClips(it) },
                            onUpdateClipFilter = { id, flt -> viewModel.updateClipFilter(id, flt) },
                            onApplyFilterToAll = { viewModel.applyFilterToAllClips(it) },
                            onAddAudioClick = launchAudioPicker,
                            onStartVoiceOver = { viewModel.startVoiceOverRecording() },
                            onStopVoiceOver = { viewModel.stopAndAttachVoiceOver() },
                            onCancelVoiceOver = { viewModel.cancelVoiceOverRecording() },
                            onSelectAudio = { viewModel.selectAudio(it) },
                            onUpdateAudioTrim = { id, s, e -> viewModel.updateAudioTrim(id, s, e) },
                            onUpdateAudioVolume = { id, v, m -> viewModel.updateAudioVolume(id, v, m) },
                            onToggleAudioLoop = { viewModel.toggleAudioLoop(it) },
                            onDeleteAudio = { viewModel.deleteAudio(it) },
                            onAddTextOverlay = { form ->
                                viewModel.addTextOverlay(
                                    text = form.text,
                                    textColorArgb = form.textColorArgb,
                                    bgColorArgb = form.bgColorArgb,
                                    fontSizeSp = form.fontSizeSp,
                                    animation = form.animation,
                                    isBold = form.isBold,
                                    isItalic = form.isItalic,
                                    isUnderline = form.isUnderline,
                                    textAlign = form.textAlign,
                                    hasShadow = form.hasShadow
                                )
                            },
                            onAddImageOverlayClick = launchOverlayImagePicker,
                            onAddStickerOverlay = { viewModel.addStickerOverlay(it) },
                            onSelectOverlay = { viewModel.selectOverlay(it) },
                            onUpdateOverlay = { id, tr -> viewModel.updateOverlay(id, tr) },
                            onDeleteOverlay = { viewModel.deleteOverlay(it) },
                            onUpdateProjectTitle = { viewModel.updateProjectTitle(it) },
                            onUpdateAspectRatio = { viewModel.updateAspectRatio(it) },
                            onToggleTheme = { viewModel.toggleTheme() },
                            onToggleLanguage = { viewModel.toggleLanguage() },
                            onToggleAutoSave = { viewModel.toggleAutoSave() },
                            onToggleWatermark = { viewModel.toggleWatermark() },
                            onToggleNotifications = { viewModel.toggleNotifications() },
                            modifier = Modifier.weight(0.61f)
                        )
                    }
                }

                if (state.isImporting) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x99070A08)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ObsidianBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = NeonEmerald,
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 3.dp
                                )
                                Text("মিডিয়া প্রসেস হচ্ছে...", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportSettings) {
        ExportSettingsDialog(
            project = state.project,
            onSelectResolution = { viewModel.updateExportResolution(it) },
            onSelectFrameRate = { viewModel.updateExportFrameRate(it) },
            onSelectBitrate = { viewModel.updateExportBitrate(it) },
            onToggleWatermark = { viewModel.toggleWatermark() },
            onStartExport = {
                showExportSettings = false
                viewModel.startExport()
            },
            onDismiss = { showExportSettings = false }
        )
    }

    ExportDialog(
        exportState = state.exportState,
        mediaHelper = viewModel.mediaHelper,
        onCancelExport = { viewModel.cancelExport() },
        onDismiss = { viewModel.dismissExportState() }
    )
}
