package com.hoangsub.app.ui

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.ui.theme.AccentGradient
import com.hoangsub.app.ui.theme.BlueGradient
import com.hoangsub.app.ui.theme.Charcoal
import com.hoangsub.app.ui.theme.CharcoalBorder
import com.hoangsub.app.ui.theme.CharcoalElevated
import com.hoangsub.app.ui.theme.PurpleGradient
import com.hoangsub.app.ui.theme.StageColors
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary

private data class HomeEntry(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val brush: Brush,
    val route: String,
)

@Composable
fun HomeScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit,
) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()

    val entries = listOf(
        HomeEntry(
            title = "Dịch video",
            description = "Nhận dạng giọng nói, dịch và tạo phụ đề cho video",
            icon = Icons.Filled.Movie,
            brush = StageColors.video,
            route = Routes.TRANSLATE,
        ),
        HomeEntry(
            title = "Giọng nói AI",
            description = "Tạo giọng đọc từ văn bản hoặc phụ đề",
            icon = Icons.Filled.GraphicEq,
            brush = StageColors.tts,
            route = Routes.TTS,
        ),
        HomeEntry(
            title = "Sửa phụ đề",
            description = "Chỉnh thời gian, nội dung, dịch và xuất SRT/VTT/ASS",
            icon = Icons.Filled.Subtitles,
            brush = StageColors.srt,
            route = Routes.SRT,
        ),
        HomeEntry(
            title = "Công cụ video",
            description = "Cắt, nén, tách âm thanh, ghi phụ đề lên video",
            icon = Icons.Filled.Build,
            brush = StageColors.tools,
            route = Routes.TOOLS,
        ),
        HomeEntry(
            title = "Trợ lý AI",
            description = "Hỏi đáp, tóm tắt và biên tập nội dung phụ đề",
            icon = Icons.Filled.AutoAwesome,
            brush = StageColors.ai,
            route = Routes.AI,
        ),
        HomeEntry(
            title = "Dự án của tôi",
            description = "Tất cả video, phụ đề và âm thanh đã tạo",
            icon = Icons.Filled.FolderOpen,
            brush = BlueGradient,
            route = Routes.PROJECTS,
        ),
        HomeEntry(
            title = "Cài đặt",
            description = "Token máy chủ, nhà cung cấp AI, kiểu phụ đề",
            icon = Icons.Filled.Settings,
            brush = PurpleGradient,
            route = Routes.SETTINGS,
        ),
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().background(Charcoal),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            HomeHeader(
                tokenReady = settings.hasToken,
                onOpenSettings = { onNavigate(Routes.SETTINGS) },
            )
        }
        item(span = { GridItemSpan(2) }) {
            HeroCard(onClick = { onNavigate(Routes.TRANSLATE) })
        }
        items(entries.drop(1)) { entry ->
            EntryCard(entry = entry, onClick = { onNavigate(entry.route) })
        }
        item(span = { GridItemSpan(2) }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CharcoalElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, CharcoalBorder),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "Xử lý ở đâu?",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Trên máy: OCR, giọng đọc thiết bị, cắt/nén video, ghi phụ đề. " +
                            "Máy chủ HoangSub: nhận dạng giọng nói và dịch bằng backend. " +
                            "Trợ lý AI dùng API bạn tự cấu hình.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(tokenReady: Boolean, onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AccentGradient),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "HoangSub",
                    style = TextStyle(
                        brush = AccentGradient,
                        fontSize = MaterialTheme.typography.headlineMedium.fontSize,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    "Dịch video & phụ đề",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Cài đặt", tint = TextPrimary)
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = if (tokenReady) Color(0xFF37C978).copy(alpha = 0.12f) else Color(0xFFFFB74D).copy(alpha = 0.12f),
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (tokenReady) Color(0xFF37C978) else Color(0xFFFFB74D)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (tokenReady) "Đã có token máy chủ" else "Chưa nhập token máy chủ",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (tokenReady) Color(0xFF37C978) else Color(0xFFFFB74D),
                )
            }
        }
    }
}

@Composable
private fun HeroCard(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4A2BB3), Color(0xFF1E4FA8))))
            .clickable { onClick() }
            .padding(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Dịch video",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        "Video → phụ đề → giọng đọc → video hoàn chỉnh",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Whisper", "Dịch đa ngôn ngữ", "SRT").forEach { label ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.14f),
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryCard(entry: HomeEntry, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(148.dp),
        shape = RoundedCornerShape(20.dp),
        color = CharcoalElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, CharcoalBorder),
        onClick = onClick,
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(entry.brush),
                contentAlignment = Alignment.Center,
            ) {
                Icon(entry.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                entry.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                entry.description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

object Routes {
    const val HOME = "home"
    const val TRANSLATE = "translate"
    const val TTS = "tts"
    const val SRT = "srt"
    const val TOOLS = "tools"
    const val AI = "ai"
    const val PROJECTS = "projects"
    const val SETTINGS = "settings"

    fun project(id: String) = "project/$id"
    fun srt(projectId: String?) = if (projectId.isNullOrBlank()) SRT else "srt?projectId=$projectId"
    fun tools(projectId: String?) = if (projectId.isNullOrBlank()) TOOLS else "tools?projectId=$projectId"
}
