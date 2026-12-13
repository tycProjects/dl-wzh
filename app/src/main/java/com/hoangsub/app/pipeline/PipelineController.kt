package com.hoangsub.app.pipeline

import android.content.Context
import android.net.Uri
import com.hoangsub.app.data.AppContainer
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.backend.JobResult
import com.hoangsub.core.backend.TranscribeOptions
import com.hoangsub.core.model.Cue
import com.hoangsub.core.model.Project
import com.hoangsub.core.model.ProjectStatus
import com.hoangsub.core.model.SubtitleFormat
import com.hoangsub.app.util.SubtitleIO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class PipelineStage(val label: String) {
    IDLE("Chưa chạy"),
    PREPARING("Chuẩn bị tệp"),
    UPLOADING("Tải video lên máy chủ"),
    TRANSCRIBING("Nhận dạng giọng nói"),
    TRANSLATING("Dịch phụ đề"),
    EXPORTING("Lưu kết quả"),
    DONE("Hoàn tất"),
    FAILED("Thất bại"),
    CANCELLED("Đã huỷ"),
    ;

    val terminal: Boolean get() = this == DONE || this == FAILED || this == CANCELLED
}

data class PipelineState(
    val projectId: String,
    val stage: PipelineStage = PipelineStage.IDLE,
    val progress: Int = 0,
    val message: String = "",
    val error: String? = null,
    val segmentCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val running: Boolean get() = !stage.terminal && stage != PipelineStage.IDLE
    val percent: Int get() = progress.coerceIn(0, 100)
}

/**
 * Điều phối toàn bộ pipeline dịch video. Chạy trong coroutine của Application
 * và được giữ sống bởi [PipelineService] ở foreground.
 */
