package com.hoangsub.app.ui.projects

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.hoangsub.app.pipeline.PipelineService
import com.hoangsub.app.pipeline.PipelineStage
import com.hoangsub.app.pipeline.PipelineState
import com.hoangsub.app.ui.color
import com.hoangsub.app.ui.components.EmptyState
import com.hoangsub.app.ui.components.FullScreenLoading
import com.hoangsub.app.ui.components.StatChip
import com.hoangsub.app.ui.components.DropdownField
import com.hoangsub.app.ui.components.ErrorBanner
import com.hoangsub.app.ui.components.HoangCard
import com.hoangsub.app.ui.components.NoticeCard
import com.hoangsub.app.ui.components.NoticeTone
import com.hoangsub.app.ui.components.PrimaryButton
import com.hoangsub.app.ui.components.ProgressPanel
import com.hoangsub.app.ui.components.ScreenScaffold
import com.hoangsub.app.ui.components.SecondaryButton
import com.hoangsub.app.ui.components.SectionTitle
import com.hoangsub.app.ui.icon
import com.hoangsub.app.ui.label
import com.hoangsub.app.ui.rememberViewModel
import com.hoangsub.app.ui.theme.CharcoalCard
import com.hoangsub.app.ui.theme.CharcoalElevated
import com.hoangsub.app.ui.theme.CharcoalBorder
import com.hoangsub.app.ui.theme.Danger
import com.hoangsub.app.ui.theme.Success
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.util.Files
import com.hoangsub.app.util.Outputs
import com.hoangsub.app.util.SubtitleIO
import com.hoangsub.core.model.Languages
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.ProjectStatus
import com.hoangsub.core.model.SubtitleFormat
import com.hoangsub.core.subtitle.Timecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ProjectViewModel(
    private val container: AppContainer,
    private val projectId: String,
) : ViewModel() {

    var project by mutableStateOf<Project?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var pipeline by mutableStateOf(container.pipeline.current(projectId))
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            container.pipeline.state(projectId).collect { state ->
                if (state != null) {
                    pipeline = state
                    if (state.stage.terminal) reload()
                }
            }
        }
        load()
    }

    fun load() {
        viewModelScope.launch {
            project = container.projects.load(projectId)
            loading = false
        }
    }

    private fun reload() {
        viewModelScope.launch {
            project = container.projects.load(projectId)
            loading = false
        }
    }

    fun chooseVideo(uri: Uri) {
        viewModelScope.launch {
            error = null
            notice = null
            try {
                val info = container.media.probe(uri)
                val current = project ?: return@launch
                val saved = container.projects.save(
                    current.copy(
                        videoUri = uri.toString(),
                        videoName = info.displayName,
                        durationMs = info.durationMs,
                        localVideoPath = null,
                        remoteFileId = null,
                        uploadId = null,
                        uploadedBytes = 0,
                        status = ProjectStatus.DRAFT,
                        progress = 0,
                        error = null,
                        message = "Sẵn sàng chạy.",
                    ),
                )
                project = saved
                notice = "Đã chọn ${info.displayName}"
            } catch (e: Exception) {
                error = e.message ?: "Không đọc được video."
            }
        }
    }

    fun setLanguages(source: String, target: String) {
        update { it.copy(sourceLang = source, targetLang = target) }
    }

    fun setAsr(engine: String) = update { it.copy(asrEngine = engine) }

    fun setTranslateEngine(engine: String) = update { it.copy(translateEngine = engine) }

    fun setStyle(style: String) = update { it.copy(style = style) }

    private fun update(transform: (Project) -> Project) {
        val current = project ?: return
        viewModelScope.launch {
            project = container.projects.save(transform(current))
        }
    }

    fun start() {
        val current = project ?: return
        error = null
        notice = null
        when {
            !current.hasVideo -> error = "Hãy chọn video trước khi chạy."
            current.kind == com.hoangsub.core.model.ProjectKind.TRANSLATE &&
                container.settings.current.token.isBlank() -> {
                error = "Chưa có token máy chủ. Vào Cài đặt để nhập token, hoặc đổi sang dịch trên máy."
            }
            else -> {
                val other = container.pipeline.runningProject()
                if (other != null && other != current.id) {
                    error = "Một dự án khác đang xử lý. Hãy đợi hoàn tất hoặc huỷ dự án đó trước."
                    return
                }
                try {
                    PipelineService.start(container.appContext, current.id)
                    notice = "Đã bắt đầu xử lý. Bạn có thể chuyển sang ứng dụng khác."
                } catch (e: Exception) {
                    error = e.message ?: "Không khởi động được tiến trình."
                }
            }
        }
    }

    fun cancel() {
        container.pipeline.cancel(projectId)
        notice = "Đã gửi yêu cầu huỷ."
    }

    fun exportSrt() {
        val current = project ?: return
        if (current.segments.isEmpty()) {
            error = "Chưa có phụ đề để xuất."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val srt = SubtitleIO.writeToCache(
                    container.appContext,
                    current.name,
                    current.segments,
                    SubtitleFormat.SRT,
                )
                val target = "${Files.sanitize(current.name)}.srt"
                Outputs.publishToDownloads(
                    container.appContext,
                    srt,
                    target,
                    Outputs.mimeFor("srt"),
                ).getOrThrow()
                withContext(Dispatchers.Main) {
                    notice = "Đã lưu $target vào thư mục Download."
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    error = e.message ?: "Không xuất được phụ đề."
                }
            }
        }
    }

    fun exportOutput() {
        val current = project ?: return
        val path = current.outputFile ?: current.audioFile ?: return
        val file = File(path)
        if (!file.exists()) {
            error = "Tệp kết quả không còn trên máy."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val extension = file.extension.ifBlank { "mp4" }
                val displayName = "${Files.sanitize(current.name)}.$extension"
                Outputs.publishToDownloads(
                    container.appContext,
                    file,
                    displayName,
                    Outputs.mimeFor(extension),
                ).getOrThrow()
                withContext(Dispatchers.Main) {
                    notice = "Đã lưu $displayName vào thư mục Download."
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    error = e.message ?: "Không lưu được tệp kết quả."
                }
            }
        }
    }

    fun clearMessages() {
        notice = null
        error = null
    }
}

