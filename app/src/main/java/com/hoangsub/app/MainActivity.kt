package com.hoangsub.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Bg = Color(0xFF101014)
private val Surface = Color(0xFF1B1B23)
private val Purple = Color(0xFF9B7BFF)
private val Blue = Color(0xFF5D9CFF)
private val Muted = Color(0xFFAAA9B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HoangSubApp() }
    }
}

@Composable
private fun HoangSubApp() {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var page by remember { mutableStateOf("home") }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf("") }
    var srtName by remember { mutableStateOf("") }
    var cues by remember { mutableStateOf(listOf<SubtitleCue>()) }
    var projectName by remember { mutableStateOf("Dự án chưa đặt tên") }
    var status by remember { mutableStateOf("Sẵn sàng") }
    var backendUrl by remember { mutableStateOf("") }
    var targetLanguage by remember { mutableStateOf("Tiếng Việt") }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedVideo = uri
            videoName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video đã chọn"
            projectName = videoName.substringBeforeLast('.', videoName)
            status = "Đã chọn video"
        }
    }
    val pickSrt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val content = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
            cues = Srt.parse(content)
            srtName = uri.lastPathSegment?.substringAfterLast('/') ?: "Phụ đề.srt"
            projectName = srtName.substringBeforeLast('.', srtName)
            status = if (cues.isEmpty()) "Không đọc được phụ đề SRT" else "Đã nhập ${cues.size} đoạn phụ đề"
            page = "editor"
        }
    }
    val saveSrt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(Srt.serialize(cues)) } }
            status = "Đã xuất file SRT"
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Surface, primary = Purple, secondary = Blue,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF17171E), contentColor = Color.White) {
                    val items = listOf("Trang chủ", "Dự án", "Công cụ", "Cài đặt")
                    val icons = listOf(Icons.Default.Home, Icons.Default.Folder, Icons.Default.Build, Icons.Default.Settings)
                    items.forEachIndexed { index, label ->
                        NavigationBarItem(selected = tab == index, onClick = { tab = index; page = when(index) { 0 -> "home"; 1 -> "projects"; 2 -> "tools"; else -> "settings" } },
                            icon = { Icon(icons[index], contentDescription = label) }, label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple, indicatorColor = Purple.copy(alpha = .16f), selectedTextColor = Purple, unselectedTextColor = Muted))
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Bg)) {
                when (page) {
                    "home" -> HomeScreen(projectName, status, onNew = { page = "new" }, onVideo = { pickVideo.launch("video/*") }, onSrt = { pickSrt.launch(arrayOf("application/x-subrip", "text/plain", "application/octet-stream")) }, onProjects = { tab = 1; page = "projects" }, onTools = { tab = 2; page = "tools" })
                    "new" -> NewProjectScreen(videoName, onBack = { page = "home" }, onPickVideo = { pickVideo.launch("video/*") }, onPickSrt = { pickSrt.launch(arrayOf("application/x-subrip", "text/plain", "application/octet-stream")) }, onEditor = { page = "editor" }, onStart = { status = "Đã tạo dự án. Hãy nhập phụ đề SRT để tiếp tục."; page = if (cues.isNotEmpty()) "editor" else "home" })
                    "editor" -> EditorScreen(cues = cues, onChange = { cues = it }, onBack = { page = "home" }, onSave = { saveSrt.launch("${projectName}.srt") }, onFix = { cues = Srt.fixLineBreaks(cues); status = "Đã chuẩn hóa xuống dòng" })
                    "projects" -> ProjectsScreen(projectName, videoName, srtName, onOpen = { page = if (cues.isNotEmpty()) "editor" else "new" }, onNew = { page = "new" })
                    "tools" -> ToolsScreen(onSrt = { pickSrt.launch(arrayOf("application/x-subrip", "text/plain", "application/octet-stream")) }, onVoice = { status = "Studio giọng AI sẽ kết nối backend ở giai đoạn tiếp theo." })
                    "settings" -> SettingsScreen(backendUrl, { backendUrl = it }, targetLanguage, { targetLanguage = it })
                    else -> HomeScreen(projectName, status, onNew = { page = "new" }, onVideo = { pickVideo.launch("video/*") }, onSrt = { pickSrt.launch(arrayOf("application/x-subrip", "text/plain", "application/octet-stream")) }, onProjects = { page = "projects" }, onTools = { page = "tools" })
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String? = null, back: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) { IconButton(onClick = back) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) } }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
            if (subtitle != null) Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        if (back == null) Text("HS", color = Purple, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, modifier = Modifier.background(Surface, RoundedCornerShape(12.dp)).padding(12.dp))
    }
}

