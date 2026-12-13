package com.hoangsub.app.ui.tts

import android.content.Intent
import android.media.MediaPlayer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.ui.components.DropdownField
import com.hoangsub.app.ui.components.EmptyState
import com.hoangsub.app.ui.components.ErrorBanner
import com.hoangsub.app.ui.components.HoangCard
import com.hoangsub.app.ui.components.LabeledSlider
import com.hoangsub.app.ui.components.NoticeCard
import com.hoangsub.app.ui.components.NoticeTone
import com.hoangsub.app.ui.components.PrimaryButton
import com.hoangsub.app.ui.components.ScreenScaffold
import com.hoangsub.app.ui.components.SecondaryButton
import com.hoangsub.app.ui.components.SectionTitle
import com.hoangsub.app.ui.components.fieldColors
import com.hoangsub.app.ui.rememberViewModel
import com.hoangsub.app.ui.theme.CharcoalCard
import com.hoangsub.app.ui.theme.CharcoalElevated
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.util.Files
import com.hoangsub.app.util.Outputs
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.backend.JobResult
import com.hoangsub.core.backend.ProviderOption
import com.hoangsub.core.backend.VoiceOption
import com.hoangsub.core.model.Languages
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.ProjectKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class TtsProvider(val id: String, val label: String)

class TtsViewModel(private val container: AppContainer) : ViewModel() {

    var text by mutableStateOf("")
        private set
    var speed by mutableStateOf(container.settings.current.ttsSpeed.coerceIn(0.25f, 2f))
        private set
    var volume by mutableStateOf(1f)
        private set
    var languageTag by mutableStateOf(container.settings.current.targetLang)
        private set
    var providerId by mutableStateOf("device")
        private set
    var providers by mutableStateOf<List<ProviderOption>>(emptyList())
        private set
    var voices by mutableStateOf<List<VoiceOption>>(emptyList())
        private set
    var voiceId by mutableStateOf("")
        private set
    var projects by mutableStateOf<List<Project>>(emptyList())
        private set
    var selectedProjectId by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var output by mutableStateOf<File?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    var loadingVoices by mutableStateOf(false)
        private set

    private var player: MediaPlayer? = null

    init {
        viewModelScope.launch {
            container.projects.refresh()
            projects = container.projects.projects.value.filter { it.segments.isNotEmpty() }
        }
        loadProviders()
    }

    fun loadProviders() {
        if (container.settings.current.token.isBlank()) {
            providers = emptyList()
            return
        }
        viewModelScope.launch {
            when (val result = container.backend.providers()) {
                is ApiResult.Ok -> {
                    providers = result.value.filter {
                        it.kind.isBlank() || it.kind.contains("tts", ignoreCase = true)
                    }
                }
                is ApiResult.Err -> error = result.error.message
            }
        }
    }

    fun setText(value: String) {
        text = value.take(50_000)
    }

