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
    var pendingCutoutBgClipId by remember { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(projectId, initialTabName) {
        val tab = initialTabName?.let { name ->
            EditorToolTab.entries.firstOrNull { it.name == name }
        }
        viewModel.openProject(projectId, initialTab = tab)
    }

    val player = remember { viewModel.ensurePlayer() }

    DisposableEffect(Unit) {
        onDispose { viewModel.releasePlayer() }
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

    // Safe pickers with OpenDocument fallback so missing Photo Picker Activity never crashes
    val fallbackVisualPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addVisualMedia(uris)
    }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addVisualMedia(uris)
    }

    val fallbackSingleImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val bgClipId = pendingCutoutBgClipId
        pendingCutoutBgClipId = null
        if (uri != null) {
            if (bgClipId != null) viewModel.setClipCutoutBgImage(bgClipId, uri)
            else viewModel.addImageOverlay(uri)
        }
    }

    val overlayImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val bgClipId = pendingCutoutBgClipId
        pendingCutoutBgClipId = null
        if (uri != null) {
            if (bgClipId != null) viewModel.setClipCutoutBgImage(bgClipId, uri)
            else viewModel.addImageOverlay(uri)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.addAudioTrack(uri)
    }

    val launchVisualPicker: () -> Unit = {
        try {
            visualMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        } catch (_: Throwable) {
            try {
                fallbackVisualPicker.launch(arrayOf("video/*", "image/*"))
            } catch (_: Throwable) {
                viewModel.showMessage("মিডিয়া পিকার খোলা যায়নি")
            }
        }
    }

    val launchSingleImagePicker: (String?) -> Unit = { bgClipId ->
        pendingCutoutBgClipId = bgClipId
        try {
            overlayImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: Throwable) {
            try {
                fallbackSingleImagePicker.launch(arrayOf("image/*"))
            } catch (_: Throwable) {
                pendingCutoutBgClipId = null
                viewModel.showMessage("ছবি পিকার খোলা যায়নি")
            }
        }
    }

    val launchAudioPicker: () -> Unit = {
        try {
            audioPicker.launch(arrayOf("audio/*"))
        } catch (_: Throwable) {
            viewModel.showMessage("অডিও পিকার খোলা যায়নি")
        }
    }

    val selectOverlayAndTab: (String) -> Unit = { overlayId ->
        viewModel.selectOverlay(overlayId)
        val ov = state.project.overlays.firstOrNull { it.id == overlayId }
        viewModel.setActiveTab(
            when (ov?.type) {
                OverlayType.TEXT -> EditorToolTab.TEXT
                OverlayType.IMAGE -> EditorToolTab.PIP
                else -> EditorToolTab.STICKER
            }
        )
    }

    @Composable
    fun PreviewSection(modifier: Modifier) {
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
            onSelectOverlay = selectOverlayAndTab,
            onTransformOverlay = { id, x, y, sc, rot, commit ->
                viewModel.updateOverlayTransform(id, x, y, sc, rot, commit)
            },
            onToggleOverlayFlipH = { viewModel.toggleOverlayFlipH(it) },
            onToggleOverlayFlipV = { viewModel.toggleOverlayFlipV(it) },
            onDeleteOverlay = { viewModel.deleteOverlay(it) },
            modifier = modifier
        )
    }

    @Composable
    fun TimelineSection() {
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
            onDragClipTrim = { id, start, end, commit ->
                viewModel.updateClipTrim(id, start, end, rebuildNow = commit)
            },
            onSelectAudio = {
                viewModel.selectAudio(it)
                viewModel.setActiveTab(EditorToolTab.AUDIO)
            },
            onSelectOverlay = selectOverlayAndTab,
            onAddClipClick = launchVisualPicker,
            onAddAudioClick = launchAudioPicker,
            onAddOverlayClick = { viewModel.setActiveTab(EditorToolTab.TEXT) }
        )
    }

    @Composable
    fun InspectorSection(showTabStrip: Boolean, modifier: Modifier) {
        ToolInspectorPanel(
            state = state,
            settings = settings,
            showTabStrip = showTabStrip,
            onSelectTab = { viewModel.setActiveTab(it) },
            onAddVideoClick = launchVisualPicker,
            onSplitAtPlayhead = { viewModel.splitSelectedClipAtPlayhead() },
            onMoveClip = { id, d -> viewModel.moveClip(id, d) },
            onDuplicateClip = { viewModel.duplicateClip(it) },
            onDeleteClip = { viewModel.deleteClip(it) },
            onRotateClip = { viewModel.rotateClip(it) },
            onToggleClipFlipH = { viewModel.toggleClipFlipH(it) },
            onFreezeFrame = { viewModel.createFreezeFrameAtPlayhead() },
            onExtractAudio = { viewModel.extractAudioFromSelectedClip() },
            onUpdateClipOpacity = { id, op -> viewModel.updateClipOpacity(id, op) },
            onUpdateClipTrim = { id, s, e -> viewModel.updateClipTrim(id, s, e, rebuildNow = true) },
            onUpdateClipVolume = { id, v, m -> viewModel.updateClipVolume(id, v, m) },
            onUpdateClipSpeed = { id, sp -> viewModel.updateClipSpeed(id, sp) },
            onUpdateClipAnimation = { id, anim -> viewModel.updateClipAnimation(id, anim) },
            onUpdateClipEffect = { id, eff -> viewModel.updateClipEffect(id, eff) },
            onApplyEffectToAll = { viewModel.applyEffectToAllClips(it) },
            onUpdateClipFilter = { id, flt -> viewModel.updateClipFilter(id, flt) },
            onApplyFilterToAll = { viewModel.applyFilterToAllClips(it) },
            onUpdateClipAdjustments = { id, b, c, s, v -> viewModel.updateClipAdjustments(id, b, c, s, v) },
            onUpdateClipCutoutOrChroma = { id, tr -> viewModel.updateClipCutoutOrChroma(id, tr) },
            onPickClipCutoutBgImage = { clipId -> launchSingleImagePicker(clipId) },
            onUpdatePipCutoutOrChroma = { id, tr -> viewModel.updatePipCutoutOrChroma(id, tr) },
            onAddAudioClick = launchAudioPicker,
            onStartVoiceOver = { viewModel.startVoiceOverRecording() },
            onStopVoiceOver = { viewModel.stopAndAttachVoiceOver() },
            onCancelVoiceOver = { viewModel.cancelVoiceOverRecording() },
            onSelectAudio = { viewModel.selectAudio(it) },
            onUpdateAudioTrim = { id, s, e -> viewModel.updateAudioTrim(id, s, e) },
            onUpdateAudioVolume = { id, v, m -> viewModel.updateAudioVolume(id, v, m) },
            onUpdateAudioFades = { id, fi, fo -> viewModel.updateAudioFades(id, fi, fo) },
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
                    hasShadow = form.hasShadow,
                    hasGlow = form.hasGlow,
                    glowColorArgb = form.glowColorArgb,
                    glowRadius = form.glowRadius,
                    hasStroke = form.hasStroke,
                    strokeColorArgb = form.strokeColorArgb
                )
            },
            onAddImageOverlayClick = { launchSingleImagePicker(null) },
            onAddStickerOverlay = { viewModel.addStickerOverlay(it) },
            onSelectOverlay = { viewModel.selectOverlay(it) },
            onUpdateOverlay = { id, tr -> viewModel.updateOverlay(id, tr) },
            onToggleOverlayFlipH = { viewModel.toggleOverlayFlipH(it) },
            onToggleOverlayFlipV = { viewModel.toggleOverlayFlipV(it) },
            onDeleteOverlay = { viewModel.deleteOverlay(it) },
            onUpdateProjectTitle = { viewModel.updateProjectTitle(it) },
            onUpdateAspectRatio = { viewModel.updateAspectRatio(it) },
            onUpdateCanvasBackground = { mode, c1, c2 -> viewModel.updateCanvasBackground(mode, c1, c2) },
            onToggleTheme = { viewModel.toggleTheme() },
            onToggleLanguage = { viewModel.toggleLanguage() },
            onToggleAutoSave = { viewModel.toggleAutoSave() },
            onToggleWatermark = { viewModel.toggleWatermark() },
            onToggleNotifications = { viewModel.toggleNotifications() },
            modifier = modifier
        )
    }

    Scaffold(
        containerColor = cs.background,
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
            // Top Studio Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surface)
                    .border(0.5.dp, cs.outline)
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
                            tint = cs.onSurface,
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
                            withStyle(SpanStyle(color = cs.onSurface, fontWeight = FontWeight.Bold)) {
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
                            .clickable(enabled = state.project.clips.isNotEmpty()) { showExportSettings = true },
                        color = cs.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${state.project.exportResolution.label} • ${state.project.exportFrameRate.fps} ▾",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurface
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
                        StudioSidebarRail(
                            activeTab = state.activeTab,
                            isBangla = settings.isBanglaLanguage,
                            onSelectTab = { viewModel.setActiveTab(it) }
                        )
                        Column(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        ) {
                            PreviewSection(modifier = Modifier.weight(0.56f))
                            TimelineSection()
                        }
                        InspectorSection(
                            showTabStrip = false,
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        PreviewSection(modifier = Modifier.weight(0.39f))
                        TimelineSection()
                        InspectorSection(
                            showTabStrip = true,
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
                            color = cs.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, cs.outline)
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
