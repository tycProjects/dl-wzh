package com.example.droidforge

enum class ProjectType(val title: String) {
    HTML("HTML-проект"),
    SITE("Сайт (WebView)"),
    GRADLE("Android Gradle-проект"),
    UNKNOWN("Неизвестная структура")
}

data class Project(
    val id: String,
    val name: String,
    val type: ProjectType,
    val source: String,
    val url: String?,
    val fileCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val lastStatus: String
)

data class HistoryEntry(
    val projectName: String,
    val action: String,
    val result: String,
    val at: Long,
    val success: Boolean
)
