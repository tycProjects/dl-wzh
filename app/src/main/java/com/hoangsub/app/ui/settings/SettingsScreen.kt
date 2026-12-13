package com.hoangsub.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hoangsub.app.BuildConfig
import com.hoangsub.app.ai.AiClient
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.ui.components.ConfirmDialog
import com.hoangsub.app.ui.components.DropdownField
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
import com.hoangsub.app.ui.theme.Danger
import com.hoangsub.app.ui.theme.Success
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.util.Files
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.backend.BackendStatus
import com.hoangsub.core.backend.TokenStyle
import com.hoangsub.core.model.Languages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    var testing by mutableStateOf(false)
        private set
    var checkingStatus by mutableStateOf(false)
        private set
    var testingAi by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var detectedStyle by mutableStateOf<TokenStyle?>(null)
        private set
    var serverStatus by mutableStateOf<BackendStatus?>(null)
        private set
    var cacheBytes by mutableStateOf(0L)
        private set
    var storageLoading by mutableStateOf(false)
        private set

    init {
        refreshStorage()
    }

    fun clearMessages() {
        message = null
        error = null
    }

    fun testToken(baseUrl: String, token: String) {
        if (token.isBlank()) {
            error = "Hãy nhập token trước khi kiểm tra."
            return
        }
        viewModelScope.launch {
            testing = true
            error = null
            message = null
            detectedStyle = null
            container.settings.setBaseUrl(baseUrl)
            when (val result = container.backend.verifyAndSaveToken(token)) {
                is ApiResult.Ok -> {
                    detectedStyle = result.value
                    message = "Token hợp lệ. Đã lưu với header ${result.value.headerName()}: " +
                        if (result.value == TokenStyle.BEARER) "Bearer <token>" else "<token>"
                }
                is ApiResult.Err -> error = result.error.message
            }
            testing = false
        }
    }

    fun checkStatus(baseUrl: String) {
        viewModelScope.launch {
            checkingStatus = true
            error = null
            message = null
            container.settings.setBaseUrl(baseUrl)
            when (val result = container.backend.status()) {
                is ApiResult.Ok -> {
                    serverStatus = result.value
                    message = "Máy chủ ${result.value.service ?: "HoangSub"} phiên bản " +
                        "${result.value.version ?: "?"} đang hoạt động."
                }
                is ApiResult.Err -> error = result.error.message
            }
            checkingStatus = false
        }
    }

    fun testAi() {
        val settings = container.settings.current
        if (!settings.hasAiKey) {
            error = "Hãy nhập API key AI trước."
            return
        }
        viewModelScope.launch {
            testingAi = true
            error = null
            message = null
            val result = container.ai.chat(
                messages = listOf(
                    AiClient.Message.system("Trả lời cực ngắn."),
                    AiClient.Message.user("Chào bạn, hãy trả lời đúng một từ: OK"),
                ),
                maxTokens = 16,
            )
            when (result) {
                is ApiResult.Ok -> message = "Kết nối AI thành công. Phản hồi: ${result.value.take(80)}"
                is ApiResult.Err -> error = result.error.message
            }
            testingAi = false
        }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            storageLoading = true
            cacheBytes = withContext(Dispatchers.IO) {
                val dirs = listOf(
                    container.appContext.cacheDir,
                    File(container.appContext.filesDir, "exports"),
                    File(container.appContext.filesDir, "projects"),
                )
                dirs.sumOf { dir -> directorySize(dir) }
            }
            storageLoading = false
        }
    }

    fun clearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            container.appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            withContext(Dispatchers.Main) {
                message = "Đã xoá bộ nhớ đệm. Tệp trong Download và dự án vẫn còn."
                refreshStorage()
            }
        }
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}

