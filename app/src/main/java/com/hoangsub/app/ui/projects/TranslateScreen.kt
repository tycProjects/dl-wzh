package com.hoangsub.app.ui.projects

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.media.MediaInfo
import com.hoangsub.app.ui.color
import com.hoangsub.app.ui.components.DropdownField
import com.hoangsub.app.ui.components.HoangCard
import com.hoangsub.app.ui.components.NoticeCard
import com.hoangsub.app.ui.components.NoticeTone
import com.hoangsub.app.ui.components.PrimaryButton
import com.hoangsub.app.ui.components.ScreenScaffold
import com.hoangsub.app.ui.components.SecondaryButton
import com.hoangsub.app.ui.components.SectionTitle
import com.hoangsub.app.ui.components.fieldColors
import com.hoangsub.app.ui.label
import com.hoangsub.app.ui.theme.CharcoalCard
import com.hoangsub.app.ui.theme.CharcoalElevated
import com.hoangsub.app.ui.theme.CharcoalBorder
import com.hoangsub.app.ui.theme.Danger
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.util.Files
import com.hoangsub.core.model.Languages
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.ProjectKind
import kotlinx.coroutines.launch

private data class AsrChoice(val id: String, val label: String)
private data class EngineChoice(val id: String, val label: String)
private data class StyleChoice(val id: String, val label: String)

private val asrChoices = listOf(
    AsrChoice("faster-whisper", "Faster Whisper (máy chủ)"),
    AsrChoice("sherpa-whisper", "Sherpa Whisper (máy chủ)"),
    AsrChoice("openai-api", "Whisper qua OpenAI API"),
)
private val engineChoices = listOf(
    EngineChoice("backend", "Máy chủ HoangSub"),
    EngineChoice("local", "Dịch trên máy (ML Kit)"),
)
private val styleChoices = listOf(
    StyleChoice("natural", "Tự nhiên"),
    StyleChoice("literal", "Sát nghĩa"),
    StyleChoice("concise", "Ngắn gọn"),
)

