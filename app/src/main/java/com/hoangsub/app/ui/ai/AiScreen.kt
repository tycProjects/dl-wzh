package com.hoangsub.app.ui.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.hoangsub.app.ai.AiClient
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.ui.components.ChipToggle
import com.hoangsub.app.ui.components.DropdownField
import com.hoangsub.app.ui.components.NoticeCard
import com.hoangsub.app.ui.components.NoticeTone
import com.hoangsub.app.ui.components.ScreenScaffold
import com.hoangsub.app.ui.components.fieldColors
import com.hoangsub.app.ui.rememberViewModel
import com.hoangsub.app.ui.theme.AccentGradient
import com.hoangsub.app.ui.theme.CharcoalCard
import com.hoangsub.app.ui.theme.CharcoalElevated
import com.hoangsub.app.ui.theme.CharcoalBorder
import com.hoangsub.app.ui.theme.Danger
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.model.Project
import kotlinx.coroutines.launch

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
)

class AiViewModel(private val container: AppContainer) : ViewModel() {

    var messages by mutableStateOf<List<ChatMessage>>(emptyList())
        private set
    var input by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var projects by mutableStateOf<List<Project>>(emptyList())
        private set
    var selectedProjectId by mutableStateOf("")
        private set

    private var nextId = 1L

    init {
        viewModelScope.launch {
            container.projects.refresh()
            projects = container.projects.projects.value.filter { it.segments.isNotEmpty() }
        }
    }

    fun setInput(value: String) {
        input = value.take(20_000)
    }

    fun clearMessages() {
        error = null
    }

    fun reset() {
        messages = emptyList()
        input = ""
        error = null
    }

    fun appendPrompt(prompt: String) {
        input = if (input.isBlank()) prompt else "$input\n$prompt"
    }

    fun useProject(projectId: String) {
        selectedProjectId = projectId
        val project = projects.firstOrNull { it.id == projectId } ?: return
        val content = project.segments.joinToString("\n") { it.text.trim() }.take(12_000)
        if (content.isBlank()) {
            error = "Dự án chưa có nội dung phụ đề."
            return
        }
        input = "Dưới đây là phụ đề của video \"${project.name}\":\n\n$content\n\nHãy "
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        if (!container.settings.current.hasAiKey) {
            error = "Chưa nhập API key AI. Vào Cài đặt để nhập key hoặc dùng máy chủ AI tự dựng."
            return
        }
        error = null
        messages = messages + ChatMessage(nextId++, fromUser = true, text = text)
        input = ""
        busy = true
        viewModelScope.launch {
            val history = messages
                .takeLast(12)
                .map { message ->
                    if (message.fromUser) AiClient.Message.user(message.text)
                    else AiClient.Message.assistant(message.text)
                }
            val payload = buildList {
                add(AiClient.Message.system(AiClient.SYSTEM_VI))
                addAll(history)
                if (history.isEmpty() || history.last().role != "user") {
                    add(AiClient.Message.user(text))
                }
            }
            when (val result = container.ai.chat(payload)) {
                is ApiResult.Ok -> {
                    messages = messages + ChatMessage(nextId++, fromUser = false, text = result.value)
                }
                is ApiResult.Err -> error = result.error.message
            }
            busy = false
        }
    }
}

@Composable
fun AiScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm = rememberViewModel("ai") { AiViewModel(container) }
    val listState = rememberLazyListState()

    LaunchedEffect(vm.messages.size, vm.busy) {
        if (vm.messages.isNotEmpty()) {
            listState.animateScrollToItem(vm.messages.lastIndex)
        }
    }

    ScreenScaffold(
        title = "Trợ lý AI",
        onBack = onBack,
        actions = {
            IconButton(onClick = { vm.reset() }) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "Xoá hội thoại")
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            if (!settings.hasAiKey) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    NoticeCard(
                        text = "Chưa cấu hình API key AI. Trợ lý cần một API tương thích OpenAI; key do bạn tự nhập và lưu mã hoá trên máy.",
                        tone = NoticeTone.Warning,
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onOpenSettings) { Text("Mở Cài đặt AI") }
                }
            }

            vm.error?.let { message ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Danger,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { vm.clearMessages() }) { Text("Đóng") }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (vm.messages.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(AccentGradient),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Trợ lý biên tập",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Hỏi về cách dịch, tóm tắt phụ đề, viết lại câu, gợi ý tiêu đề hoặc mô tả video. Nội dung bạn gửi sẽ đi tới nhà cung cấp AI mà bạn đã cấu hình.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Gợi ý nhanh",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "Tóm tắt nội dung phụ đề sau và ghi 5 ý chính:",
                                    "Dịch đoạn phụ đề sau sang tiếng Việt tự nhiên:",
                                    "Viết lại các câu sau cho ngắn gọn và dễ đọc khi làm phụ đề:",
                                    "Gợi ý 5 tiêu đề cho video dựa trên nội dung sau:",
                                ).forEach { prompt ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CharcoalCard,
                                        border = BorderStroke(1.dp, CharcoalBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { vm.appendPrompt(prompt) },
                                    ) {
                                        Text(
                                            prompt,
                                            modifier = Modifier.padding(12.dp),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (vm.projects.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                DropdownField(
                                    label = "Đính kèm phụ đề dự án",
                                    options = vm.projects,
                                    selected = vm.projects.firstOrNull { it.id == vm.selectedProjectId }
                                        ?: vm.projects.first(),
                                    optionLabel = { "${it.name} (${it.segments.size} dòng)" },
                                    onSelect = { vm.useProject(it.id) },
                                )
                            }
                        }
                    }
                }
                items(vm.messages, key = { it.id }) { message ->
                    MessageBubble(
                        message = message,
                        onCopy = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("HoangSub AI", message.text))
                        },
                    )
                }
                if (vm.busy) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Trợ lý đang trả lời…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            Surface(color = CharcoalElevated, tonalElevation = 0.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    OutlinedTextField(
                        value = vm.input,
                        onValueChange = { vm.setInput(it) },
                        placeholder = { Text("Nhập câu hỏi hoặc dán nội dung…") },
                        maxLines = 6,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors(),
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { vm.send() },
                        enabled = vm.input.isNotBlank() && !vm.busy,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (vm.input.isNotBlank() && !vm.busy) MaterialTheme.colorScheme.primary else CharcoalCard),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Gửi",
                            tint = TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage, onCopy: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.fromUser) 16.dp else 4.dp,
                bottomEnd = if (message.fromUser) 4.dp else 16.dp,
            ),
            color = if (message.fromUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else CharcoalElevated,
            border = BorderStroke(
                1.dp,
                if (message.fromUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else CharcoalBorder,
            ),
            modifier = Modifier.fillMaxWidth(0.9f),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
                if (!message.fromUser) {
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = "Sao chép",
                                tint = TextSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
