package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.VideoDraftEntity
import com.example.data.model.EthioCategories
import com.example.data.model.EthioLanguages
import com.example.data.model.VideoFilterPreset
import com.example.domain.VideoMetadataExtractor
import com.example.ui.theme.AddisGold
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.HabeshaCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.EthioTikViewModel
import java.io.File
import kotlinx.coroutines.delay

@Composable
fun CreateStudioScreen(
    viewModel: EthioTikViewModel,
    onPublishedNavigateFeed: () -> Unit,
) {
    val context = LocalContext.current
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val sounds by viewModel.sounds.collectAsStateWithLifecycle()
    val uploadState by viewModel.uploadState.collectAsStateWithLifecycle()
    val activeDraft by viewModel.activeDraftForEditor.collectAsStateWithLifecycle()
    val preselectedSound by viewModel.selectedSoundForCreate.collectAsStateWithLifecycle()

    // 0 = Record CameraX, 1 = Editor & Publish, 2 = Local Drafts
    var selectedTab by remember { mutableIntStateOf(if (activeDraft != null) 1 else 0) }

    // Editor state
    var activeDraftId by remember { mutableLongStateOf(0L) }
    var videoUriString by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var hashtagsRaw by remember { mutableStateOf("#ethiotik #addis") }
    var selectedCategory by remember { mutableStateOf("Music") }
    var selectedLanguage by remember { mutableStateOf("am") }
    var selectedFilter by remember { mutableStateOf(VideoFilterPreset.ORIGINAL) }
    var selectedSoundId by remember { mutableStateOf("") }
    var selectedSoundTitle by remember { mutableStateOf("Original Sound") }
    var visibility by remember { mutableStateOf("public") }
    var durationSec by remember { mutableLongStateOf(15L) }
    var resolution by remember { mutableStateOf("1080x1920") }
    var trimRange by remember { mutableStateOf(0f..15f) }
    var thumbnailBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(activeDraft) {
        activeDraft?.let { draft ->
            activeDraftId = draft.id
            videoUriString = draft.localVideoUri
            caption = draft.caption
            hashtagsRaw = draft.hashtagsCsv
            selectedCategory = draft.category
            selectedLanguage = draft.language
            selectedSoundId = draft.soundId
            selectedSoundTitle = draft.soundTitle
            selectedFilter = VideoFilterPreset.entries.firstOrNull {
                it.displayName.equals(draft.filterName, ignoreCase = true)
            } ?: VideoFilterPreset.ORIGINAL
            durationSec = draft.durationSec.coerceAtLeast(1L)
            resolution = draft.resolution
            visibility = draft.visibility
            trimRange = (draft.trimStartMs / 1000f)..(draft.trimEndMs / 1000f).coerceAtLeast(1f)
            selectedTab = 1
        }
    }

    LaunchedEffect(preselectedSound) {
        preselectedSound?.let { sound ->
            selectedSoundId = sound.id
            selectedSoundTitle = "${sound.title} - ${sound.artist}"
        }
    }

    // Automatically inspect local file/content URI metadata & extract thumbnail
    LaunchedEffect(videoUriString) {
        if (videoUriString.startsWith("content://") || videoUriString.startsWith("file://")) {
            val meta = VideoMetadataExtractor.extract(context, Uri.parse(videoUriString))
            durationSec = meta.durationSec
            resolution = meta.resolutionLabel
            trimRange = 0f..meta.durationSec.toFloat().coerceAtLeast(1f)
            thumbnailBitmap = meta.thumbnail
        } else {
            thumbnailBitmap = null
        }
    }

    // Zero-permission Google Play compliant Android Photo Picker (VideoOnly)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                videoUriString = uri.toString()
                selectedTab = 1
            }
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding(),
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = EthioEmerald,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Camera") },
                icon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("create_tab_camera"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Edit & Post") },
                icon = { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("create_tab_editor"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Drafts (${drafts.size})") },
                icon = { Icon(Icons.Filled.Drafts, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("create_tab_drafts"),
            )
        }

        when (selectedTab) {
            0 -> CameraRecorderPane(
                selectedFilter = selectedFilter,
                onSelectFilter = { selectedFilter = it },
                onPickFromGallery = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                    )
                },
                onVideoRecorded = { uri ->
                    videoUriString = uri.toString()
                    selectedTab = 1
                },
                onGoToUrlEditor = { selectedTab = 1 },
            )

            1 -> VideoEditorPublishPane(
                videoUriString = videoUriString,
                onVideoUriChange = { videoUriString = it },
                thumbnailBitmap = thumbnailBitmap,
                caption = caption,
                onCaptionChange = { if (it.length <= 500) caption = it },
                hashtagsRaw = hashtagsRaw,
                onHashtagsChange = { hashtagsRaw = it },
                selectedCategory = selectedCategory,
                onCategoryChange = { selectedCategory = it },
                selectedLanguage = selectedLanguage,
                onLanguageChange = { selectedLanguage = it },
                selectedFilter = selectedFilter,
                onFilterChange = { selectedFilter = it },
                selectedSoundTitle = selectedSoundTitle,
                sounds = sounds,
                onPickSound = { s ->
                    selectedSoundId = s.id
                    selectedSoundTitle = "${s.title} - ${s.artist}"
                },
                visibility = visibility,
                onVisibilityChange = { visibility = it },
                durationSec = durationSec,
                resolution = resolution,
                trimRange = trimRange,
                onTrimChange = { trimRange = it },
                uploadActive = uploadState.active,
                uploadProgress = uploadState.progress,
                uploadStatus = uploadState.statusLabel,
                onCancelUpload = { viewModel.cancelUpload() },
                onPickFromGallery = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                    )
                },
                onSaveDraft = {
                    viewModel.saveDraft(
                        draftId = activeDraftId,
                        localVideoUri = videoUriString,
                        caption = caption,
                        hashtagsRaw = hashtagsRaw,
                        category = selectedCategory,
                        language = selectedLanguage,
                        soundId = selectedSoundId,
                        soundTitle = selectedSoundTitle,
                        filterName = selectedFilter.displayName,
                        trimStartMs = (trimRange.start * 1000f).toLong(),
                        trimEndMs = (trimRange.endInclusive * 1000f).toLong(),
                        durationSec = durationSec,
                        resolution = resolution,
                        visibility = visibility,
                    ) {
                        selectedTab = 2
                    }
                },
                onPublish = {
                    val trimmedDur = (trimRange.endInclusive - trimRange.start).toLong().coerceAtLeast(1L)
                    viewModel.publishVideoWithProgress(
                        caption = caption,
                        videoUrl = videoUriString,
                        hashtagsRaw = hashtagsRaw,
                        category = selectedCategory,
                        language = selectedLanguage,
                        soundId = selectedSoundId,
                        soundTitle = selectedSoundTitle,
                        filterName = selectedFilter.displayName,
                        durationSec = trimmedDur,
                        resolution = resolution,
                        visibility = visibility,
                        draftIdToDelete = activeDraftId.takeIf { it > 0L },
                        onPublished = {
                            activeDraftId = 0L
                            videoUriString = ""
                            caption = ""
                            onPublishedNavigateFeed()
                        },
                    )
                },
            )

            2 -> DraftsListPane(
                drafts = drafts,
                onOpenDraft = { draft ->
                    viewModel.setDraftForEditor(draft)
                    selectedTab = 1
                },
                onDeleteDraft = { draft -> viewModel.deleteDraft(draft.id) },
            )
        }
    }
}