@Composable
private fun HomeScreen(project: String, status: String, onNew: () -> Unit, onVideo: () -> Unit, onSrt: () -> Unit, onProjects: () -> Unit, onTools: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
        item { Header("HOANG SUB", "Trợ lý dịch video và phụ đề bằng AI") }
        item {
            Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().background(Surface, RoundedCornerShape(22.dp)).padding(18.dp)) {
                Text("Biến video thành nội dung đa ngôn ngữ", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp)); Text("Nhập video hoặc phụ đề để bắt đầu dự án của bạn.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onNew, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("TẠO DỰ ÁN MỚI", fontWeight = FontWeight.Bold) }
            }
        }
        item { Text("CHỨC NĂNG", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp)) }
        item {
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FeatureCard("DỊCH VIDEO", "Chọn video và phụ đề", Icons.Default.Translate, Purple, Modifier.weight(1f), onVideo)
                    FeatureCard("TẠO GIỌNG AI", "ElevenLabs / Vbee", Icons.Default.RecordVoiceOver, Blue, Modifier.weight(1f), onTools)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FeatureCard("CHỈNH SỬA SRT", "Sửa và xuất phụ đề", Icons.Default.Subtitles, Blue, Modifier.weight(1f), onSrt)
                    FeatureCard("DỰ ÁN CỦA TÔI", "Mở dự án gần đây", Icons.Default.FolderOpen, Purple, Modifier.weight(1f), onProjects)
                }
            }
        }
        item { Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) { Text("DỰ ÁN GẦN ĐÂY", color = Color.White, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); Text("Xem tất cả", color = Purple, modifier = Modifier.clickable(onClick = onProjects)) } }
        item { Row(Modifier.padding(horizontal = 18.dp).fillMaxWidth().background(Surface, RoundedCornerShape(16.dp)).clickable(onClick = onProjects).padding(15.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Movie, null, tint = Purple); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(project, color = Color.White, fontWeight = FontWeight.SemiBold); Text(status, color = Muted, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Muted) } }
    }
}

@Composable
private fun FeatureCard(title: String, desc: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.background(Surface, RoundedCornerShape(17.dp)).clickable(onClick = onClick).padding(14.dp).height(92.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(25.dp)); Column { Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold); Text(desc, color = Muted, fontSize = 10.sp) }
    }
}

@Composable
private fun NewProjectScreen(videoName: String, onBack: () -> Unit, onPickVideo: () -> Unit, onPickSrt: () -> Unit, onEditor: () -> Unit, onStart: () -> Unit) {
    Header("Dự án mới", "Bắt đầu bằng video hoặc file phụ đề", onBack)
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionRow("Chọn video", videoName.ifBlank { "MP4, MOV, MKV..." }, Icons.Default.VideoLibrary, onPickVideo)
        ActionRow("Nhập phụ đề SRT", "Chọn file .srt từ thiết bị", Icons.Default.Subtitles, onPickSrt)
        Text("QUY TRÌNH", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        listOf("1. Chọn video hoặc phụ đề", "2. Kiểm tra và chỉnh sửa nội dung", "3. Cấu hình dịch và giọng đọc", "4. Xuất thành phẩm").forEach { Text(it, color = Color.White, modifier = Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(12.dp)).padding(15.dp)) }
        Spacer(Modifier.height(8.dp)); Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text("TIẾP TỤC") }
        OutlinedButton(onClick = onEditor, modifier = Modifier.fillMaxWidth()) { Text("MỞ TRÌNH CHỈNH SỬA SRT") }
    }
}

@Composable
private fun ActionRow(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(15.dp)).clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Purple); Spacer(Modifier.width(13.dp)); Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontWeight = FontWeight.SemiBold); Text(detail, color = Muted, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Muted) }
}