    fun setSpeed(value: Float) {
        speed = value.coerceIn(0.25f, 2f)
    }

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 2f)
    }

    fun setLanguage(tag: String) {
        languageTag = tag
    }

    fun selectVoice(id: String) {
        voiceId = id
    }

    fun selectProvider(id: String) {
        providerId = id
        voices = emptyList()
        voiceId = ""
        if (id != "device") loadVoices(id)
    }

    private fun loadVoices(provider: String) {
        viewModelScope.launch {
            loadingVoices = true
            error = null
            when (val result = container.backend.voices(provider, languageTag.takeIf { it != "auto" })) {
                is ApiResult.Ok -> {
                    voices = result.value
                    voiceId = result.value.firstOrNull()?.id.orEmpty()
                    if (result.value.isEmpty()) {
                        error = "Nhà cung cấp $provider không trả về giọng đọc nào."
                    }
                }
                is ApiResult.Err -> error = result.error.message
            }
            loadingVoices = false
        }
    }

    fun useProject(projectId: String) {
        selectedProjectId = projectId
        val project = projects.firstOrNull { it.id == projectId } ?: return
        val joined = project.segments.joinToString("\n") { it.text.trim() }.trim()
        if (joined.isBlank()) {
            error = "Dự án này chưa có nội dung phụ đề."
            return
        }
        text = joined.take(50_000)
        if (project.targetLang.isNotBlank()) languageTag = project.targetLang
        message = "Đã lấy ${project.segments.size} dòng phụ đề từ \"${project.name}\"."
    }

    fun clearMessages() {
        message = null
        error = null
    }

    fun generate() {
        val content = text.trim()
        if (content.isEmpty()) {
            error = "Hãy nhập văn bản cần đọc."
            return
        }
        if (busy) return
        viewModelScope.launch {
            busy = true
            progress = 0
            error = null
            message = null
            stopPlayback()
            try {
                if (providerId == "device") {
                    val dir = File(container.appContext.cacheDir, "tts").apply { mkdirs() }
                    val file = File(dir, "tts_${System.currentTimeMillis()}.wav")
                    message = "Đang tạo giọng đọc trên máy…"
                    container.deviceTts.synthesize(
                        text = content,
                        languageTag = languageTag,
                        speed = speed,
                        volume = volume,
                        output = file,
                    )
                    output = file
                    message = "Đã tạo ${file.name} (${Files.formatBytes(file.length())})."
                } else {
                    generateFromBackend(content)
                }
            } catch (e: Exception) {
                error = e.message ?: "Tạo giọng đọc thất bại."
            } finally {
                busy = false
            }
        }
    }

    private suspend fun generateFromBackend(content: String) {
        if (container.settings.current.token.isBlank()) {
            error = "Tạo giọng đọc bằng máy chủ cần token trong Cài đặt."
            return
        }
        if (voiceId.isBlank()) {
            error = "Hãy chọn giọng đọc của nhà cung cấp."
            return
        }
        var project = selectedProjectId.takeIf { it.isNotBlank() }
            ?.let { container.projects.load(it) }
        if (project == null) {
            project = container.projects.create(
                name = "Giọng đọc ${Files.formatDate(System.currentTimeMillis())}",
                kind = ProjectKind.TTS,
            )
        }
        project = container.projects.save(
            project!!.copy(
                ttsText = content,
                provider = providerId,
                voiceId = voiceId,
                speed = speed,
                volume = volume,
            ),
        )
        message = "Đang gửi yêu cầu tạo giọng đọc…"
        val result = container.backend.tts(
            projectId = project.id,
            provider = providerId,
            voiceId = voiceId,
            speed = speed.toDouble(),
            text = content,
            segments = emptyList(),
            onUpdate = { job: JobResult ->
                progress = job.progress ?: progress
                if (!job.message.isNullOrBlank()) message = job.message
            },
            isCancelled = { false },
        )
        when (result) {
            is ApiResult.Err -> {
                error = result.error.message
                return
            }
            is ApiResult.Ok -> {
                val job = result.value
                val fileId = job.fileId
                if (fileId.isNullOrBlank()) {
                    error = "Máy chủ không trả về tệp âm thanh. ${job.message.orEmpty()}".trim()
                    return
                }
                val dir = File(container.appContext.cacheDir, "tts").apply { mkdirs() }
                val file = File(dir, "tts_${System.currentTimeMillis()}.mp3")
                message = "Đang tải tệp âm thanh…"
                when (val download = container.backend.download(
                    fileId = fileId,
                    destination = file,
                    onProgress = { done, total ->
                        if (total > 0) progress = ((done * 100) / total).toInt().coerceIn(0, 100)
                    },
                    isCancelled = { false },
                )) {
                    is ApiResult.Err -> error = download.error.message
                    is ApiResult.Ok -> {
                        output = file
                        progress = 100
                        message = "Đã tạo ${file.name} (${Files.formatBytes(file.length())})."
                        container.projects.save(
                            project.copy(audioFile = file.absolutePath, status = com.hoangsub.core.model.ProjectStatus.READY),
                        )
                    }
                }
            }
        }
    }

    fun togglePlayback() {
        val file = output ?: return
        if (playing) {
            stopPlayback()
            return
        }
        try {
            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            mp.setOnCompletionListener {
                playing = false
                it.release()
                if (player === it) player = null
            }
            mp.start()
            player = mp
            playing = true
        } catch (e: Exception) {
            error = "Không phát được tệp âm thanh: ${e.message ?: "loikhongro"}"
            stopPlayback()
        }
    }

    private fun stopPlayback() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        playing = false
    }

    fun exportOutput() {
        val file = output ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val extension = file.extension.ifBlank { "wav" }
                val display = "HoangSub_${Files.formatDate(System.currentTimeMillis()).replace(Regex("[^0-9]"), "")}.$extension"
                Outputs.publishToDownloads(
                    container.appContext,
                    file,
                    display,
                    Outputs.mimeFor(extension),
                ).getOrThrow()
                withContext(Dispatchers.Main) {
                    message = "Đã lưu $display vào thư mục Download."
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    error = e.message ?: "Không lưu được tệp âm thanh."
                }
            }
        }
    }

    fun share(context: android.content.Context) {
        val file = output ?: return
        runCatching {
            Outputs.share(context, file, Outputs.mimeFor(file.extension))
        }.onFailure { error = it.message ?: "Không chia sẻ được tệp." }
    }

    fun showInstallVoiceIntent(context: android.content.Context) {
        try {
            context.startActivity(container.deviceTts.installVoiceDataIntent())
        } catch (e: Exception) {
            error = "Không mở được màn hình cài gói giọng nói của hệ thống."
        }
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }
}