@Composable
fun TranslateScreen(
    container: AppContainer,
    onOpenProject: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val allProjects by container.projects.projects.collectAsStateWithLifecycle()

    var selectedUri by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var info by remember { mutableStateOf<MediaInfo?>(null) }
    var probing by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var sourceLang by rememberSaveable { mutableStateOf(settings.sourceLang) }
    var targetLang by rememberSaveable { mutableStateOf(settings.targetLang) }
    var asrEngine by rememberSaveable { mutableStateOf(settings.asrEngine) }
    var translateEngine by rememberSaveable { mutableStateOf(settings.translateEngine) }
    var style by rememberSaveable { mutableStateOf(settings.translateStyle) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            selectedUri = uri.toString()
            error = null
        }
    }

    LaunchedEffect(Unit) {
        container.projects.refresh()
        val shared = container.pendingSharedUri
        if (shared != null) {
            selectedUri = shared.toString()
            container.pendingSharedUri = null
        }
    }

    LaunchedEffect(selectedUri) {
        val value = selectedUri ?: return@LaunchedEffect
        probing = true
        error = null
        try {
            val uri = Uri.parse(value)
            val media = container.media.probe(uri)
            info = media
            if (name.isBlank()) {
                name = Files.sanitize(media.displayName.substringBeforeLast('.'), "Video dịch")
            }
        } catch (e: Exception) {
            error = e.message ?: "Không đọc được video đã chọn."
        } finally {
            probing = false
        }
    }

    val translateProjects = allProjects.filter { it.kind == ProjectKind.TRANSLATE }.take(4)

    ScreenScaffold(title = "Dịch video", onBack = null) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!settings.hasToken) {
                item {
                    NoticeCard(
                        text = "Dịch bằng máy chủ cần token. Bạn vẫn có thể dùng OCR, TTS thiết bị, cắt video và dịch trên máy. Nhập token trong Cài đặt để bật pipeline máy chủ.",
                        tone = NoticeTone.Warning,
                    )
                }
                item {
                    SecondaryButton(
                        text = "Nhập token máy chủ",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenSettings,
                    )
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        if (selectedUri == null) {
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(CharcoalCard),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.CloudUpload,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "Chọn video cần dịch",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "MP4, MKV, MOV, WEBM, MP3, M4A… Tệp được sao chép vào bộ nhớ đệm trước khi tải lên.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                                Spacer(Modifier.height(14.dp))
                                PrimaryButton(
                                    text = "Chọn video từ máy",
                                    icon = Icons.Filled.Movie,
                                    onClick = { picker.launch(arrayOf("video/*", "audio/*")) },
                                )
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CharcoalCard),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Movie,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        info?.displayName ?: "Video đã chọn",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        buildString {
                                            if (info != null && info!!.durationMs > 0) {
                                                append(Files.formatDuration(info!!.durationMs))
                                            }
                                            if (info != null && info!!.sizeBytes > 0) {
                                                if (isNotEmpty()) append(" • ")
                                                append(Files.formatBytes(info!!.sizeBytes))
                                            }
                                            if (info != null && info!!.width > 0) {
                                                if (isNotEmpty()) append(" • ")
                                                append("${info!!.width}×${info!!.height}")
                                            }
                                            if (isEmpty()) append("Đang đọc thông tin…")
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary,
                                    )
                                }
                                if (probing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                                TextButton(onClick = { picker.launch(arrayOf("video/*", "audio/*")) }) {
                                    Text("Đổi")
                                }
                            }
                        }
                    }
                }
            }

            if (error != null) {
                item {
                    NoticeCard(text = error!!, tone = NoticeTone.Warning)
                }
            }

            if (selectedUri != null) {
                item {
                    SectionTitle("Thông tin dự án")
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Tên dự án") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = com.hoangsub.app.ui.components.fieldColors(),
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DropdownField(
                            label = "Ngôn ngữ nguồn",
                            options = Languages.source,
                            selected = Languages.source.firstOrNull { it.tag == sourceLang } ?: Languages.source.first(),
                            optionLabel = { it.label },
                            modifier = Modifier.weight(1f),
                            onSelect = { sourceLang = it.tag },
                        )
                        DropdownField(
                            label = "Ngôn ngữ đích",
                            options = Languages.common,
                            selected = Languages.common.firstOrNull { it.tag == targetLang } ?: Languages.common.first(),
                            optionLabel = { it.label },
                            modifier = Modifier.weight(1f),
                            onSelect = { targetLang = it.tag },
                        )
                    }
                }
                item {
                    DropdownField(
                        label = "Nhận dạng giọng nói",
                        options = asrChoices,
                        selected = asrChoices.firstOrNull { it.id == asrEngine } ?: asrChoices.first(),
                        optionLabel = { it.label },
                        onSelect = { asrEngine = it.id },
                    )
                }
                item {
                    DropdownField(
                        label = "Dịch bằng",
                        options = engineChoices,
                        selected = engineChoices.firstOrNull { it.id == translateEngine } ?: engineChoices.first(),
                        optionLabel = { it.label },
                        onSelect = { translateEngine = it.id },
                    )
                }
                item {
                    DropdownField(
                        label = "Phong cách dịch",
                        options = styleChoices,
                        selected = styleChoices.firstOrNull { it.id == style } ?: styleChoices.first(),
                        optionLabel = { it.label },
                        onSelect = { style = it.id },
                    )
                }
                if (translateEngine == "local") {
                    item {
                        NoticeCard(
                            text = "ML Kit dịch trên máy: lần đầu cần mạng để tải model ngôn ngữ, sau đó dùng offline. Chất lượng thấp hơn máy chủ nhưng không cần token.",
                        )
                    }
                }
                item {
                    PrimaryButton(
                        text = "Tạo dự án và mở",
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        loading = creating,
                        onClick = {
                            val video = selectedUri ?: return@PrimaryButton
                            scope.launch {
                                creating = true
                                error = null
                                try {
                                    val project = container.projects.create(
                                        name = name.ifBlank { "Video dịch" },
                                        kind = ProjectKind.TRANSLATE,
                                    )
                                    val saved = container.projects.save(
                                        project.copy(
                                            videoUri = video,
                                            videoName = info?.displayName,
                                            durationMs = info?.durationMs ?: 0,
                                            sourceLang = sourceLang,
                                            targetLang = targetLang,
                                            asrEngine = asrEngine,
                                            translateEngine = translateEngine,
                                            style = style,
                                            message = "Sẵn sàng chạy.",
                                        ),
                                    )
                                    onOpenProject(saved.id)
                                } catch (e: Exception) {
                                    error = e.message ?: "Không tạo được dự án."
                                } finally {
                                    creating = false
                                }
                            }
                        },
                    )
                }
            }

            if (translateProjects.isNotEmpty()) {
                item {
                    SectionTitle("Dự án dịch gần đây")
                }
                items(translateProjects, key = { it.id }) { project ->
                    RecentProjectRow(project = project, onClick = { onOpenProject(project.id) })
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                NoticeCard(
                    text = "Mẹo: với video dài, hãy giữ ứng dụng ở foreground lần đầu để quá trình tải lên không bị hệ thống tạm dừng. Tiến trình chạy trong foreground service kèm thông báo huỷ.",
                )
            }
        }
    }
}

@Composable
private fun RecentProjectRow(project: Project, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CharcoalElevated,
        border = BorderStroke(1.dp, CharcoalBorder),
        onClick = onClick,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Movie,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${project.status.label()} • ${Files.formatDate(project.updatedAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = project.status.color(),
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
