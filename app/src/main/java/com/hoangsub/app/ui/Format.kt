package com.hoangsub.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.hoangsub.app.ui.theme.Danger
import com.hoangsub.app.ui.theme.Success
import com.hoangsub.app.ui.theme.TextSecondary
import com.hoangsub.app.ui.theme.Warning
import com.hoangsub.core.model.ProjectKind
import com.hoangsub.core.model.ProjectStatus

fun ProjectStatus.label(): String = when (this) {
    ProjectStatus.DRAFT -> "Bản nháp"
    ProjectStatus.QUEUED -> "Đang chờ"
    ProjectStatus.PROCESSING -> "Đang xử lý"
    ProjectStatus.READY -> "Hoàn tất"
    ProjectStatus.FAILED -> "Thất bại"
}

fun ProjectStatus.color(): Color = when (this) {
    ProjectStatus.READY -> Success
    ProjectStatus.FAILED -> Danger
    ProjectStatus.PROCESSING, ProjectStatus.QUEUED -> Warning
    ProjectStatus.DRAFT -> TextSecondary
}

fun ProjectKind.label(): String = when (this) {
    ProjectKind.TRANSLATE -> "Dịch video"
    ProjectKind.OCR -> "OCR phụ đề"
    ProjectKind.SUBTITLE -> "Phụ đề"
    ProjectKind.TTS -> "Giọng nói"
    ProjectKind.VIDEO_TOOL -> "Công cụ video"
}

fun ProjectKind.icon(): ImageVector = when (this) {
    ProjectKind.TRANSLATE -> Icons.Filled.Movie
    ProjectKind.OCR -> Icons.Filled.TextSnippet
    ProjectKind.SUBTITLE -> Icons.Filled.Subtitles
    ProjectKind.TTS -> Icons.Filled.GraphicEq
    ProjectKind.VIDEO_TOOL -> Icons.Filled.Build
}