class PipelineController(
    context: Context,
    private val container: AppContainer,
) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val cancellation = ConcurrentHashMap<String, AtomicBoolean>()

    private val _states = MutableStateFlow<Map<String, PipelineState>>(emptyMap())
    val states: StateFlow<Map<String, PipelineState>> = _states.asStateFlow()

    private val perProject = ConcurrentHashMap<String, MutableStateFlow<PipelineState?>>()

    fun state(projectId: String): StateFlow<PipelineState?> =
        perProject.getOrPut(projectId) { MutableStateFlow(_states.value[projectId]) }

    fun current(projectId: String): PipelineState? = _states.value[projectId]

    /** Dự án đang chạy (nếu có) — mỗi lúc chỉ chạy một pipeline để tránh quá tải thiết bị/mạng. */
    fun runningProject(): String? = jobs.entries.firstOrNull { it.value.isActive }?.key

    fun start(projectId: String): Boolean {
        if (jobs[projectId]?.isActive == true) return false
        if (runningProject() != null) return false
        val flag = AtomicBoolean(false)
        cancellation[projectId] = flag
        update(projectId) {
            it.copy(
                stage = PipelineStage.PREPARING,
                progress = 0,
                message = "Đang chuẩn bị…",
                error = null,
            )
        }
        val job = scope.launch {
            execute(projectId, flag)
        }
        jobs[projectId] = job
        job.invokeOnCompletion {
            jobs.remove(projectId)
            cancellation.remove(projectId)
        }
        return true
    }

    fun cancel(projectId: String) {
        cancellation[projectId]?.set(true)
        update(projectId) { state ->
            if (state.stage.terminal) state
            else state.copy(stage = PipelineStage.CANCELLED, message = "Đã huỷ theo yêu cầu.", error = null)
        }
    }

    private suspend fun execute(projectId: String, cancelled: AtomicBoolean) {
        var project: Project? = null
        try {
            project = container.projects.load(projectId)
            if (project == null) {
                fail(projectId, "Không tìm thấy dự án.")
                return
            }
            runPipeline(project, cancelled)
        } catch (e: InterruptedIOException) {
            markCancelled(projectId, project)
        } catch (e: CancellationException) {
            markCancelled(projectId, project)
        } catch (e: Exception) {
            fail(projectId, e.message ?: "Lỗi không xác định trong quá trình xử lý.", project)
        }
    }

    private suspend fun runPipeline(initial: Project, cancelled: AtomicBoolean) {
        val projectId = initial.id
        var project = initial

        val videoUri = project.videoUri?.let { Uri.parse(it) }
            ?: throw IllegalStateException("Dự án chưa có video.")
        if (cancelled.get()) {
            markCancelled(projectId, project)
            return
        }

        // 1. Chuẩn bị: đọc metadata + sao chép vào bộ nhớ đệm nếu cần.
        update(projectId) {
            it.copy(
                stage = PipelineStage.PREPARING,
                progress = 1,
                message = "Đang đọc thông tin video…",
            )
        }
        val info = container.media.probe(videoUri)
        val reused = project.localVideoPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0 }
        val localFile = reused ?: container.media.importToCache(
            uri = videoUri,
            onProgress = { copied, total ->
                val percent = if (total > 0) 1 + ((copied * 100 / total) * 4 / 100) else 2
                update(projectId) {
                    it.copy(progress = percent.coerceIn(1, 5), message = "Đang chuẩn bị tệp…")
                }
            },
            isCancelled = { cancelled.get() },
        )
        if (cancelled.get()) {
            markCancelled(projectId, project)
            return
        }
        project = container.projects.save(
            project.copy(
                localVideoPath = localFile.absolutePath,
                durationMs = info.durationMs.takeIf { it > 0 } ?: project.durationMs,
                videoName = info.displayName,
                status = ProjectStatus.PROCESSING,
                error = null,
                progress = 5,
            ),
        )

        val settings = container.settings.current
        if (settings.token.isBlank()) {
            fail(projectId, "Chưa có token máy chủ. Vào Cài đặt để nhập token rồi chạy lại.", project)
            return
        }

        // 2. Upload
        update(projectId) {
            it.copy(
                stage = PipelineStage.UPLOADING,
                progress = 5,
                message = "Đang tải video lên máy chủ (${com.hoangsub.app.util.Files.formatBytes(localFile.length())})…",
            )
        }
        val upload = container.backend.upload(
            file = localFile,
            source = container.media.fileSource(localFile),
            projectId = project.id,
            projectName = project.name,
            onProgress = { progress ->
                val percent = 5 + (progress.percent * 40 / 100)
                update(projectId) {
                    it.copy(
                        progress = percent.coerceIn(5, 45),
                        message = "Đã tải ${progress.uploadedBytes * 100 / progress.totalBytes.coerceAtLeast(1)}% " +
                            "(${com.hoangsub.app.util.Files.formatBytes(progress.uploadedBytes)} / " +
                            "${com.hoangsub.app.util.Files.formatBytes(progress.totalBytes)})",
                    )
                }
            },
            isCancelled = { cancelled.get() },
        )
        val uploadValue = when (upload) {
            is ApiResult.Err -> {
                fail(projectId, upload.error.message, project)
                return
            }
            is ApiResult.Ok -> upload.value
        }
        project = container.projects.save(
            project.copy(
                remoteFileId = uploadValue.fileId,
                uploadId = uploadValue.uploadId,
                uploadedBytes = uploadValue.bytes,
                progress = 45,
            ),
        )
        if (cancelled.get()) {
            markCancelled(projectId, project)
            return
        }

        // 3. Transcribe
        update(projectId) {
            it.copy(
                stage = PipelineStage.TRANSCRIBING,
                progress = 46,
                message = "Đang nhận dạng giọng nói (${project.asrEngine})…",
            )
        }
        val transcribe = container.backend.transcribe(
            fileId = uploadValue.fileId,
            options = TranscribeOptions(
                language = project.sourceLang,
                engine = project.asrEngine,
            ),
            onUpdate = { job -> reportJob(projectId, job, 46, 70, PipelineStage.TRANSCRIBING, "Đang nhận dạng giọng nói") },
            isCancelled = { cancelled.get() },
        )
        val asrJob = when (transcribe) {
            is ApiResult.Err -> {
                fail(projectId, transcribe.error.message, project)
                return
            }
            is ApiResult.Ok -> transcribe.value
        }
        val originals = normalizeSegments(asrJob.segments)
        if (originals.isEmpty()) {
            fail(projectId, "Không nhận dạng được phụ đề nào từ video. Thử đổi ngôn ngữ nguồn hoặc engine.", project)
            return
        }
        project = container.projects.save(
            project.copy(
                segments = originals,
                sourceLang = asrJob.language?.takeIf { it.isNotBlank() } ?: project.sourceLang,
                progress = 70,
            ),
        )
        update(projectId) {
            it.copy(
                progress = 70,
                message = "Đã nhận dạng ${originals.size} dòng phụ đề.",
                segmentCount = originals.size,
            )
        }
        if (cancelled.get()) {
            markCancelled(projectId, project)
            return
        }

        // 4. Translate
        update(projectId) {
            it.copy(
                stage = PipelineStage.TRANSLATING,
                progress = 71,
                message = "Đang dịch sang ${com.hoangsub.core.model.Languages.label(project.targetLang)}…",
            )
        }
        val translated: List<Cue> = when (project.translateEngine) {
            "local" -> {
                when (
                    val local = container.localTranslator.translate(
                        sourceLang = project.sourceLang,
                        targetLang = project.targetLang,
                        cues = originals,
                        onProgress = { percent, message ->
                            update(projectId) {
                                it.copy(
                                    progress = (71 + percent * 24 / 100).coerceIn(71, 95),
                                    message = message,
                                )
                            }
                        },
                        isCancelled = { cancelled.get() },
                    )
                ) {
                    is ApiResult.Err -> {
                        fail(projectId, local.error.message, project)
                        return
                    }
                    is ApiResult.Ok -> local.value
                }
            }
            else -> {
                val result = container.backend.translate(
                    projectId = project.id,
                    targetLang = project.targetLang,
                    sourceLang = project.sourceLang,
                    style = project.style,
                    segments = originals,
                    onUpdate = { job ->
                        reportJob(projectId, job, 71, 95, PipelineStage.TRANSLATING, "Đang dịch phụ đề")
                    },
                    isCancelled = { cancelled.get() },
                )
                when (result) {
                    is ApiResult.Err -> {
                        fail(projectId, result.error.message, project)
                        return
                    }
                    is ApiResult.Ok -> mergeTranslations(originals, result.value.segments)
                }
            }
        }
        if (cancelled.get()) {
            markCancelled(projectId, project)
            return
        }

        // 5. Lưu SRT
        update(projectId) {
            it.copy(stage = PipelineStage.EXPORTING, progress = 96, message = "Đang lưu phụ đề…")
        }
        val srt = SubtitleIO.writeToCache(appContext, project.name, translated, SubtitleFormat.SRT)
        project = container.projects.save(
            project.copy(
                segments = translated,
                status = ProjectStatus.READY,
                progress = 100,
                message = "Hoàn tất: ${translated.size} dòng phụ đề.",
                error = null,
                outputFile = srt.absolutePath,
                srtFile = srt.absolutePath,
            ),
        )
        update(projectId) {
            it.copy(
                stage = PipelineStage.DONE,
                progress = 100,
                message = project.message ?: "Hoàn tất.",
                segmentCount = translated.size,
                error = null,
            )
        }
    }

    private fun normalizeSegments(segments: List<Cue>): List<Cue> =
        segments
            .filter { it.text.isNotBlank() && it.endMs > it.startMs }
            .sortedBy { it.startMs }
            .mapIndexed { index, cue -> cue.copy(id = (index + 1).toLong()) }

    /**
     * Backend có thể trả id khác hoặc không trả đủ; ưu tiên khớp theo id,
     * sau đó theo vị trí, cuối cùng giữ nguyên bản gốc.
     */
    private fun mergeTranslations(originals: List<Cue>, translated: List<Cue>): List<Cue> {
        if (translated.isEmpty()) return originals
        val byId = translated.associateBy { it.id }
        return originals.mapIndexed { index, cue ->
            val match = byId[cue.id] ?: translated.getOrNull(index)
            if (match != null && match.text.isNotBlank()) {
                cue.copy(text = match.text)
            } else {
                cue
            }
        }
    }

    private fun reportJob(
        projectId: String,
        job: JobResult,
        from: Int,
        to: Int,
        stage: PipelineStage,
        label: String,
    ) {
        val percent = job.progress?.let { from + (it * (to - from) / 100) } ?: from
        update(projectId) {
            it.copy(
                stage = stage,
                progress = percent.coerceIn(from, to),
                message = when (job.status) {
                    "queued" -> "$label: đang chờ máy chủ…"
                    "processing" -> "$label: ${job.progress ?: 0}%"
                    else -> label
                },
            )
        }
    }

    private suspend fun fail(projectId: String, message: String, project: Project? = null) {
        val current = project ?: container.projects.load(projectId)
        if (current != null) {
            container.projects.save(
                current.copy(
                    status = ProjectStatus.FAILED,
                    error = message,
                    progress = 0,
                    message = null,
                ),
            )
        }
        update(projectId) {
            it.copy(
                stage = PipelineStage.FAILED,
                error = message,
                message = message,
                progress = 0,
            )
        }
    }

    private suspend fun markCancelled(projectId: String, project: Project?) {
        val current = project ?: container.projects.load(projectId)
        if (current != null && current.status == ProjectStatus.PROCESSING) {
            container.projects.save(current.copy(status = ProjectStatus.DRAFT, message = "Đã huỷ."))
        }
        update(projectId) {
            it.copy(stage = PipelineStage.CANCELLED, message = "Đã huỷ.", error = null)
        }
    }

    private fun update(projectId: String, transform: (PipelineState) -> PipelineState) {
        val current = _states.value[projectId] ?: PipelineState(projectId = projectId)
        val next = transform(current).copy(updatedAt = System.currentTimeMillis())
        _states.update { map -> map + (projectId to next) }
        perProject[projectId]?.value = next
    }
}
