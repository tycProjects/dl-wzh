package com.hoangsub.app.ui.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.viewModelScope
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.media.MediaInfo
import com.hoangsub.app.media.VideoEditor
import com.hoangsub.app.ocr.OcrRegion
import com.hoangsub.app.ocr.OcrScript
import com.hoangsub.app.ui.components.DropdownField
import com.hoangsub.app.ui.components.ErrorBanner
import com.hoangsub.app.ui.components.HoangCard
import com.hoangsub.app.ui.components.LabeledSlider
import com.hoangsub.app.ui.components.NoticeCard
import com.hoangsub.app.ui.components.NoticeTone
import com.hoangsub.app.ui.components.PrimaryButton
import com.hoangsub.app.ui.components.ScreenScaffold
import com.hoangsub.app.ui.components.SecondaryButton
import com.hoangsub.app.ui.components.SectionTitle
import com.hoangsub.app.ui.rememberViewModel
import com.hoangsub.app.ui.theme.CharcoalCard
import com.hoangsub.app.ui.theme.CharcoalElevated
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.util.Files
import com.hoangsub.app.util.Outputs
import com.hoangsub.app.util.SubtitleIO
import com.hoangsub.core.model.Cue
import com.hoangsub.core.model.Languages
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.ProjectKind
import com.hoangsub.core.model.ProjectStatus
import com.hoangsub.core.model.SubtitleFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class ToolMode(val label: String, val hint: String) {
    TRIM("Cắt video", "Chọn đoạn cần giữ"),
    AUDIO("Tách âm thanh", "Xuất âm thanh M4A (AAC)"),
    COMPRESS("Nén video", "Giảm độ phân giải để nhẹ hơn"),
    BURN("Ghi phụ đề", "Ghi cứng phụ đề lên hình"),
    OCR("OCR phụ đề", "Đọc chữ trên video thành SRT"),
}