@Composable
private fun CameraRecorderPane(
    selectedFilter: VideoFilterPreset,
    onSelectFilter: (VideoFilterPreset) -> Unit,
    onPickFromGallery: () -> Unit,
    onVideoRecorded: (Uri) -> Unit,
    onGoToUrlEditor: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var useFrontCamera by remember { mutableStateOf(false) }
    var maxDurationSec by remember { mutableIntStateOf(60) }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    val previewView = remember { PreviewView(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasCameraPerm = grants[Manifest.permission.CAMERA] == true &&
            grants[Manifest.permission.RECORD_AUDIO] == true
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            elapsedSec = 0
            while (isRecording && elapsedSec < maxDurationSec) {
                delay(1000L)
                elapsedSec += 1
            }
            if (isRecording) {
                activeRecording?.stop()
                isRecording = false
            }
        }
    }

    DisposableEffect(hasCameraPerm, useFrontCamera, lifecycleOwner) {
        if (!hasCameraPerm) return@DisposableEffect onDispose {}
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build()
                val vc = VideoCapture.withOutput(recorder)
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                videoCapture = vc
                cameraError = null
            } catch (e: Exception) {
                Log.w("CreateStudio", "CameraX bind error", e)
                cameraError = e.localizedMessage ?: "Camera unavailable on this device."
            }
        }, executor)

        onDispose {
            activeRecording?.stop()
            try {
                providerFuture.get().unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!hasCameraPerm) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = null,
                    tint = EthioEmerald,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Enable Camera & Microphone",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Grant Camera and Audio permissions to record short videos directly, or pick an existing clip from your gallery without extra storage permissions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EthioEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("request_camera_permission_button"),
                ) {
                    Text("Allow Camera & Mic", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPickFromGallery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_video_gallery_button"),
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Video from Gallery")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onGoToUrlEditor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Publish HLS / MP4 Stream URL")
                }
            }
        } else {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )

            // Live visual filter overlay
            if (selectedFilter != VideoFilterPreset.ORIGINAL) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(selectedFilter.tintArgb).copy(alpha = selectedFilter.overlayAlpha)),
                )
            }

            if (cameraError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(cameraError ?: "Camera unavailable", style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onPickFromGallery) { Text("Pick from Gallery Instead") }
                    }
                }
            }

            // Top Controls: Timer Limit + Flip Camera
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 60, 180).forEach { limit ->
                        Surface(
                            onClick = { if (!isRecording) maxDurationSec = limit },
                            shape = RoundedCornerShape(16.dp),
                            color = if (maxDurationSec == limit) EthioEmerald else Color.Black.copy(alpha = 0.55f),
                        ) {
                            Text(
                                text = if (limit == 180) "3m" else "${limit}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (maxDurationSec == limit) MaterialTheme.colorScheme.onPrimary else Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                if (isRecording) {
                    Surface(color = HabeshaCrimson, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = "REC ${elapsedSec}s / ${maxDurationSec}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                IconButton(
                    onClick = { if (!isRecording) useFrontCamera = !useFrontCamera },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                ) {
                    Icon(Icons.Filled.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                }
            }

            // Bottom Filter Strip + Shutter Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoFilterPreset.entries) { preset ->
                        FilterChip(
                            selected = selectedFilter == preset,
                            onClick = { onSelectFilter(preset) },
                            label = { Text(preset.displayName, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onPickFromGallery,
                        modifier = Modifier.testTag("camera_gallery_button"),
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }

                    // Shutter Button
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .border(4.dp, Color.White, CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) HabeshaCrimson else EthioEmerald)
                            .clickable {
                                if (isRecording) {
                                    activeRecording?.stop()
                                    isRecording = false
                                } else {
                                    val vc = videoCapture ?: return@clickable
                                    val dir = File(context.cacheDir, "recordings").apply { mkdirs() }
                                    val outFile = File(dir, "ethiotik_${System.currentTimeMillis()}.mp4")
                                    val outputOptions = FileOutputOptions.Builder(outFile).build()
                                    try {
                                        val pending = vc.output.prepareRecording(context, outputOptions)
                                        val withAudio = if (
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                            PackageManager.PERMISSION_GRANTED
                                        ) {
                                            pending.withAudioEnabled()
                                        } else {
                                            pending
                                        }
                                        activeRecording = withAudio.start(ContextCompat.getMainExecutor(context)) { event ->
                                            when (event) {
                                                is VideoRecordEvent.Start -> isRecording = true
                                                is VideoRecordEvent.Finalize -> {
                                                    isRecording = false
                                                    if (!event.hasError()) {
                                                        onVideoRecorded(Uri.fromFile(outFile))
                                                    } else {
                                                        cameraError = "Recording error code ${event.error}"
                                                    }
                                                }
                                            }
                                        }
                                    } catch (e: Exception) {
                                        cameraError = e.localizedMessage
                                    }
                                }
                            }
                            .testTag("camera_record_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                            contentDescription = if (isRecording) "Stop recording" else "Start recording",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    OutlinedButton(onClick = onGoToUrlEditor) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("URL")
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoEditorPublishPane(
    videoUriString: String,
    onVideoUriChange: (String) -> Unit,
    thumbnailBitmap: Bitmap?,
    caption: String,
    onCaptionChange: (String) -> Unit,
    hashtagsRaw: String,
    onHashtagsChange: (String) -> Unit,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    selectedLanguage: String,
    onLanguageChange: (String) -> Unit,
    selectedFilter: VideoFilterPreset,
    onFilterChange: (VideoFilterPreset) -> Unit,
    selectedSoundTitle: String,
    sounds: List<com.example.data.model.SoundTrack>,
    onPickSound: (com.example.data.model.SoundTrack) -> Unit,
    visibility: String,
    onVisibilityChange: (String) -> Unit,
    durationSec: Long,
    resolution: String,
    trimRange: ClosedFloatingPointRange<Float>,
    onTrimChange: (ClosedFloatingPointRange<Float>) -> Unit,
    uploadActive: Boolean,
    uploadProgress: Float,
    uploadStatus: String,
    onCancelUpload: () -> Unit,
    onPickFromGallery: () -> Unit,
    onSaveDraft: () -> Unit,
    onPublish: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Upload progress banner with cancellation
        if (uploadActive) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(uploadStatus, style = MaterialTheme.typography.titleSmall)
                            IconButton(onClick = onCancelUpload, modifier = Modifier.testTag("cancel_upload_button")) {
                                Icon(Icons.Filled.Cancel, contentDescription = "Cancel upload", tint = HabeshaCrimson)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            color = EthioEmerald,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Video Source Preview & Metadata
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 72.dp, height = 104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianVoid),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumbnailBitmap != null) {
                            Image(
                                bitmap = thumbnailBitmap.asImageBitmap(),
                                contentDescription = "Video thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = EthioEmerald)
                        }
                        if (selectedFilter != VideoFilterPreset.ORIGINAL) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(selectedFilter.tintArgb).copy(alpha = selectedFilter.overlayAlpha)),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Video Source & Metadata", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Resolution: $resolution • Duration: ${durationSec}s • Filter: ${selectedFilter.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AddisGold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onPickFromGallery,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Pick Video")
                            }
                        }
                    }
                }
            }
        }

        // Stream URL or Recorded URI input (allows both local recorded clips & remote HLS/MP4 CDN links)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = videoUriString,
                    onValueChange = onVideoUriChange,
                    label = { Text("Video File URI or HLS (.m3u8) / MP4 Stream URL") },
                    placeholder = { Text("https://.../playlist.m3u8 or recorded video URI") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_video_url_input"),
                )
                Text(
                    text = "Local recordings play immediately on-device. For cross-device global streaming, paste an HTTPS HLS (.m3u8) or MP4 CDN URL.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Trimmer Slider
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Trim Clip: ${trimRange.start.toInt()}s – ${trimRange.endInclusive.toInt()}s",
                    style = MaterialTheme.typography.titleSmall,
                )
                val maxDur = durationSec.toFloat().coerceAtLeast(2f)
                RangeSlider(
                    value = trimRange.start.coerceIn(0f, maxDur)..trimRange.endInclusive.coerceIn(0.5f, maxDur),
                    onValueChange = onTrimChange,
                    valueRange = 0f..maxDur,
                )
            }
        }

        // Color Filters & Effects
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Filters & Color Grade", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoFilterPreset.entries) { preset ->
                        FilterChip(
                            selected = selectedFilter == preset,
                            onClick = { onFilterChange(preset) },
                            label = { Text(preset.displayName) },
                        )
                    }
                }
            }
        }

        // Sound Selection
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = AddisGold, modifier = Modifier.size(18.dp))
                    Text("Audio Track: $selectedSoundTitle", style = MaterialTheme.typography.titleSmall)
                }
                if (sounds.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(sounds.take(8), key = { it.id }) { s ->
                            FilterChip(
                                selected = selectedSoundTitle.startsWith(s.title),
                                onClick = { onPickSound(s) },
                                label = { Text("${s.title} (${s.bpm} BPM)") },
                            )
                        }
                    }
                }
            }
        }

        // Caption & Hashtags
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = onCaptionChange,
                    label = { Text("Caption") },
                    placeholder = { Text("Describe your moment...") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_caption_input"),
                )
                OutlinedTextField(
                    value = hashtagsRaw,
                    onValueChange = onHashtagsChange,
                    label = { Text("Hashtags (space or comma separated)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_hashtags_input"),
                )
            }
        }

        // Category, Language, Visibility
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EthioCategories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { onCategoryChange(cat) },
                            label = { Text(cat) },
                        )
                    }
                }

                Text("Language", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EthioLanguages) { (code, label) ->
                        FilterChip(
                            selected = selectedLanguage == code,
                            onClick = { onLanguageChange(code) },
                            label = { Text(label) },
                        )
                    }
                }

                Text("Visibility", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("public" to "Public", "friends" to "Friends", "private" to "Private").forEach { (key, label) ->
                        FilterChip(
                            selected = visibility == key,
                            onClick = { onVisibilityChange(key) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        // Action Buttons: Save Draft & Publish
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onSaveDraft,
                    enabled = !uploadActive,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_draft_button"),
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Draft")
                }

                Button(
                    onClick = onPublish,
                    enabled = !uploadActive && caption.isNotBlank() && videoUriString.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = EthioEmerald),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("publish_video_button"),
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Publish", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DraftsListPane(
    drafts: List<VideoDraftEntity>,
    onOpenDraft: (VideoDraftEntity) -> Unit,
    onDeleteDraft: (VideoDraftEntity) -> Unit,
) {
    if (drafts.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Drafts, contentDescription = null, tint = AddisGold, modifier = Modifier.size(48.dp))
                Text("No Local Drafts Saved", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Drafts are persisted offline in your on-device Room database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(drafts, key = { it.id }) { draft ->
                Surface(
                    onClick = { onOpenDraft(draft) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = EthioEmerald)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = draft.caption.ifBlank { "Untitled Draft" },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                            )
                            Text(
                                text = "${draft.category} • ${draft.filterName} • ${draft.durationSec}s",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteDraft(draft) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete draft", tint = HabeshaCrimson)
                        }
                    }
                }
            }
        }
    }
}
