package com.hoangsub.app.ui.srt

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.ui.components.ChipToggle
import com.hoangsub.app.ui.components.ConfirmDialog
import com.hoangsub.app.ui.components.DropdownField
import com.hoangsub.app.ui.components.EmptyState
import com.hoangsub.app.ui.components.ErrorBanner
import com.hoangsub.app.ui.components.HoangCard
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
import com.hoangsub.app.ui.theme.CharcoalBorder
import com.hoangsub.app.ui.theme.Danger
import com.hoangsub.app.ui.theme.Success
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.util.Files
import com.hoangsub.app.util.Outputs
import com.hoangsub.app.util.SubtitleIO
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.model.Cue
import com.hoangsub.core.model.Languages
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.SubtitleFormat
import com.hoangsub.core.subtitle.SubtitleCodec
import com.hoangsub.core.subtitle.SubtitleOps
import com.hoangsub.core.subtitle.Timecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SrtEditorViewModel(
    private val container: AppContainer,
    projectId: String?,
) : ViewModel() {

    var name by mutableStateOf("Phụ đề mới")
        private set
    var cues by mutableStateOf<List<Cue>>(emptyList())
        private set
    var project by mutableStateOf<Project?>(null)
        private set
    var loading by mutableStateOf(!projectId.isNullOrBlank())
        private set
    var busy by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var dirty by mutableStateOf(false)
        private set

    private val undoStack = ArrayDeque<List<Cue>>()

    init {
        if (!projectId.isNullOrBlank()) {
            viewModelScope.launch {
                val loaded = container.projects.load(projectId)
                if (loaded != null) {
                    project = loaded
                    cues = loaded.segments
                    name = loaded.name
                }
                loading = false
            }
        }
    }

    fun clearMessages() {
        message = null
        error = null
    }

    private fun mutate(block: (List<Cue>) -> List<Cue>) {
        undoStack.addLast(cues)
        if (undoStack.size > 20) undoStack.removeFirst()
        cues = SubtitleOps.reindex(block(cues))
        dirty = true
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        cues = previous
        dirty = true
        message = "Đã hoàn tác."
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            busy = true
            error = null
            message = null
            try {
                val text = withContext(Dispatchers.IO) { SubtitleIO.readText(container.appContext, uri) }
                val parsed = SubtitleCodec.parse(text)
                if (parsed.isEmpty()) {
                    throw IllegalStateException("Không đọc được dòng phụ đề nào trong tệp.")
                }
                undoStack.addLast(cues)
                cues = SubtitleOps.reindex(parsed.map { it.clamped() })
                if (name == "Phụ đề mới") {
                    name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                        ?.let { Files.sanitize(it) } ?: name
                }
                dirty = project == null
                message = "Đã nhập ${cues.size} dòng phụ đề."
            } catch (e: Exception) {
                error = e.message ?: "Không nhập được tệp phụ đề."
            } finally {
                busy = false
            }
        }
    }

    fun importText(text: String, sourceName: String) {
        try {
            val parsed = SubtitleCodec.parse(text)
            if (parsed.isEmpty()) {
                error = "Nội dung không có dòng phụ đề hợp lệ."
                return
            }
            undoStack.addLast(cues)
            cues = SubtitleOps.reindex(parsed.map { it.clamped() })
            name = Files.sanitize(sourceName)
            dirty = project == null
            message = "Đã nhập ${cues.size} dòng."
        } catch (e: Exception) {
            error = e.message ?: "Không đọc được phụ đề."
        }
    }

    fun addCue() {
        val last = cues.maxByOrNull { it.endMs }
        val start = last?.endMs ?: 0L
        val cue = Cue(
            id = (cues.maxOfOrNull { it.id } ?: 0L) + 1,
            startMs = start,
            endMs = start + 2000,
            text = "",
        )
        mutate { it + cue }
        message = "Đã thêm dòng mới. Chạm vào dòng để nhập nội dung."
    }

    fun update(cue: Cue) {
        if (cue.endMs <= cue.startMs) {
            error = "Thời gian kết thúc phải sau thời gian bắt đầu."
            return
        }
        mutate { SubtitleOps.update(it, cue.clamped()) }
        message = null
    }

    fun delete(id: Long) {
        mutate { SubtitleOps.delete(it, id) }
    }

    fun shift(deltaMs: Long) {
        if (deltaMs == 0L) return
        mutate { SubtitleOps.shift(it, deltaMs) }
        message = "Đã dịch thời gian ${if (deltaMs > 0) "+" else ""}${deltaMs} ms."
    }

    fun fixTiming() {
        mutate {
            SubtitleOps.fixOverlaps(SubtitleOps.ensureMinDuration(it, 700))
        }
        message = "Đã sửa chồng lấn và đảm bảo tối thiểu 0,7 giây mỗi dòng."
    }

    fun translate(targetLang: String, useBackend: Boolean, onDone: () -> Unit = {}) {
        if (cues.isEmpty()) {
            error = "Chưa có phụ đề để dịch."
            return
        }
        val currentProject = project
        if (useBackend && currentProject == null) {
            error = "Dịch bằng máy chủ cần mở từ một dự án. Hãy dùng dịch trên máy hoặc nhập tệp vào dự án."
            return
        }
        viewModelScope.launch {
            busy = true
            progress = 0
            error = null
            message = null
            val original = cues
            try {
                val result = if (useBackend) {
                    container.backend.translate(
                        projectId = currentProject!!.id,
                        targetLang = targetLang,
                        sourceLang = currentProject.sourceLang,
                        style = currentProject.style,
                        segments = original,
                        onUpdate = { job ->
                            progress = job.progress ?: progress
                        },
                        isCancelled = { false },
                    )
                } else {
                    container.localTranslator.translate(
                        sourceLang = currentProject?.sourceLang ?: "auto",
                        targetLang = targetLang,
                        cues = original,
                        onProgress = { percent, _ -> progress = percent },
                    )
                }
                when (result) {
                    is ApiResult.Ok -> {
                        val translated = if (useBackend) {
                            merge(original, result.value)
                        } else {
                            result.value
                        }
                        undoStack.addLast(cues)
                        cues = SubtitleOps.reindex(translated)
                        dirty = true
                        progress = 100
                        message = "Đã dịch ${cues.size} dòng sang ${Languages.label(targetLang)}."
                        onDone()
                    }
                    is ApiResult.Err -> {
                        error = result.error.message
                    }
                }
            } catch (e: Exception) {
                error = e.message ?: "Dịch thất bại."
            } finally {
                busy = false
            }
        }
    }

    private fun merge(originals: List<Cue>, translated: List<Cue>): List<Cue> {
        if (translated.isEmpty()) return originals
        val byId = translated.associateBy { it.id }
        return originals.mapIndexed { index, cue ->
            val match = byId[cue.id] ?: translated.getOrNull(index)
            if (match != null && match.text.isNotBlank()) cue.copy(text = match.text) else cue
        }
    }

    fun saveProject() {
        val current = project
        if (current == null) {
            error = "Phụ đề này chưa thuộc dự án nào. Hãy xuất tệp để lưu."
            return
        }
        viewModelScope.launch {
            try {
                val saved = container.projects.save(
                    current.copy(
                        name = name.ifBlank { current.name },
                        segments = cues,
                        status = com.hoangsub.core.model.ProjectStatus.READY,
                        message = "${cues.size} dòng phụ đề",
                        error = null,
                    ),
                )
                project = saved
                dirty = false
                message = "Đã lưu vào dự án."
            } catch (e: Exception) {
                error = e.message ?: "Không lưu được dự án."
            }
        }
    }

    fun export(format: SubtitleFormat) {
        if (cues.isEmpty()) {
            error = "Chưa có phụ đề để xuất."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = SubtitleIO.writeToCache(container.appContext, name, cues, format)
                val extension = when (format) {
                    SubtitleFormat.SRT -> "srt"
                    SubtitleFormat.VTT -> "vtt"
                    SubtitleFormat.ASS -> "ass"
                }
                val display = "${Files.sanitize(name)}.$extension"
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
                    error = e.message ?: "Không xuất được phụ đề."
                }
            }
        }
    }
}