class VideoToolsViewModel(
    private val container: AppContainer,
    projectId: String?,
) : ViewModel() {

    var videoUri by mutableStateOf<Uri?>(null)
        private set
    var info by mutableStateOf<MediaInfo?>(null)
        private set
    var mode by mutableStateOf(ToolMode.TRIM)
        private set
    var startSec by mutableStateOf(0f)
        private set
    var endSec by mutableStateOf(1f)
        private set
    var height by mutableStateOf(720)
        private set
    var cues by mutableStateOf<List<Cue>>(emptyList())
        private set
    var cueSourceLabel by mutableStateOf<String?>(null)
        private set
    var subtitleProjects by mutableStateOf<List<Project>>(emptyList())
        private set
    var running by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0)
        private set
    var result by mutableStateOf<File?>(null)
        private set
    var resultProjectId by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    var position by mutableStateOf(container.settings.current.defaultPosition)
        private set
    var fontSize by mutableStateOf(container.settings.current.defaultFontSize)
        private set
    var color by mutableStateOf(container.settings.current.defaultColor)
        private set

    var ocrScript by mutableStateOf(OcrScript.LATIN)
        private set
    var ocrRegion by mutableStateOf(OcrRegion.BOTTOM)
        private set
    var ocrIntervalMs by mutableStateOf(1500L)
        private set

    var ocrRunning by mutableStateOf(false)
        private set
    var ocrProcessed by mutableStateOf(0)
        private set

    private var exportJob: Job? = null
    private var cancelled = false

    init {
        viewModelScope.launch {
            container.projects.refresh()
            subtitleProjects = container.projects.projects.value.filter { it.segments.isNotEmpty() }
            if (!projectId.isNullOrBlank()) {
                val project = container.projects.load(projectId)
                if (project != null) {
                    project.videoUri?.let { uri ->
                        videoUri = Uri.parse(uri)
                        val media = runCatching { container.media.probe(Uri.parse(uri)) }.getOrNull()
                        if (media != null) {
                            info = media
                            startSec = 0f
                            endSec = (media.durationMs / 1000f).coerceAtLeast(1f)
                        }
                    }
                    if (project.segments.isNotEmpty()) {
                        cues = project.segments
                        cueSourceLabel = project.name
                        mode = ToolMode.BURN
                    }
                }
            }
        }
    }

    fun chooseVideo(uri: Uri) {
        viewModelScope.launch {
            error = null
            result = null
            try {
                val media = container.media.probe(uri)
                videoUri = uri
                info = media
                startSec = 0f
                endSec = (media.durationMs / 1000f).coerceAtLeast(1f)
                if (media.durationMs <= 0) {
                    error = "Không đọc được thời lượng video. Một số định dạng có thể không được hỗ trợ."
                }
            } catch (e: Exception) {
                error = e.message ?: "Không đọc được video."
            }
        }
    }

    fun setMode(value: ToolMode) {
        mode = value
        error = null
        message = null
    }

    fun setRange(start: Float, end: Float) {
        startSec = start.coerceIn(0f, endSec)
        endSec = end.coerceAtLeast(startSec + 0.5f)
            .coerceAtMost((info?.durationMs ?: 0L) / 1000f)
    }

    fun setHeight(value: Int) {
        height = value
    }

    fun setProject(projectId: String) {
        val project = subtitleProjects.firstOrNull { it.id == projectId } ?: return
        if (project.segments.isEmpty()) {
            error = "Dự án này chưa có phụ đề."
            return
        }
        cues = project.segments
        cueSourceLabel = project.name
        if (videoUri == null) {
            project.videoUri?.let { uri ->
                videoUri = Uri.parse(uri)
                val media = runCatching { container.media.probe(Uri.parse(uri)) }.getOrNull()
                if (media != null) {
                    info = media
                    startSec = 0f
                    endSec = (media.durationMs / 1000f).coerceAtLeast(1f)
                }
            }
        }
        message = "Đã dùng ${project.segments.size} dòng phụ đề từ \"${project.name}\"."
    }

    fun importSrt(uri: Uri) {
        viewModelScope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    val text = SubtitleIO.readText(container.appContext, uri)
                    com.hoangsub.core.subtitle.SubtitleCodec.parse(text)
                }
                if (parsed.isEmpty()) {
                    error = "Tệp không có dòng phụ đề hợp lệ."
                    return@launch
                }
                cues = parsed
                cueSourceLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Tệp phụ đề"
                message = "Đã nhập ${parsed.size} dòng phụ đề."
            } catch (e: Exception) {
                error = e.message ?: "Không đọc được tệp phụ đề."
            }
        }
    }

    fun setSubtitleStyle(font: Int, pos: String, hex: String) {
        fontSize = font.coerceIn(16, 160)
        position = pos
        color = hex
    }

    fun setOcrScript(script: OcrScript) {
        ocrScript = script
    }

    fun setOcrRegion(region: OcrRegion) {
        ocrRegion = region
    }

    fun setOcrInterval(ms: Long) {
        ocrIntervalMs = ms
    }

    fun clearMessages() {
        error = null
        message = null
    }

    fun cancel() {
        cancelled = true
        exportJob?.cancel()
        running = false
        message = "Đã huỷ tác vụ."
    }

    fun run() {
        if (running) return
        val uri = videoUri
        if (uri == null) {
            error = "Hãy chọn video trước."
            return
        }
        if (mode == ToolMode.BURN && cues.isEmpty()) {
            error = "Hãy chọn dự án có phụ đề hoặc nhập tệp SRT."
            return
        }
        if (mode == ToolMode.OCR) {
            runOcr(uri)
            return
        }
        val media = info
        val duration = media?.durationMs ?: 0L
        val startMs = (startSec * 1000).toLong()
        val endMs = (endSec * 1000).toLong()
        if (duration > 0 && endMs > duration + 1000) {
            error = "Đoạn chọn vượt quá thời lượng video."
            return
        }
        if (endMs <= startMs) {
            error = "Thời gian kết thúc phải sau thời gian bắt đầu."
            return
        }

        val baseName = (info?.displayName?.substringBeforeLast('.') ?: "video")
            .let { Files.sanitize(it, "video") }
        val suffix = when (mode) {
            ToolMode.TRIM -> "_cat"
            ToolMode.AUDIO -> "_audio"
            ToolMode.COMPRESS -> "_${height}p"
            else -> "_phude"
        }
        val output = Outputs.newFile(container.appContext, baseName + suffix, "mp4", "tools")
        val request = VideoEditor.Request(
            input = uri,
            output = output,
            startMs = startMs,
            endMs = endMs,
            height = when (mode) {
                ToolMode.COMPRESS -> height
                else -> null
            },
            removeVideo = mode == ToolMode.AUDIO,
            removeAudio = false,
            cues = if (mode == ToolMode.BURN) cues else emptyList(),
            fontSize = fontSize,
            color = color,
            position = position,
        )

        cancelled = false
        running = true
        progress = 0
        error = null
        message = null
        result = null
        exportJob = viewModelScope.launch {
            try {
                val file = container.videoEditor.export(request) { value -> progress = value }
                result = file
                progress = 100
                message = "Đã tạo ${file.name} (${Files.formatBytes(file.length())})."
                val project = container.projects.create(
                    name = "${baseName} • ${mode.label}",
                    kind = ProjectKind.VIDEO_TOOL,
                )
                container.projects.save(
                    project.copy(
                        videoUri = uri.toString(),
                        videoName = info?.displayName,
                        durationMs = (endMs - startMs).coerceAtLeast(0),
                        operation = mode.name.lowercase(Locale.US),
                        startMs = startMs,
                        endMs = endMs,
                        position = position,
                        fontSize = fontSize,
                        subtitleColor = color,
                        segments = if (mode == ToolMode.BURN) cues else emptyList(),
                        outputFile = file.absolutePath,
                        status = ProjectStatus.READY,
                        progress = 100,
                        message = mode.label,
                    ),
                )
                resultProjectId = project.id
                if (container.settings.current.autoSaveOutputs) {
                    saveResult(auto = true)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                message = "Đã huỷ."
            } catch (e: Exception) {
                error = e.message ?: "Không xử lý được video."
            } finally {
                running = false
            }
        }
    }

    private fun runOcr(uri: Uri) {
        val media = info
        val interval = ocrIntervalMs.coerceIn(300, 10_000)
        val maxFrames = if ((media?.durationMs ?: 0) > 0) {
            ((media!!.durationMs / interval) + 1).coerceAtMost(600).toInt()
        } else {
            300
        }
        cancelled = false
        ocrRunning = true
        ocrProcessed = 0
        progress = 0
        error = null
        message = null
        exportJob = viewModelScope.launch {
            try {
                val resultCues = container.ocr.ocrVideo(
                    uri = uri,
                    script = ocrScript,
                    region = ocrRegion,
                    intervalMs = interval,
                    maxFrames = maxFrames,
                    onProgress = { processed, found ->
                        ocrProcessed = processed
                        progress = ((processed * 100) / maxFrames.coerceAtLeast(1)).coerceIn(0, 100)
                        message = "Đã đọc $processed khung hình, $found khung có chữ…"
                    },
                    isCancelled = { cancelled },
                )
                if (cancelled) {
                    message = "Đã huỷ OCR."
                    return@launch
                }
                if (resultCues.isEmpty()) {
                    error = "Không tìm thấy phụ đề trong vùng đã chọn. Thử vùng khác, đổi ngôn ngữ chữ hoặc giảm khoảng cách lấy mẫu."
                    return@launch
                }
                cues = resultCues
                val project = container.projects.create(
                    name = "${info?.displayName?.substringBeforeLast('.') ?: "Video"} • OCR",
                    kind = ProjectKind.OCR,
                )
                container.projects.save(
                    project.copy(
                        videoUri = uri.toString(),
                        videoName = info?.displayName,
                        durationMs = info?.durationMs ?: 0,
                        segments = resultCues,
                        sourceLang = "auto",
                        status = ProjectStatus.READY,
                        message = "${resultCues.size} dòng OCR",
                        srtFile = runCatching {
                            SubtitleIO.writeToCache(
                                container.appContext,
                                project.name,
                                resultCues,
                                SubtitleFormat.SRT,
                            ).absolutePath
                        }.getOrNull(),
                    ),
                )
                resultProjectId = project.id
                progress = 100
                message = "Đã tạo ${resultCues.size} dòng phụ đề từ OCR. Mở dự án để sửa hoặc dịch."
                subtitleProjects = container.projects.projects.value.filter { it.segments.isNotEmpty() }
            } catch (e: kotlinx.coroutines.CancellationException) {
                message = "Đã huỷ OCR."
            } catch (e: Exception) {
                error = e.message ?: "OCR thất bại."
            } finally {
                ocrRunning = false
            }
        }
    }

    fun saveResult(auto: Boolean = false) {
        val file = result ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val display = "${Files.sanitize("HoangSub_${file.nameWithoutExtension}")}.${file.extension}"
                Outputs.publishToDownloads(
                    container.appContext,
                    file,
                    display,
                    Outputs.mimeFor(file.extension),
                ).getOrThrow()
                withContext(Dispatchers.Main) {
                    message = if (auto) {
                        "Đã tự động lưu $display vào Download."
                    } else {
                        "Đã lưu $display vào Download."
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    error = e.message ?: "Không lưu được tệp."
                }
            }
        }
    }

    fun share(context: android.content.Context) {
        val file = result ?: return
        runCatching {
            Outputs.share(context, file, Outputs.mimeFor(file.extension))
        }.onFailure { error = it.message ?: "Không chia sẻ được tệp." }
    }

    fun open(context: android.content.Context) {
        val file = result ?: return
        runCatching {
            Outputs.open(context, file, Outputs.mimeFor(file.extension))
        }.onFailure { error = it.message ?: "Không mở được tệp." }
    }
}

