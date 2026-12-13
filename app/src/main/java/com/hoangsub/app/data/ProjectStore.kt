package com.hoangsub.app.data

import android.content.Context
import com.hoangsub.core.json.JsonExt
import com.hoangsub.core.model.Project
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lưu dự án dưới dạng JSON trong bộ nhớ riêng của ứng dụng.
 * Ghi qua file tạm rồi đổi tên để không hỏng dữ liệu khi bị kill giữa chừng.
 */
class ProjectStore(context: Context) {

    private val dir = File(context.filesDir, "projects").apply { mkdirs() }
    private val mutex = Mutex()

    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    suspend fun refresh(): List<Project> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val list = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.mapNotNull { readFile(it) }
                ?.sortedByDescending { it.updatedAt }
                ?: emptyList()
            _projects.value = list
            list
        }
    }

    suspend fun load(id: String): Project? = withContext(Dispatchers.IO) {
        mutex.withLock { readFile(File(dir, "$id.json")) }
    }

    suspend fun save(project: Project): Project = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = project.copy(updatedAt = System.currentTimeMillis())
            val target = File(dir, "${updated.id}.json")
            val temp = File(dir, "${updated.id}.json.tmp")
            temp.writeText(JsonExt.json.encodeToString(Project.serializer(), updated))
            if (target.exists() && !target.delete()) {
                // Không xoá được thì ghi đè trực tiếp.
                target.writeText(JsonExt.json.encodeToString(Project.serializer(), updated))
                temp.delete()
            } else if (!temp.renameTo(target)) {
                target.writeText(JsonExt.json.encodeToString(Project.serializer(), updated))
                temp.delete()
            }
            val current = _projects.value.toMutableList()
            val index = current.indexOfFirst { it.id == updated.id }
            if (index >= 0) current[index] = updated else current.add(0, updated)
            _projects.value = current.sortedByDescending { it.updatedAt }
            updated
        }
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            File(dir, "$id.json").delete()
            _projects.value = _projects.value.filterNot { it.id == id }
        }
    }

    suspend fun create(name: String, kind: com.hoangsub.core.model.ProjectKind): Project {
        val project = Project(
            id = java.util.UUID.randomUUID().toString(),
            name = name,
            kind = kind,
        )
        return save(project)
    }

    private fun readFile(file: File): Project? {
        if (!file.exists() || file.length() == 0L) return null
        return try {
            JsonExt.json.decodeFromString(Project.serializer(), file.readText())
        } catch (e: Exception) {
            null
        }
    }
}