@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm = rememberViewModel("settings") { SettingsViewModel(container) }
    val scope = rememberCoroutineScope()

    var baseUrl by rememberSaveable { mutableStateOf(settings.baseUrl) }
    var tokenInput by rememberSaveable { mutableStateOf("") }
    var tokenVisible by rememberSaveable { mutableStateOf(false) }
    var aiBase by rememberSaveable { mutableStateOf(settings.aiBaseUrl) }
    var aiModel by rememberSaveable { mutableStateOf(settings.aiModel) }
    var aiKey by rememberSaveable { mutableStateOf("") }
    var showClearCache by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    LaunchedEffect(settings.baseUrl) {
        if (baseUrl.isBlank()) baseUrl = settings.baseUrl
    }
    LaunchedEffect(settings.aiBaseUrl) {
        if (aiBase.isBlank()) aiBase = settings.aiBaseUrl
    }

    ScreenScaffold(title = "Cài đặt", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            vm.error?.let { message ->
                item { NoticeCard(text = message, tone = NoticeTone.Warning) }
                item {
                    TextButton(onClick = { vm.clearMessages() }) { Text("Đóng thông báo") }
                }
            }
            vm.message?.let { message ->
                item { NoticeCard(text = message, tone = NoticeTone.Success) }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Máy chủ HoangSub")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Token do quản trị viên máy chủ cấp. Ứng dụng không có token mặc định và không gửi token đi đâu ngoài máy chủ bạn cấu hình.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("Địa chỉ máy chủ") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text(if (settings.hasToken) "Token mới (đang có token đã lưu)" else "Token máy chủ") },
                            singleLine = true,
                            visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { tokenVisible = !tokenVisible }) {
                                    Icon(
                                        if (tokenVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (tokenVisible) "Ẩn token" else "Hiện token",
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.width(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Token được mã hoá bằng Android Keystore trên máy.",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton(
                            text = "Kiểm tra & lưu token",
                            loading = vm.testing,
                            onClick = {
                                scope.launch { vm.testToken(baseUrl, tokenInput) }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(
                                text = "Kiểm tra máy chủ",
                                modifier = Modifier.weight(1f),
                                enabled = !vm.checkingStatus,
                                onClick = { vm.checkStatus(baseUrl) },
                            )
                            if (settings.hasToken) {
                                SecondaryButton(
                                    text = "Xoá token đã lưu",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        container.settings.setToken("")
                                        vm.clearMessages()
                                    },
                                )
                            }
                        }
                        vm.serverStatus?.let { status ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Dịch vụ: ${status.service ?: "?"} • phiên bản ${status.version ?: "?"} • " +
                                    if (status.authorized) "token đã xác thực" else "chưa xác thực",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (status.authorized) Success else TextSecondary,
                            )
                        }
                        if (settings.hasToken) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Đang dùng header: ${settings.tokenStyle.headerName()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Success,
                            )
                        }
                    }
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Trợ lý AI (tuỳ chọn)")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Dùng API tương thích OpenAI Chat Completions. Bạn có thể dùng OpenAI, Groq, DeepSeek, Together… hoặc máy chủ tự dựng. Key do bạn nhập, không nằm trong mã nguồn.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = aiBase,
                            onValueChange = { aiBase = it },
                            label = { Text("Base URL (ví dụ https://api.openai.com/v1)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = aiModel,
                            onValueChange = { aiModel = it },
                            label = { Text("Model") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = aiKey,
                            onValueChange = { aiKey = it },
                            label = { Text(if (settings.hasAiKey) "API key mới (đang có key đã lưu)" else "API key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(
                                text = "Lưu cấu hình",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    container.settings.setAiConfig(aiBase, aiModel)
                                    if (aiKey.isNotBlank()) {
                                        container.settings.setAiKey(aiKey)
                                        aiKey = ""
                                    }
                                    vm.clearMessages()
                                },
                            )
                            SecondaryButton(
                                text = "Kiểm tra AI",
                                modifier = Modifier.weight(1f),
                                enabled = !vm.testingAi,
                                onClick = { vm.testAi() },
                            )
                        }
                    }
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Mặc định dịch & phụ đề")
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DropdownField(
                                label = "Nguồn",
                                options = Languages.source,
                                selected = Languages.source.firstOrNull { it.tag == settings.sourceLang } ?: Languages.source.first(),
                                optionLabel = { it.label },
                                modifier = Modifier.weight(1f),
                                onSelect = { container.settings.setLanguages(it.tag, settings.targetLang) },
                            )
                            DropdownField(
                                label = "Đích",
                                options = Languages.common,
                                selected = Languages.common.firstOrNull { it.tag == settings.targetLang } ?: Languages.common.first(),
                                optionLabel = { it.label },
                                modifier = Modifier.weight(1f),
                                onSelect = { container.settings.setLanguages(settings.sourceLang, it.tag) },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        DropdownField(
                            label = "Nhận dạng giọng nói mặc định",
                            options = listOf("faster-whisper", "sherpa-whisper", "openai-api"),
                            selected = settings.asrEngine,
                            optionLabel = {
                                when (it) {
                                    "sherpa-whisper" -> "Sherpa Whisper (máy chủ)"
                                    "openai-api" -> "Whisper qua OpenAI API"
                                    else -> "Faster Whisper (máy chủ)"
                                }
                            },
                            onSelect = { container.settings.setAsrEngine(it) },
                        )
                        Spacer(Modifier.height(10.dp))
                        DropdownField(
                            label = "Cách dịch mặc định",
                            options = listOf("backend", "local"),
                            selected = settings.translateEngine,
                            optionLabel = { if (it == "local") "Trên máy (ML Kit)" else "Máy chủ HoangSub" },
                            onSelect = { container.settings.setTranslateEngine(it) },
                        )
                        Spacer(Modifier.height(10.dp))
                        DropdownField(
                            label = "Phong cách dịch",
                            options = listOf("natural", "literal", "concise"),
                            selected = settings.translateStyle,
                            optionLabel = {
                                when (it) {
                                    "literal" -> "Sát nghĩa"
                                    "concise" -> "Ngắn gọn"
                                    else -> "Tự nhiên"
                                }
                            },
                            onSelect = { container.settings.setTranslateStyle(it) },
                        )
                    }
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Kiểu phụ đề khi ghi lên video")
                        Spacer(Modifier.height(6.dp))
                        LabeledSlider(
                            label = "Cỡ chữ (khung 1080p)",
                            value = settings.defaultFontSize.toFloat(),
                            range = 16f..120f,
                            valueText = { "${it.toInt()} px" },
                            onValueChange = {
                                container.settings.setSubtitleStyle(
                                    it.toInt(),
                                    settings.defaultPosition,
                                    settings.defaultColor,
                                )
                            },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("bottom" to "Dưới", "middle" to "Giữa", "top" to "Trên").forEach { (value, label) ->
                                val selected = settings.defaultPosition == value
                                SecondaryButton(
                                    text = if (selected) "✓ $label" else label,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        container.settings.setSubtitleStyle(
                                            settings.defaultFontSize,
                                            value,
                                            settings.defaultColor,
                                        )
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = settings.defaultColor,
                            onValueChange = {
                                if (it.length <= 9) {
                                    container.settings.setSubtitleStyle(
                                        settings.defaultFontSize,
                                        settings.defaultPosition,
                                        it,
                                    )
                                }
                            },
                            label = { Text("Màu chữ (#RRGGBB)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors(),
                        )
                    }
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Giọng đọc mặc định")
                        Spacer(Modifier.height(4.dp))
                        LabeledSlider(
                            label = "Tốc độ đọc",
                            value = settings.ttsSpeed,
                            range = 0.25f..2f,
                            valueText = { String.format(Locale.US, "%.2fx", it) },
                            onValueChange = {
                                container.settings.setTts(settings.ttsProvider, settings.ttsVoice, it)
                            },
                        )
                    }
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Lưu trữ & quyền riêng tư")
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Tự động lưu tệp kết quả vào Download",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = settings.autoSaveOutputs,
                                onCheckedChange = { container.settings.setAutoSave(it) },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Bộ nhớ đệm đang dùng: ${if (vm.storageLoading) "…" else Files.formatBytes(vm.cacheBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(
                                text = "Làm mới",
                                modifier = Modifier.weight(1f),
                                onClick = { vm.refreshStorage() },
                            )
                            SecondaryButton(
                                text = "Xoá bộ nhớ đệm",
                                modifier = Modifier.weight(1f),
                                onClick = { showClearCache = true },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Video tải lên máy chủ do quản trị viên máy chủ lưu theo chính sách của họ. OCR, TTS thiết bị, cắt/nén video và ghi phụ đề chạy hoàn toàn trên máy.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }

            item {
                HoangCard {
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Giới thiệu")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "HoangSub ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ứng dụng dịch video và phụ đề đa ngôn ngữ, chạy trên Android 8.0 trở lên. Không có quảng cáo, không theo dõi, không thanh toán trong ứng dụng.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(
                            text = "Thư viện mã nguồn mở",
                            icon = Icons.Filled.Info,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { showLicenses = true },
                        )
                    }
                }
            }

            item {
                NoticeCard(
                    text = "Không nhập token hoặc API key vào thiết bị không tin cậy. Nếu nghi ngờ token bị lộ, hãy yêu cầu quản trị viên máy chủ đổi token và xoá token trong ứng dụng.",
                )
            }
        }
    }

    if (showClearCache) {
        ConfirmDialog(
            title = "Xoá bộ nhớ đệm?",
            message = "Video đã sao chép tạm, âm thanh TTS tạm và tệp xuất tạm sẽ bị xoá. Dự án và tệp trong Download không bị ảnh hưởng.",
            confirmText = "Xoá",
            destructive = true,
            onConfirm = {
                showClearCache = false
                vm.clearCache()
            },
            onDismiss = { showClearCache = false },
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            containerColor = CharcoalElevated,
            title = { Text("Thư viện mã nguồn mở", color = TextPrimary) },
            text = {
                Column {
                    Text(
                        "HoangSub dùng các thư viện mã nguồn mở: AndroidX & Jetpack Compose (Apache 2.0), " +
                            "Media3 (Apache 2.0), OkHttp (Apache 2.0), kotlinx.serialization & Coroutines (Apache 2.0), " +
                            "ML Kit (Google API Terms), Kotlin (Apache 2.0). " +
                            "Chi tiết giấy phép và thông báo bản quyền nằm trong tệp NOTICE của dự án.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Ứng dụng không sao chép mã nguồn, model, font hay prompt độc quyền của ứng dụng khác.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text("Đóng") }
            },
        )
    }
}
