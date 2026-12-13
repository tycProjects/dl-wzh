package com.hoangsub.app.ui.projects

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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.ui.components.ChipToggle
import com.hoangsub.app.ui.components.ConfirmDialog
import com.hoangsub.app.ui.components.EmptyState
import com.hoangsub.app.ui.components.ScreenScaffold
import com.hoangsub.app.ui.components.StatChip
import com.hoangsub.app.ui.color
import com.hoangsub.app.ui.icon
import com.hoangsub.app.ui.label
import com.hoangsub.app.ui.theme.CharcoalCard
import com.hoangsub.app.ui.theme.CharcoalElevated
import com.hoangsub.app.ui.theme.TextPrimary
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.ui.theme.CharcoalBorder
import com.hoangsub.app.util.Files
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.ProjectKind
import com.hoangsub.core.model.ProjectStatus
import java.io.File

private enum class ProjectFilter(val label: String) {
    ALL("Tất cả"),
    ACTIVE("Đang xử lý"),
    READY("Hoàn tất"),
    FAILED("Có lỗi"),
}

@Composable
fun ProjectsScreen(
    container: AppContainer,
    onOpenProject: (String) -> Unit,
    onBack: () -> Unit,
) {
    var filter by remember { mutableStateOf(ProjectFilter.ALL) }
    var deleteTarget by remember { mutableStateOf<Project?>(null) }
    val projects by container.projects.projects.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { container.projects.refresh() }

    val visible = projects.filter { project ->
        when (filter) {
            ProjectFilter.ALL -> true
            ProjectFilter.ACTIVE -> project.status == ProjectStatus.PROCESSING || project.status == ProjectStatus.QUEUED
            ProjectFilter.READY -> project.status == ProjectStatus.READY
            ProjectFilter.FAILED -> project.status == ProjectStatus.FAILED
        }
    }

    ScreenScaffold(title = "Dự án của tôi", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    stat("Tổng", projects.size, TextPrimary)
                    stat("Hoàn tất", projects.count { it.status == ProjectStatus.READY }, TextPrimary)
                    stat("Lỗi", projects.count { it.status == ProjectStatus.FAILED }, TextPrimary)
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProjectFilter.entries.forEach { entry ->
                        ChipToggle(
                            text = entry.label,
                            selected = filter == entry,
                            onClick = { filter = entry },
                        )
                    }
                }
            }
            if (visible.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.FolderOpen,
                        title = "Chưa có dự án",
                        message = "Dự án dịch video, phụ đề, giọng đọc và công cụ video sẽ được lưu tại đây.",
                    )
                }
            }
            items(visible, key = { it.id }) { project ->
                ProjectRow(
                    project = project,
                    onClick = { onOpenProject(project.id) },
                    onDelete = { deleteTarget = project },
                )
            }
        }
    }

    deleteTarget?.let { project ->
        ConfirmDialog(
            title = "Xoá dự án?",
            message = "Dự án \"${project.name}\" và các tệp kết quả do ứng dụng tạo sẽ bị xoá khỏi máy. Tệp đã lưu vào Download không bị ảnh hưởng.",
            confirmText = "Xoá",
            destructive = true,
            onConfirm = {
                deleteTarget = null
                val files = listOfNotNull(
                    project.outputFile,
                    project.srtFile,
                    project.audioFile,
                    project.localVideoPath,
                )
                files.forEach { path -> runCatching { File(path).delete() } }
                container.projects.delete(project.id)
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun stat(label: String, value: Int, color: androidx.compose.ui.graphics.Color) {
    Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(14.dp),
        color = CharcoalCard,
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(value.toString(), style = MaterialTheme.typography.titleLarge, color = color)
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}

@Composable
private fun ProjectRow(project: Project, onClick: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CharcoalElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, CharcoalBorder),
        onClick = onClick,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CharcoalCard),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        project.kind.icon(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        project.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        buildString {
                            append(project.kind.label())
                            if (project.durationMs > 0) append(" • ${Files.formatDuration(project.durationMs)}")
                            if (project.segments.isNotEmpty()) append(" • ${project.segments.size} dòng")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
                StatChip(text = project.status.label(), color = project.status.color())
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Xoá dự án",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (project.status == ProjectStatus.PROCESSING) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (project.progress.coerceIn(0, 100)) / 100f },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = CharcoalCard,
                )
                if (!project.message.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        project.message.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (project.status == ProjectStatus.FAILED && !project.error.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    project.error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = com.hoangsub.app.ui.theme.Danger,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (project.kind == ProjectKind.TRANSLATE && project.status == ProjectStatus.DRAFT) {
                Spacer(Modifier.height(6.dp))
                Text(
                    if (project.hasVideo) "Sẵn sàng chạy dịch video" else "Chưa chọn video",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}