@Composable
fun SrtEditorScreen(
    container: AppContainer,
    projectId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm = rememberViewModel("srt-$projectId") { SrtEditorViewModel(container, projectId) }

    var editing by remember { mutableStateOf<Cue?>(null) }
    var showShift by remember { mutableStateOf(false) }
    var showTranslate by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }

    BackHandler {
        if (vm.dirty) showDiscard = true else onBack()
    }

    ScreenScaffold(
        title = "Sửa phụ đề",
        onBack = { if (vm.dirty) showDiscard = true else onBack() },
        actions = {
            IconButton(onClick = { picker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream")) }) {
                Icon(Icons.Filled.FileOpen, contentDescription = "Nhập tệp phụ đề")
            }
            IconButton(onClick = { vm.undo() }) {
                Icon(Icons.Filled.Undo, contentDescription = "Hoàn tác")
            }
            if (vm.project != null) {
                IconButton(onClick = { vm.saveProject() }) {
                    Icon(Icons.Filled.Save, contentDescription = "Lưu vào dự án")
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = vm.name,
                            onValueChange = { },
                            readOnly = true,
                            label = { Text("Tên phụ đề") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                            singleLine = true,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${vm.cues.size} dòng",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(Modifier.width(10.dp))
                            if (vm.dirty) {
                                Text(
                                    "có thay đổi chưa lưu",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            if (vm.project != null) {
                                Text(
                                    "Dự án: ${vm.project?.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (vm.busy) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (vm.progress > 0) "Đang xử lý… ${vm.progress}%" else "Đang chuẩn bị…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(
                        text = "Thêm dòng",
                        icon = Icons.Filled.Add,
                        modifier = Modifier.weight(1f),
                        enabled = !vm.busy,
                        onClick = { vm.addCue() },
                    )
                    SecondaryButton(
                        text = "Đồng bộ",
                        icon = Icons.Filled.Subtitles,
                        modifier = Modifier.weight(1f),
                        enabled = !vm.busy,
                        onClick = { showShift = true },
                    )
                    SecondaryButton(
                        text = "Chuẩn hoá",
                        icon = Icons.Filled.Edit,
                        modifier = Modifier.weight(1f),
                        enabled = !vm.busy,
                        onClick = { vm.fixTiming() },
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = "Dịch phụ đề",
                        icon = Icons.Filled.Translate,
                        loading = vm.busy,
                        enabled = vm.cues.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        onClick = { showTranslate = true },
                    )
                    SecondaryButton(
                        text = "Xuất tệp",
                        icon = Icons.Filled.Download,
                        modifier = Modifier.weight(1f),
                        enabled = vm.cues.isNotEmpty(),
                        onClick = { showExport = true },
                    )
                }
            }

            if (vm.cues.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Subtitles,
                        title = "Chưa có phụ đề",
                        message = "Nhập tệp SRT/VTT/ASS hoặc thêm dòng mới để bắt đầu.",
                        action = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryButton(
                                    text = "Nhập tệp",
                                    icon = Icons.Filled.FileOpen,
                                    onClick = {
                                        picker.launch(
                                            arrayOf("text/*", "application/x-subrip", "application/octet-stream"),
                                        )
                                    },
                                )
                                SecondaryButton(
                                    text = "Thêm dòng",
                                    icon = Icons.Filled.Add,
                                    onClick = { vm.addCue() },
                                )
                            }
                        },
                    )
                }
            }

            itemsIndexed(vm.cues, key = { _, cue -> cue.id }) { index, cue ->
                CueRow(
                    index = index + 1,
                    cue = cue,
                    onClick = { editing = cue },
                    onDelete = { vm.delete(cue.id) },
                )
            }

            if (vm.cues.isNotEmpty()) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(
                            text = "Thêm dòng cuối",
                            icon = Icons.Filled.Add,
                            modifier = Modifier.weight(1f),
                            onClick = { vm.addCue() },
                        )
                        SecondaryButton(
                            text = "Lưu",
                            icon = Icons.Filled.Save,
                            modifier = Modifier.weight(1f),
                            enabled = vm.project != null,
                            onClick = { vm.saveProject() },
                        )
                    }
                }
                item {
                    NoticeCard(
                        text = "Mẹo: chạm vào một dòng để sửa thời gian và nội dung. Dùng \"Đồng bộ\" khi phụ đề lệch so với video (ví dụ phim có quảng cáo).",
                    )
                }
            }
        }
    }

    editing?.let { cue ->
        CueEditDialog(
            cue = cue,
            onDismiss = { editing = null },
            onSave = { updated ->
                vm.update(updated)
                editing = null
            },
        )
    }

    if (showShift) {
        ShiftDialog(
            onDismiss = { showShift = false },
            onApply = { delta ->
                vm.shift(delta)
                showShift = false
            },
        )
    }

    if (showTranslate) {
        TranslateDialog(
            canUseBackend = vm.project != null,
            defaultTarget = vm.project?.targetLang ?: container.settings.current.targetLang,
            onDismiss = { showTranslate = false },
            onTranslate = { target, backend ->
                vm.translate(target, backend) { showTranslate = false }
                if (vm.error == null) showTranslate = false
            },
        )
    }

    if (showExport) {
        ExportDialog(
            onDismiss = { showExport = false },
            onExport = { format ->
                vm.export(format)
                showExport = false
            },
        )
    }

    if (showDiscard) {
        ConfirmDialog(
            title = "Bỏ thay đổi?",
            message = "Có thay đổi chưa lưu trong phụ đề. Nếu rời đi, các thay đổi sẽ mất.",
            confirmText = "Rời đi",
            destructive = true,
            onConfirm = {
                showDiscard = false
                onBack()
            },
            onDismiss = { showDiscard = false },
        )
    }
}