@Composable
fun TtsScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm = rememberViewModel("tts") { TtsViewModel(container) }

    LaunchedEffect(settings.token) {
        if (settings.hasToken && vm.providers.isEmpty()) vm.loadProviders()
    }

    val providerOptions = listOf(TtsProvider("device", "Thiết bị (Android TTS)")) +
        vm.providers.map { TtsProvider(it.id, it.name.ifBlank { it.id }) }

    ScreenScaffold(title = "Giọng nói AI", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!settings.hasToken) {
                item {
                    NoticeCard(
                        text = "Chưa có token máy chủ: bạn vẫn dùng được giọng đọc của thiết bị (miễn phí, offline). Giọng đọc máy chủ cần token và nhà cung cấp TTS.",
                        tone = NoticeTone.Warning,
                    )
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Văn bản cần đọc")
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = vm.text,
                            onValueChange = { vm.setText(it) },
                            placeholder = { Text("Nhập hoặc dán văn bản…") },
                            minLines = 6,
                            maxLines = 12,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${vm.text.length} ký tự • ước tính ${estimateDuration(vm.text, vm.speed)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        if (vm.projects.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Lấy lời từ dự án",
                                options = listOf<Project?>(null) + vm.projects,
                                selected = vm.projects.firstOrNull { it.id == vm.selectedProjectId },
                                optionLabel = { project ->
                                    if (project == null) "Không dùng dự án" else "${project.name} (${project.segments.size} dòng)"
                                },
                                onSelect = { project ->
                                    if (project == null) vm.useProject("") else vm.useProject(project.id)
                                },
                            )
                        }
                    }
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Giọng đọc")
                        Spacer(Modifier.height(10.dp))
                        DropdownField(
                            label = "Nhà cung cấp",
                            options = providerOptions,
                            selected = providerOptions.firstOrNull { it.id == vm.providerId } ?: providerOptions.first(),
                            optionLabel = { it.label },
                            enabled = !vm.busy,
                            onSelect = { vm.selectProvider(it.id) },
                        )
                        if (vm.providerId == "device") {
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Ngôn ngữ đọc",
                                options = Languages.common,
                                selected = Languages.common.firstOrNull { it.tag == vm.languageTag } ?: Languages.common.first(),
                                optionLabel = { it.label },
                                onSelect = { vm.setLanguage(it.tag) },
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Giọng đọc do engine TTS của Android cung cấp. Nếu ngôn ngữ chưa có, hãy cài gói giọng nói trong Cài đặt hệ thống.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton(
                                text = "Cài gói giọng nói hệ thống",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { vm.showInstallVoiceIntent(context) },
                            )
                        } else {
                            Spacer(Modifier.height(10.dp))
                            if (vm.loadingVoices) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Đang tải danh sách giọng…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                            } else if (vm.voices.isNotEmpty()) {
                                DropdownField(
                                    label = "Giọng đọc",
                                    options = vm.voices,
                                    selected = vm.voices.firstOrNull { it.id == vm.voiceId } ?: vm.voices.first(),
                                    optionLabel = {
                                        buildString {
                                            append(it.name.ifBlank { it.id })
                                            if (!it.language.isNullOrBlank()) append(" • ${it.language}")
                                        }
                                    },
                                    onSelect = { voice -> vm.selectVoice(voice.id) },
                                )
                            } else {
                                Text(
                                    "Chưa tải được danh sách giọng. Kiểm tra token và nhà cung cấp.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LabeledSlider(
                            label = "Tốc độ đọc",
                            value = vm.speed,
                            range = 0.25f..2f,
                            valueText = { String.format(Locale.US, "%.2fx", it) },
                            onValueChange = { vm.setSpeed(it) },
                        )
                        LabeledSlider(
                            label = "Âm lượng",
                            value = vm.volume,
                            range = 0f..2f,
                            valueText = { String.format(Locale.US, "%.0f%%", it * 100) },
                            onValueChange = { vm.setVolume(it) },
                        )
                    }
                }
            }

            vm.error?.let { message ->
                item { ErrorBanner(message = message, onDismiss = { vm.clearMessages() }) }
            }
            vm.message?.let { message ->
                item { NoticeCard(text = message, tone = NoticeTone.Success) }
            }

            item {
                PrimaryButton(
                    text = "Tạo giọng đọc",
                    icon = Icons.Filled.GraphicEq,
                    loading = vm.busy,
                    enabled = vm.text.isNotBlank(),
                    onClick = { vm.generate() },
                )
            }

            vm.output?.let { file ->
                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("Tệp âm thanh")
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CharcoalCard),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        file.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${Files.formatBytes(file.length())} • ${file.extension.uppercase(Locale.US)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary,
                                    )
                                }
                                SecondaryButton(
                                    text = if (vm.playing) "Dừng" else "Nghe",
                                    icon = if (vm.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    onClick = { vm.togglePlayback() },
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryButton(
                                    text = "Lưu vào Download",
                                    icon = Icons.Filled.SaveAlt,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.exportOutput() },
                                )
                                SecondaryButton(
                                    text = "Chia sẻ",
                                    icon = Icons.Filled.Share,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.share(context) },
                                )
                            }
                        }
                    }
                }
            }

            if (vm.text.isBlank()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.GraphicEq,
                        title = "Chưa có nội dung",
                        message = "Dán văn bản hoặc lấy lời thoại từ phụ đề của một dự án để tạo giọng đọc.",
                    )
                }
            }

            item {
                NoticeCard(
                    text = "Giọng đọc thiết bị là TTS thật của Android, không phải AI cloning. Giọng máy chủ phụ thuộc nhà cung cấp và gói bạn chọn; ứng dụng không tự ý gửi dữ liệu khi bạn chưa bấm tạo.",
                )
            }
        }
    }
}

private fun estimateDuration(text: String, speed: Float): String {
    if (text.isBlank()) return "0 giây"
    val words = text.trim().split(Regex("\\s+")).size
    val seconds = (words / (2.6f * speed.coerceAtLeast(0.25f))).toLong().coerceAtLeast(1)
    return if (seconds >= 60) "${seconds / 60} phút ${seconds % 60} giây" else "$seconds giây"
}