@Composable
fun ProjectScreen(
    container: AppContainer,
    projectId: String,
    onBack: () -> Unit,
    onEditSubtitles: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenTts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm = rememberViewModel("project-$projectId") { ProjectViewModel(container, projectId) }
    val project = vm.project
    val pipeline = vm.pipeline

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.chooseVideo(uri)
    }

    LaunchedEffect(projectId) { vm.load() }

    ScreenScaffold(
        title = project?.name ?: "Dự án",
        onBack = onBack,
        actions = {
            if (project != null && project.segments.isNotEmpty()) {
                IconButton(onClick = onEditSubtitles) {
                    Icon(Icons.Filled.Edit, contentDescription = "Sửa phụ đề")
                }
            }
        },
    ) { padding ->
        when {
            vm.loading -> FullScreenLoading("Đang mở dự án…")
            project == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Filled.FolderOpen,
                    title = "Không tìm thấy dự án",
                    message = "Dự án có thể đã bị xoá khỏi máy.",
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { ProjectHeader(project) }

                val running = (pipeline?.running == true) || project.status == ProjectStatus.PROCESSING
                if (running) {
                    item {
                        ProgressPanel(
                            progress = (pipeline?.percent ?: project.progress),
                            title = pipeline?.stage?.label ?: "Đang xử lý",
                            message = pipeline?.message?.ifBlank { project.message.orEmpty() }.orEmpty(),
                            cancellable = true,
                            onCancel = { vm.cancel() },
                        )
                    }
                }
                if (pipeline?.stage == PipelineStage.DONE) {
                    item {
                        NoticeCard(
                            text = "Hoàn tất: ${project.segments.size} dòng phụ đề. " +
                                "Bạn có thể sửa phụ đề, xuất SRT hoặc tạo giọng đọc.",
                            tone = NoticeTone.Success,
                        )
                    }
                }
                if (pipeline?.stage == PipelineStage.FAILED) {
                    item {
                        ErrorBanner(
                            message = pipeline.error ?: project.error ?: "Xử lý thất bại.",
                            onDismiss = { vm.clearMessages() },
                        )
                    }
                }
                if (project.status == ProjectStatus.FAILED && !project.error.isNullOrBlank()) {
                    item { ErrorBanner(message = project.error) }
                }
                vm.error?.let { message ->
                    item { ErrorBanner(message = message, onDismiss = { vm.clearMessages() }) }
                }
                vm.notice?.let { message ->
                    item { NoticeCard(text = message, tone = NoticeTone.Success) }
                }

                if (!settings.hasToken && project.kind == com.hoangsub.core.model.ProjectKind.TRANSLATE) {
                    item {
                        NoticeCard(
                            text = "Chưa có token máy chủ. Nhận dạng giọng nói cần máy chủ; nếu muốn dịch không cần token, chọn \"Dịch trên máy\" bên dưới (vẫn cần phụ đề nguồn).",
                            tone = NoticeTone.Warning,
                        )
                    }
                    item {
                        SecondaryButton(
                            text = "Nhập token trong Cài đặt",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onOpenSettings,
                        )
                    }
                }

                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("Video nguồn")
                            Spacer(Modifier.height(10.dp))
                            if (!project.hasVideo) {
                                Text(
                                    "Chưa có video. Chọn một video để bắt đầu.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                                Spacer(Modifier.height(10.dp))
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CharcoalCard),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.Movie,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            project.videoName ?: "Video đã chọn",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            buildString {
                                                if (project.durationMs > 0) append(Files.formatDuration(project.durationMs))
                                                if (project.uploadedBytes > 0) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append("đã tải ${Files.formatBytes(project.uploadedBytes)}")
                                                }
                                            }.ifBlank { "Chưa đọc được thời lượng" },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary,
                                        )
                                    }
                                    TextButton(onClick = { picker.launch(arrayOf("video/*", "audio/*")) }) {
                                        Text("Đổi")
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                            SecondaryButton(
                                text = if (project.hasVideo) "Chọn video khác" else "Chọn video",
                                icon = Icons.Filled.Movie,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !running,
                                onClick = { picker.launch(arrayOf("video/*", "audio/*")) },
                            )
                        }
                    }
                }

                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("Thiết lập dịch")
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DropdownField(
                                    label = "Nguồn",
                                    options = Languages.source,
                                    selected = Languages.source.firstOrNull { it.tag == project.sourceLang }
                                        ?: Languages.source.first(),
                                    optionLabel = { it.label },
                                    modifier = Modifier.weight(1f),
                                    enabled = !running,
                                    onSelect = { vm.setLanguages(it.tag, project.targetLang) },
                                )
                                DropdownField(
                                    label = "Đích",
                                    options = Languages.common,
                                    selected = Languages.common.firstOrNull { it.tag == project.targetLang }
                                        ?: Languages.common.first(),
                                    optionLabel = { it.label },
                                    modifier = Modifier.weight(1f),
                                    enabled = !running,
                                    onSelect = { vm.setLanguages(project.sourceLang, it.tag) },
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Nhận dạng giọng nói",
                                options = listOf("faster-whisper", "sherpa-whisper", "openai-api"),
                                selected = project.asrEngine,
                                optionLabel = {
                                    when (it) {
                                        "sherpa-whisper" -> "Sherpa Whisper (máy chủ)"
                                        "openai-api" -> "Whisper qua OpenAI API"
                                        else -> "Faster Whisper (máy chủ)"
                                    }
                                },
                                enabled = !running,
                                onSelect = { vm.setAsr(it) },
                            )
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Dịch bằng",
                                options = listOf("backend", "local"),
                                selected = project.translateEngine,
                                optionLabel = {
                                    if (it == "local") "Dịch trên máy (ML Kit)" else "Máy chủ HoangSub"
                                },
                                enabled = !running,
                                onSelect = { vm.setTranslateEngine(it) },
                            )
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Phong cách",
                                options = listOf("natural", "literal", "concise"),
                                selected = project.style,
                                optionLabel = {
                                    when (it) {
                                        "literal" -> "Sát nghĩa"
                                        "concise" -> "Ngắn gọn"
                                        else -> "Tự nhiên"
                                    }
                                },
                                enabled = !running,
                                onSelect = { vm.setStyle(it) },
                            )
                        }
                    }
                }

                item {
                    if (running) {
                        SecondaryButton(
                            text = "Huỷ tác vụ",
                            icon = Icons.Filled.Close,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { vm.cancel() },
                        )
                    } else {
                        PrimaryButton(
                            text = when {
                                project.status == ProjectStatus.READY -> "Chạy lại toàn bộ"
                                project.status == ProjectStatus.FAILED -> "Thử lại"
                                else -> "Bắt đầu xử lý"
                            },
                            icon = Icons.Filled.PlayArrow,
                            enabled = project.hasVideo,
                            onClick = { vm.start() },
                        )
                    }
                }

                if (project.segments.isNotEmpty()) {
                    item {
                        SectionTitle("Phụ đề (${project.segments.size} dòng)")
                    }
                    item {
                        HoangCard {
                            Column(Modifier.fillMaxWidth()) {
                                project.segments.take(6).forEach { cue ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                        Text(
                                            Timecode.formatSrt(cue.startMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.width(88.dp),
                                        )
                                        Text(
                                            cue.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (project.segments.size > 6) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "… và ${project.segments.size - 6} dòng nữa",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(
                                text = "Sửa phụ đề",
                                icon = Icons.Filled.Subtitles,
                                modifier = Modifier.weight(1f),
                                onClick = onEditSubtitles,
                            )
                            SecondaryButton(
                                text = "Xuất SRT",
                                icon = Icons.Filled.SaveAlt,
                                modifier = Modifier.weight(1f),
                                onClick = { vm.exportSrt() },
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(
                                text = "Lồng tiếng",
                                icon = Icons.Filled.GraphicEq,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenTts,
                            )
                            SecondaryButton(
                                text = "Ghi lên video",
                                icon = Icons.Filled.Movie,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenTools,
                            )
                        }
                    }
                }

                val outputPath = project.outputFile ?: project.audioFile
                if (!outputPath.isNullOrBlank()) {
                    val output = File(outputPath)
                    if (output.exists()) {
                        item {
                            HoangCard {
                                Column(Modifier.fillMaxWidth()) {
                                    SectionTitle("Tệp kết quả")
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        output.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        "${Files.formatBytes(output.length())} • ${Files.formatDate(output.lastModified())}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SecondaryButton(
                                            text = "Mở",
                                            icon = Icons.Filled.PlayArrow,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                runCatching {
                                                    Outputs.open(
                                                        context,
                                                        output,
                                                        Outputs.mimeFor(output.extension),
                                                    )
                                                }
                                            },
                                        )
                                        SecondaryButton(
                                            text = "Chia sẻ",
                                            icon = Icons.Filled.Share,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                runCatching {
                                                    Outputs.share(
                                                        context,
                                                        output,
                                                        Outputs.mimeFor(output.extension),
                                                    )
                                                }
                                            },
                                        )
                                        SecondaryButton(
                                            text = "Lưu",
                                            icon = Icons.Filled.SaveAlt,
                                            modifier = Modifier.weight(1f),
                                            onClick = { vm.exportOutput() },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    NoticeCard(
                        text = "Máy chủ miễn phí có thể mất 15–30 giây để khởi động. Ứng dụng tự thử lại khi mạng chập chờn và cho phép huỷ giữa chừng; video đã tải lên sẽ được dùng lại khi chạy tiếp.",
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectHeader(project: Project) {
    HoangCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CharcoalCard),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    project.kind.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${project.kind.label()} • ${Files.formatDate(project.createdAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
            StatChip(text = project.status.label(), color = project.status.color())
        }
    }
}
