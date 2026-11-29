package com.example.ui.ai

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ai.CaptionSegment
import com.example.core.LocalStudioStrings
import com.example.model.ColorGrading
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.VioletPulse
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.AiTaskState
import java.io.File

enum class AiToolSection(val label: String, val icon: ImageVector) {
    TTS("Text to Speech", Icons.Outlined.RecordVoiceOver),
    LIVE("Voice Director", Icons.Outlined.GraphicEq),
    IMAGE("Create & Edit", Icons.Outlined.Image),
    ANIMATE("Photo to Video", Icons.Outlined.Movie),
    ANALYZE("Analyze Frame", Icons.Outlined.DocumentScanner),
    TRANSCRIBE("Transcribe Mic", Icons.Outlined.ClosedCaption)
}

@Composable
fun AiStudioScreen(
    viewModel: AiStudioViewModel,
    hasActiveEditorProject: Boolean,
    onInsertAudioToTimeline: (File, String) -> Unit,
    onInsertMediaToTimeline: (File, Boolean, String) -> Unit,
    onApplyColorGradeToTimeline: (ColorGrading) -> Unit,
    onInsertSubtitlesToTimeline: (List<CaptionSegment>) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalStudioStrings.current
    var selectedSection by remember { mutableStateOf(AiToolSection.TTS) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to editor")
                    }
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = VioletPulse)
                        Text(
                            text = strings.aiStudioTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = strings.aiOnlineNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 6 AI Tool Selector Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AiToolSection.entries) { section ->
                    FilterChip(
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                        label = { Text(section.label) },
                        leadingIcon = {
                            Icon(section.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("ai_tab_${section.name.lowercase()}")
                    )
                }
            }
        }

        item {
            when (selectedSection) {
                AiToolSection.TTS -> TtsToolCard(
                    state = state.ttsState,
                    hasActiveProject = hasActiveEditorProject,
                    onGenerateGemini = { text, tone -> viewModel.generateGeminiTts(text, tone) },
                    onGenerateOffline = { text -> viewModel.generateOfflineTts(text) },
                    onPlay = { viewModel.playAudioPreview(it) },
                    onAddToTimeline = onInsertAudioToTimeline
                )

                AiToolSection.LIVE -> LiveVoiceDirectorCard(
                    isConnected = state.isLiveConnected,
                    isListening = state.isLiveListening,
                    status = state.liveStatus,
                    error = state.liveError,
                    messages = state.liveMessages,
                    onConnect = { viewModel.connectLiveDirector() },
                    onDisconnect = { viewModel.disconnectLiveDirector() },
                    onToggleMic = {
                        if (state.isLiveListening) viewModel.stopLiveMicTalk()
                        else viewModel.startLiveMicTalk()
                    },
                    onSendText = { viewModel.sendLiveTextPrompt(it) }
                )

                AiToolSection.IMAGE -> ImageStudioCard(
                    state = state.imageState,
                    hasActiveProject = hasActiveEditorProject,
                    onGenerate = { prompt, uri -> viewModel.generateOrEditImage(prompt, uri) },
                    onAddToTimeline = { file -> onInsertMediaToTimeline(file, true, "AI Visual") }
                )

                AiToolSection.ANIMATE -> AnimatePhotoCard(
                    state = state.animateState,
                    hasActiveProject = hasActiveEditorProject,
                    onAnimate = { uri, prompt, ratio -> viewModel.animatePhotoToVideo(uri, prompt, ratio) },
                    onAddToTimeline = { file -> onInsertMediaToTimeline(file, false, "AI Animated Clip") }
                )

                AiToolSection.ANALYZE -> AnalyzeFrameCard(
                    state = state.analysisState,
                    hasActiveProject = hasActiveEditorProject,
                    onAnalyze = { uri, q -> viewModel.analyzePhoto(uri, q) },
                    onApplyGrade = onApplyColorGradeToTimeline
                )

                AiToolSection.TRANSCRIBE -> TranscribeAudioCard(
                    state = state.transcribeState,
                    isRecordingMic = state.isRecordingTranscribeMic,
                    hasActiveProject = hasActiveEditorProject,
                    onStartMic = { viewModel.startTranscribeMicRecording() },
                    onStopMic = { viewModel.stopAndTranscribeMicRecording() },
                    onPickAudio = { viewModel.transcribeAudioUri(it) },
                    onAddSubtitles = onInsertSubtitlesToTimeline
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun TtsToolCard(
    state: AiTaskState<com.example.viewmodel.TtsOutput>,
    hasActiveProject: Boolean,
    onGenerateGemini: (String, String) -> Unit,
    onGenerateOffline: (String) -> Unit,
    onPlay: (File) -> Unit,
    onAddToTimeline: (File, String) -> Unit
) {
    var script by remember { mutableStateOf("Welcome to my latest travel edit! Let's explore the golden hour views.") }
    var tone by remember { mutableStateOf("Warm cinematic narrator") }

    AiSectionCard(title = "Text to Speech Voiceover", subtitle = "Model: gemini-3.8-flash-tts + Offline Device TTS") {
        OutlinedTextField(
            value = script,
            onValueChange = { script = it },
            label = { Text("Voiceover Script") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tts_script_input")
        )
        OutlinedTextField(
            value = tone,
            onValueChange = { tone = it },
            label = { Text("Voice Style (e.g. Energetic, Documentary, Calm)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onGenerateGemini(script, tone) },
                enabled = state !is AiTaskState.Loading && script.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF0A0D12)),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tts_generate_button")
            ) {
                Text("Generate AI Voice", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { onGenerateOffline(script) },
                enabled = state !is AiTaskState.Loading && script.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Offline TTS")
            }
        }

        when (state) {
            is AiTaskState.Loading -> LoadingBanner(state.status)
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                Surface(
                    color = EmeraldMint.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${state.data.label} ready (${state.data.sourceEngine})",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldMint
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onPlay(state.data.audioFile) }) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                Text("Preview")
                            }
                            Button(
                                onClick = { onAddToTimeline(state.data.audioFile, state.data.label) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint, contentColor = Color(0xFF0A0D12))
                            ) {
                                Text(if (hasActiveProject) "Add to Audio Track" else "Create Project with Audio")
                            }
                        }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun LiveVoiceDirectorCard(
    isConnected: Boolean,
    isListening: Boolean,
    status: String,
    error: String?,
    messages: List<com.example.viewmodel.LiveMessage>,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleMic: () -> Unit,
    onSendText: (String) -> Unit
) {
    val context = LocalContext.current
    var textPrompt by remember { mutableStateOf("") }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onToggleMic()
    }

    AiSectionCard(title = "Real-Time Voice Director", subtitle = "Model: gemini-3.8-live (Live API)") {
        Text(status, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
        error?.let { ErrorBanner(it) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (!isConnected) {
                Button(
                    onClick = onConnect,
                    colors = ButtonDefaults.buttonColors(containerColor = VioletPulse, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_connect_button")
                ) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Connect Live Voice")
                }
            } else {
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) onToggleMic()
                        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListening) StudioCoral else ElectricCyan,
                        contentColor = if (isListening) Color.White else Color(0xFF0A0D12)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_mic_button")
                ) {
                    Icon(if (isListening) Icons.Outlined.Stop else Icons.Outlined.Mic, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isListening) "Stop Speaking" else "Tap to Speak")
                }
                OutlinedButton(onClick = onDisconnect) {
                    Icon(Icons.Outlined.CallEnd, contentDescription = "Disconnect", tint = StudioCoral)
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = textPrompt,
                onValueChange = { textPrompt = it },
                placeholder = { Text("Ask director for script hooks or cut timing...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    if (textPrompt.isNotBlank()) {
                        onSendText(textPrompt)
                        textPrompt = ""
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = ElectricCyan)
            }
        }

        if (messages.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                messages.takeLast(6).forEach { msg ->
                    Surface(
                        color = if (msg.role == "You") ElectricCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(msg.role, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageStudioCard(
    state: AiTaskState<Pair<android.graphics.Bitmap, File>>,
    hasActiveProject: Boolean,
    onGenerate: (String, Uri?) -> Unit,
    onAddToTimeline: (File) -> Unit
) {
    var prompt by remember { mutableStateOf("Cinematic neon cyberpunk city street thumbnail, dramatic volumetric light") }
    var refPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        refPhotoUri = uri
    }

    AiSectionCard(title = "Create & Edit Video Assets", subtitle = "Model: gemini-nano-banana-2.1") {
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Describe image to create or how to edit selected photo") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_image_prompt_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (refPhotoUri == null) "Pick Photo to Edit" else "Change Photo")
            }
            if (refPhotoUri != null) {
                OutlinedButton(onClick = { refPhotoUri = null }) {
                    Text("Clear")
                }
            }
        }

        refPhotoUri?.let { uri ->
            AsyncImage(
                model = uri,
                contentDescription = "Reference photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        Button(
            onClick = { onGenerate(prompt, refPhotoUri) },
            enabled = state !is AiTaskState.Loading && prompt.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF0A0D12)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_image_generate_button")
        ) {
            Text(if (refPhotoUri == null) "Generate Image" else "Edit Selected Photo", fontWeight = FontWeight.Bold)
        }

        when (state) {
            is AiTaskState.Loading -> LoadingBanner(state.status)
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                val (bmp, file) = state.data
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Generated AI visual",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Button(
                    onClick = { onAddToTimeline(file) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint, contentColor = Color(0xFF0A0D12)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (hasActiveProject) "Insert into Video Timeline" else "Create Project with Image")
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun AnimatePhotoCard(
    state: AiTaskState<com.example.ai.AnimatedVideoResult>,
    hasActiveProject: Boolean,
    onAnimate: (Uri, String, String) -> Unit,
    onAddToTimeline: (File) -> Unit
) {
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var motionPrompt by remember { mutableStateOf("Slow dramatic cinematic dolly zoom with subtle upward drift") }
    var aspectRatio by remember { mutableStateOf("9:16") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        photoUri = uri
    }

    AiSectionCard(title = "Animate Photo into Video", subtitle = "Model: gemini-omni-1.2-flash (16:9 or 9:16 MP4)") {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("animate_pick_photo_button")
        ) {
            Text(if (photoUri == null) "Upload Photo to Animate" else "Change Selected Photo")
        }

        photoUri?.let { uri ->
            AsyncImage(
                model = uri,
                contentDescription = "Selected photo to animate",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = aspectRatio == "9:16", onClick = { aspectRatio = "9:16" }, label = { Text("9:16 Portrait") })
            FilterChip(selected = aspectRatio == "16:9", onClick = { aspectRatio = "16:9" }, label = { Text("16:9 Landscape") })
        }

        OutlinedTextField(
            value = motionPrompt,
            onValueChange = { motionPrompt = it },
            label = { Text("Camera Motion Prompt") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { photoUri?.let { onAnimate(it, motionPrompt, aspectRatio) } },
            enabled = photoUri != null && state !is AiTaskState.Loading,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF0A0D12)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("animate_generate_button")
        ) {
            Text("Generate $aspectRatio Animated Video", fontWeight = FontWeight.Bold)
        }

        when (state) {
            is AiTaskState.Loading -> LoadingBanner(state.status)
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                Surface(
                    color = EmeraldMint.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Animated ${state.data.aspectRatioLabel} MP4 Ready!",
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldMint
                        )
                        Text(state.data.motionSummary, style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = { onAddToTimeline(state.data.videoFile) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint, contentColor = Color(0xFF0A0D12)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (hasActiveProject) "Insert MP4 into Timeline" else "Open Animated Clip in Editor")
                        }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun AnalyzeFrameCard(
    state: AiTaskState<com.example.ai.FrameAnalysisResult>,
    hasActiveProject: Boolean,
    onAnalyze: (Uri, String) -> Unit,
    onApplyGrade: (ColorGrading) -> Unit
) {
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var question by remember { mutableStateOf("Suggest cinematic color grading and viral title hooks.") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        photoUri = uri
    }

    AiSectionCard(title = "Analyze Photo & Color Match", subtitle = "Model: gemini-4-neon") {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("analyze_pick_photo_button")
        ) {
            Text(if (photoUri == null) "Select Photo / Frame to Analyze" else "Change Selected Photo")
        }

        photoUri?.let { uri ->
            AsyncImage(
                model = uri,
                contentDescription = "Photo to analyze",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            label = { Text("Analysis Focus") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { photoUri?.let { onAnalyze(it, question) } },
            enabled = photoUri != null && state !is AiTaskState.Loading,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF0A0D12)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("analyze_run_button")
        ) {
            Text("Analyze with Gemini 4 Neon", fontWeight = FontWeight.Bold)
        }

        when (state) {
            is AiTaskState.Loading -> LoadingBanner(state.status)
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                val res = state.data
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Visual Breakdown", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                        Text(res.summary, style = MaterialTheme.typography.bodyMedium)
                        if (res.compositionNotes.isNotBlank()) {
                            Text("Editing Tip: ${res.compositionNotes}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (res.suggestedHooks.isNotEmpty()) {
                            Text("Hook Ideas:", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                            res.suggestedHooks.forEach { hook ->
                                Text("• $hook", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (hasActiveProject) {
                            Button(
                                onClick = { onApplyGrade(res.suggestedGrading) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint, contentColor = Color(0xFF0A0D12)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply Recommended ${res.recommendedFilter.label} Grade")
                            }
                        }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun TranscribeAudioCard(
    state: AiTaskState<com.example.ai.TranscriptionResult>,
    isRecordingMic: Boolean,
    hasActiveProject: Boolean,
    onStartMic: () -> Unit,
    onStopMic: () -> Unit,
    onPickAudio: (Uri) -> Unit,
    onAddSubtitles: (List<CaptionSegment>) -> Unit
) {
    val context = LocalContext.current
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onStartMic()
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPickAudio(uri)
    }

    AiSectionCard(title = "Transcribe Audio & Auto-Captions", subtitle = "Model: gemini-3.5-transcribe") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (isRecordingMic) {
                        onStopMic()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStartMic() else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecordingMic) StudioCoral else ElectricCyan,
                    contentColor = if (isRecordingMic) Color.White else Color(0xFF0A0D12)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("transcribe_mic_button")
            ) {
                Icon(if (isRecordingMic) Icons.Outlined.Stop else Icons.Outlined.Mic, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isRecordingMic) "Stop & Transcribe" else "Record Mic")
            }

            OutlinedButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                enabled = !isRecordingMic && state !is AiTaskState.Loading,
                modifier = Modifier.weight(1f)
            ) {
                Text("Pick Audio File")
            }
        }

        when (state) {
            is AiTaskState.Loading -> LoadingBanner(state.status)
            is AiTaskState.Error -> ErrorBanner(state.message)
            is AiTaskState.Success -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Transcript", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                        Text(state.data.fullTranscript, style = MaterialTheme.typography.bodyMedium)
                        if (state.data.segments.isNotEmpty() && hasActiveProject) {
                            Button(
                                onClick = { onAddSubtitles(state.data.segments) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF0A0D12)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add ${state.data.segments.size} Timed Subtitles to Timeline")
                            }
                        }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }
    }
}

@Composable
private fun AiSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = VioletPulse)
            }
            content()
        }
    }
}

@Composable
private fun LoadingBanner(message: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ElectricCyan.copy(alpha = 0.12f))
            .padding(12.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ElectricCyan)
        Text(message, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioCoral.copy(alpha = 0.15f))
            .padding(12.dp)
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = StudioCoral)
    }
}