@Composable
fun VideoToolsScreen(
    container: AppContainer,
    projectId: String,
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
) {
    val context = LocalContext.current
    val vm = rememberViewModel("tools-$projectId") { VideoToolsViewModel(container, projectId) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.chooseVideo(uri)
    }
    val srtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importSrt(uri)
    }

    ScreenScaffold(title = "Công cụ video", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Video nguồn")
                        Spacer(Modifier.height(8.dp))
                        val media = vm.info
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
                                    media?.displayName ?: "Chưa chọn video",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (media != null && media.durationMs > 0) {
                                        "${Files.formatDuration(media.durationMs)} • ${Files.formatBytes(media.sizeBytes)}"
                                    } else {
                                        "Chọn video để bắt đầu"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton(
                            text = if (vm.videoUri == null) "Chọn video" else "Đổi video",
                            icon = Icons.Filled.Movie,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !vm.running && !vm.ocrRunning,
                            onClick = { videoPicker.launch(arrayOf("video/*", "audio/*")) },
                        )
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolMode.entries.take(3).forEach { tool ->
                        ToolChip(
                            mode = tool,
                            selected = vm.mode == tool,
                            modifier = Modifier.weight(1f),
                            onClick = { vm.setMode(tool) },
                        )
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolMode.entries.drop(3).forEach { tool ->
                        ToolChip(
                            mode = tool,
                            selected = vm.mode == tool,
                            modifier = Modifier.weight(1f),
                            onClick = { vm.setMode(tool) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }

            item {
                Text(
                    vm.mode.hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }

            if (vm.mode != ToolMode.OCR) {
                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("Đoạn xử lý")
                            val maxSec = ((vm.info?.durationMs ?: 0L) / 1000f).coerceAtLeast(1f)
                            val end = vm.endSec.coerceIn(0.5f, maxSec)
                            val start = vm.startSec.coerceIn(0f, (end - 0.5f).coerceAtLeast(0f))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${formatClock(start.toLong())} → ${formatClock(end.toLong())}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            RangeSlider(
                                value = start..end,
                                onValueChange = { range -> vm.setRange(range.start, range.endInclusive) },
                                valueRange = 0f..maxSec,
                            )
                            Text(
                                "Video sẽ được xử lý trên máy, không cần tải lên máy chủ.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            if (vm.mode == ToolMode.COMPRESS) {
                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("Độ phân giải")
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1080, 720, 480).forEach { value ->
                                    SecondaryButton(
                                        text = "${value}p",
                                        modifier = Modifier.weight(1f),
                                        onClick = { vm.setHeight(value) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Đang chọn ${vm.height}p. Video được giải mã và mã hoá lại bằng Media3.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            if (vm.mode == ToolMode.BURN) {
                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("Phụ đề để ghi")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                vm.cueSourceLabel?.let { "$it • ${vm.cues.size} dòng" } ?: "Chưa chọn phụ đề",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (vm.cues.isEmpty()) TextSecondary else TextPrimary,
                            )
                            Spacer(Modifier.height(10.dp))
                            if (vm.subtitleProjects.isNotEmpty()) {
                                DropdownField(
                                    label = "Chọn từ dự án",
                                    options = vm.subtitleProjects,
                                    selected = vm.subtitleProjects.firstOrNull { it.name == vm.cueSourceLabel }
                                        ?: vm.subtitleProjects.first(),
                                    optionLabel = { "${it.name} (${it.segments.size} dòng)" },
                                    onSelect = { vm.setProject(it.id) },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton(
                                text = "Nhập tệp SRT/VTT/ASS",
                                icon = Icons.Filled.Subtitles,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { srtPicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream")) },
                            )
                            Spacer(Modifier.height(10.dp))
                            LabeledSlider(
                                label = "Cỡ chữ (theo khung 1080p)",
                                value = vm.fontSize.toFloat(),
                                range = 16f..120f,
                                valueText = { "${it.toInt()} px" },
                                onValueChange = { vm.setSubtitleStyle(it.toInt(), vm.position, vm.color) },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("bottom" to "Dưới", "middle" to "Giữa", "top" to "Trên").forEach { (value, label) ->
                                    SecondaryButton(
                                        text = label,
                                        modifier = Modifier.weight(1f),
                                        onClick = { vm.setSubtitleStyle(vm.fontSize, value, vm.color) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (vm.mode == ToolMode.OCR) {
                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("OCR chạy trên máy")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "ML Kit đọc chữ trực tiếp từ khung hình. Không gửi video lên máy chủ. Với video dài, ứng dụng giới hạn 600 khung mẫu.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Loại chữ",
                                options = OcrScript.entries,
                                selected = vm.ocrScript,
                                optionLabel = { it.label },
                                onSelect = { vm.setOcrScript(it) },
                            )
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Vùng đọc",
                                options = OcrRegion.entries,
                                selected = vm.ocrRegion,
                                optionLabel = { it.label },
                                onSelect = { vm.setOcrRegion(it) },
                            )
                            Spacer(Modifier.height(10.dp))
                            DropdownField(
                                label = "Khoảng cách lấy mẫu",
                                options = listOf(500L, 1000L, 1500L, 2000L, 3000L),
                                selected = vm.ocrIntervalMs,
                                optionLabel = {
                                    if (it < 1000) "$it ms" else "${it / 1000} giây"
                                },
                                onSelect = { vm.setOcrInterval(it) },
                            )
                            if (vm.ocrRunning) {
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Đã xử lý ${vm.ocrProcessed} khung • ${vm.progress}%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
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
                if (vm.running || vm.ocrRunning) {
                    Column {
                        PrimaryButton(
                            text = "Đang xử lý… ${vm.progress}%",
                            loading = true,
                            onClick = {},
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(
                            text = "Huỷ",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { vm.cancel() },
                        )
                    }
                } else {
                    PrimaryButton(
                        text = when (vm.mode) {
                            ToolMode.OCR -> "Bắt đầu OCR"
                            ToolMode.TRIM -> "Cắt video"
                            ToolMode.AUDIO -> "Tách âm thanh"
                            ToolMode.COMPRESS -> "Nén video"
                            ToolMode.BURN -> "Ghi phụ đề lên video"
                        },
                        icon = when (vm.mode) {
                            ToolMode.TRIM -> Icons.Filled.ContentCut
                            ToolMode.AUDIO -> Icons.Filled.GraphicEq
                            ToolMode.OCR -> Icons.Filled.TextSnippet
                            else -> Icons.Filled.Build
                        },
                        enabled = vm.videoUri != null,
                        onClick = { vm.run() },
                    )
                }
            }

            vm.resultProjectId?.let { id ->
                item {
                    SecondaryButton(
                        text = "Mở dự án kết quả",
                        icon = Icons.Filled.Subtitles,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenProject(id) },
                    )
                }
            }

            vm.result?.let { file ->
                item {
                    HoangCard {
                        Column(Modifier.fillMaxWidth()) {
                            SectionTitle("Tệp kết quả")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                file.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${Files.formatBytes(file.length())} • ${Files.formatDate(file.lastModified())}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryButton(
                                    text = "Mở",
                                    icon = Icons.Filled.Movie,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.open(context) },
                                )
                                SecondaryButton(
                                    text = "Lưu",
                                    icon = Icons.Filled.SaveAlt,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.saveResult() },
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

            if (vm.videoUri == null) {
                item {
                    NoticeCard(
                        text = "Chọn video từ máy để dùng các công cụ cắt, nén, tách âm thanh, ghi phụ đề và OCR. Mọi thao tác video đều chạy trên thiết bị.",
                    )
                }
            } else if (vm.mode == ToolMode.AUDIO) {
                item {
                    NoticeCard(
                        text = "Tệp tách ra là âm thanh AAC trong vỏ MP4 (đuôi .mp4). Bạn có thể phát hoặc chia sẻ trực tiếp; muốn MP3 hãy dùng API chuyển đổi của máy chủ trong tương lai.",
                        tone = NoticeTone.Info,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolChip(
    mode: ToolMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else CharcoalCard,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else com.hoangsub.app.ui.theme.CharcoalBorder,
        ),
        modifier = modifier.clickable { onClick() },
    ) {
        Text(
            mode.label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatClock(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