@Composable
private fun CueRow(index: Int, cue: Cue, onClick: () -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalElevated,
        border = BorderStroke(1.dp, CharcoalBorder),
        onClick = onClick,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CharcoalCard),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    index.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${Timecode.formatSrt(cue.startMs)} → ${Timecode.formatSrt(cue.endMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    cue.text.ifBlank { "(chưa có nội dung)" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (cue.text.isBlank()) TextSecondary else TextPrimary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Xoá dòng",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun CueEditDialog(cue: Cue, onDismiss: () -> Unit, onSave: (Cue) -> Unit) {
    var start by remember(cue) { mutableStateOf(Timecode.formatSrt(cue.startMs)) }
    var end by remember(cue) { mutableStateOf(Timecode.formatSrt(cue.endMs)) }
    var text by remember(cue) { mutableStateOf(cue.text) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("Sửa dòng phụ đề", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = start,
                    onValueChange = { start = it },
                    label = { Text("Bắt đầu (HH:MM:SS,mmm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = end,
                    onValueChange = { end = it },
                    label = { Text("Kết thúc (HH:MM:SS,mmm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Nội dung") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(),
                )
                localError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val startMs = Timecode.parse(start)
                val endMs = Timecode.parse(end)
                if (startMs == null || endMs == null) {
                    localError = "Thời gian không hợp lệ. Ví dụ: 00:01:23,450"
                    return@TextButton
                }
                if (endMs <= startMs) {
                    localError = "Thời gian kết thúc phải sau thời gian bắt đầu."
                    return@TextButton
                }
                onSave(cue.copy(startMs = startMs, endMs = endMs, text = text))
            }) { Text("Lưu", color = MaterialTheme.colorScheme.secondary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Huỷ", color = TextSecondary) }
        },
    )
}

@Composable
private fun ShiftDialog(onDismiss: () -> Unit, onApply: (Long) -> Unit) {
    var input by remember { mutableStateOf("0") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("Đồng bộ thời gian", color = TextPrimary) },
        text = {
            Column {
                Text(
                    "Dịch toàn bộ phụ đề theo số giây. Dùng số âm nếu phụ đề hiện sớm hơn video.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Số giây (ví dụ 1.5 hoặc -2)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(),
                )
                localError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val seconds = Timecode.parseOffsetSeconds(input)
                if (seconds == null) {
                    localError = "Số giây không hợp lệ."
                    return@TextButton
                }
                onApply(seconds)
            }) { Text("Áp dụng", color = MaterialTheme.colorScheme.secondary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Huỷ", color = TextSecondary) }
        },
    )
}

@Composable
private fun TranslateDialog(
    canUseBackend: Boolean,
    defaultTarget: String,
    onDismiss: () -> Unit,
    onTranslate: (String, Boolean) -> Unit,
) {
    var target by remember { mutableStateOf(defaultTarget) }
    var backend by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("Dịch phụ đề", color = TextPrimary) },
        text = {
            Column {
                DropdownField(
                    label = "Ngôn ngữ đích",
                    options = Languages.common,
                    selected = Languages.common.firstOrNull { it.tag == target } ?: Languages.common.first(),
                    optionLabel = { it.label },
                    onSelect = { target = it.tag },
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipToggle(
                        text = "Trên máy (ML Kit)",
                        selected = !backend,
                        onClick = { backend = false },
                    )
                    ChipToggle(
                        text = "Máy chủ",
                        selected = backend,
                        onClick = { if (canUseBackend) backend = true },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (backend) {
                        "Máy chủ dịch theo phong cách của dự án và có thể dùng ngữ cảnh tốt hơn. Cần token."
                    } else {
                        "ML Kit dịch từng dòng trên máy, không gửi nội dung lên máy chủ. Lần đầu cần mạng để tải model."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onTranslate(target, backend) }) {
                Text("Bắt đầu dịch", color = MaterialTheme.colorScheme.secondary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Huỷ", color = TextSecondary) }
        },
    )
}

@Composable
private fun ExportDialog(onDismiss: () -> Unit, onExport: (SubtitleFormat) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("Xuất phụ đề", color = TextPrimary) },
        text = {
            Column {
                Text(
                    "Tệp được lưu vào thư mục Download của máy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(8.dp))
                SubtitleFormat.entries.forEach { format ->
                    TextButton(
                        onClick = { onExport(format) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "${format.name} (.${format.name.lowercase()})",
                            modifier = Modifier.fillMaxWidth(),
                            color = TextPrimary,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng", color = TextSecondary) }
        },
    )
}