@Composable
private fun EditorScreen(cues: List<SubtitleCue>, onChange: (List<SubtitleCue>) -> Unit, onBack: () -> Unit, onSave: () -> Unit, onFix: () -> Unit) {
    Header("Chỉnh sửa SRT", "${cues.size} đoạn phụ đề", onBack)
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onFix, modifier = Modifier.weight(1f)) { Icon(Icons.Default.FormatLineSpacing, null); Spacer(Modifier.width(5.dp)); Text("Sửa xuống dòng") }
        Button(onClick = onSave, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(5.dp)); Text("Xuất SRT") }
    }
    if (cues.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(Icons.Default.Subtitles, null, tint = Purple, modifier = Modifier.size(48.dp)); Spacer(Modifier.height(12.dp)); Text("Chưa có phụ đề", color = Color.White, fontWeight = FontWeight.Bold); Text("Quay lại và nhập file SRT để chỉnh sửa.", color = Muted, fontSize = 13.sp) }
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(cues, key = { _, cue -> cue.index }) { index, cue ->
                Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(14.dp)).padding(13.dp)) {
                    Text("#${cue.index} • Mốc thời gian (HH:MM:SS,mmm)", color = Purple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = cue.start, onValueChange = { value -> onChange(cues.toMutableList().also { it[index] = cue.copy(start = value) }) }, modifier = Modifier.weight(1f), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = Color.White), label = { Text("Bắt đầu") })
                        OutlinedTextField(value = cue.end, onValueChange = { value -> onChange(cues.toMutableList().also { it[index] = cue.copy(end = value) }) }, modifier = Modifier.weight(1f), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = Color.White), label = { Text("Kết thúc") })
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = cue.text, onValueChange = { value -> onChange(cues.toMutableList().also { it[index] = cue.copy(text = value) }) }, modifier = Modifier.fillMaxWidth(), minLines = 2, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = Color.White), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF42424D)), label = { Text("Nội dung phụ đề") })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { onChange(cues.toMutableList().also { it.removeAt(index) }.mapIndexed { i, c -> c.copy(index = i + 1) }) }) { Text("Xóa đoạn", color = Color(0xFFFF7777)) } }
                }
            }
        }
    }
}

@Composable
private fun ProjectsScreen(project: String, video: String, srt: String, onOpen: () -> Unit, onNew: () -> Unit) {
    Header("Dự án của tôi", "Quản lý các nội dung đang làm")
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (video.isBlank() && srt.isBlank()) Text("Chưa có dự án nào. Tạo dự án mới để bắt đầu.", color = Muted)
        else ActionRow(project, listOf(video, srt).filter { it.isNotBlank() }.joinToString(" • "), Icons.Default.Movie, onOpen)
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Text("  Tạo dự án mới") }
    }
}

@Composable
private fun ToolsScreen(onSrt: () -> Unit, onVoice: () -> Unit) {
    Header("Công cụ", "Các tiện ích xử lý nội dung")
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionRow("Trình chỉnh sửa SRT", "Nhập, sửa và xuất phụ đề", Icons.Default.Subtitles, onSrt)
        ActionRow("AI Voice Studio", "ElevenLabs, Vbee và audio riêng", Icons.Default.RecordVoiceOver, onVoice)
        Text("Kết nối dịch thuật và tổng hợp giọng nói cần máy chủ backend cùng thông tin API hợp lệ.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsScreen(url: String, onUrl: (String) -> Unit, language: String, onLanguage: (String) -> Unit) {
    Header("Cài đặt", "Thiết lập ứng dụng HOANG SUB")
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("BACKEND", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = url, onValueChange = onUrl, modifier = Modifier.fillMaxWidth(), label = { Text("Địa chỉ máy chủ API") }, placeholder = { Text("https://api.example.com") }, singleLine = true)
        Text("Không nhập API key của ElevenLabs/Vbee trực tiếp vào APK. Hãy lưu khóa ở backend để tránh bị trích xuất.", color = Muted, fontSize = 12.sp)
        Divider(color = Surface)
        Text("NGÔN NGỮ ĐÍCH MẶC ĐỊNH", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(language); Spacer(Modifier.weight(1f)); Icon(Icons.Default.ArrowDropDown, null) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                listOf("Tiếng Việt", "English", "中文", "日本語", "한국어", "Español", "Français").forEach { DropdownMenuItem(text = { Text(it) }, onClick = { onLanguage(it); expanded = false }) }
            }
        }
        Divider(color = Surface)
        Text("HOANG SUB • Phiên bản 0.1.0", color = Muted, fontSize = 12.sp)
        Text("MVP: chọn video, nhập/chỉnh sửa/xuất SRT. Các dịch vụ AI và xử lý video cần backend ở giai đoạn tiếp theo.", color = Muted, fontSize = 12.sp)
    }
}
