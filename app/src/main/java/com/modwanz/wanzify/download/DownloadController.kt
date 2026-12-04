package com.modwanz.wanzify.download

import android.content.Context
import androidx.work.*
import com.modwanz.wanzify.data.local.AppDatabase
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.data.local.PrefsManager
import com.modwanz.wanzify.data.model.DownloadOption
import com.modwanz.wanzify.data.model.MediaType
import com.modwanz.wanzify.data.model.Track
import java.io.File
import java.util.UUID

class DownloadController(
    private val context: Context,
    private val prefs: PrefsManager,
    private val db: AppDatabase
) {
    private val workManager = WorkManager.getInstance(context)

    suspend fun startDownload(track: Track): String {
        if (!track.isDownloadPermitted || track.mediaUri.isBlank()) {
            return "Download not permitted for this source"
        }
        val opt = track.availableDownloads.firstOrNull() ?: DownloadOption(
            format = if (track.mediaType == MediaType.VIDEO) "MP4" else "MP3",
            quality = if (track.mediaType == MediaType.VIDEO) "Best Available Video" else "Best Available Audio",
            mediaType = track.mediaType,
            downloadUrl = track.mediaUri
        )
        return startOptionDownload(track, opt)
    }

    suspend fun startOptionDownload(track: Track, option: DownloadOption): String {
        // Duplicate prevention check
        val existing = db.downloadDao().findByUrlAndQuality(option.downloadUrl, option.quality)
        if (existing != null) {
            val fileExists = File(existing.localFilePath).exists()
            if (existing.status == DownloadEntity.STATUS_COMPLETED && fileExists) {
                return "Already downloaded: ${track.title} (${option.quality})"
            }
            if (existing.status == DownloadEntity.STATUS_DOWNLOADING || existing.status == DownloadEntity.STATUS_QUEUED) {
                return "Already downloading: ${track.title}"
            }
        }

        val id = existing?.id ?: "${track.id}_${option.quality.hashCode()}"
        val ext = option.format.lowercase().ifBlank {
            if (option.mediaType == MediaType.VIDEO) "mp4" else "mp3"
        }
        val safeName = track.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(50)
        val file = File(prefs.getDownloadDirectory(), "${safeName}_${id.takeLast(6)}.$ext")

        val request = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setInputData(workDataOf(AudioDownloadWorker.KEY_DOWNLOAD_ID to id))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        val entity = DownloadEntity(
            id = id,
            title = track.title,
            artist = track.artist,
            sourceUrl = option.downloadUrl,
            pairedAudioUrl = option.pairedAudioUrl,
            localFilePath = file.absolutePath,
            artworkUrl = track.artworkUrl,
            mediaType = if (option.mediaType == MediaType.VIDEO) DownloadEntity.TYPE_VIDEO else DownloadEntity.TYPE_AUDIO,
            formatLabel = option.format.uppercase(),
            qualityLabel = option.quality,
            totalBytes = option.estimatedBytes,
            status = DownloadEntity.STATUS_QUEUED,
            workId = request.id.toString()
        )
        db.downloadDao().upsert(entity)
        workManager.enqueueUniqueWork("dl_$id", ExistingWorkPolicy.REPLACE, request)
        return "Downloading ${track.title} (${option.format} ${option.quality})"
    }

    suspend fun startDirectUrlDownload(
        id: String = UUID.randomUUID().toString(),
        title: String,
        artist: String,
        url: String,
        artworkUrl: String = ""
    ): String {
        val ext = url.substringAfterLast('.', "mp3").substringBefore('?').lowercase().take(5).ifBlank { "mp3" }
        val isVideo = ext in setOf("mp4", "mkv", "webm", "mov")
        val quality = if (isVideo) "Best Available Video" else "Best Available Audio"

        val existing = db.downloadDao().findByUrlAndQuality(url, quality)
        if (existing != null && existing.status == DownloadEntity.STATUS_COMPLETED && File(existing.localFilePath).exists()) {
            return "File already downloaded"
        }

        val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(50)
        val file = File(prefs.getDownloadDirectory(), "${safeName}_${id.take(6)}.$ext")

        val request = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setInputData(workDataOf(AudioDownloadWorker.KEY_DOWNLOAD_ID to id))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        val entity = DownloadEntity(
            id = id,
            title = title,
            artist = artist,
            sourceUrl = url,
            localFilePath = file.absolutePath,
            artworkUrl = artworkUrl,
            mediaType = if (isVideo) DownloadEntity.TYPE_VIDEO else DownloadEntity.TYPE_AUDIO,
            formatLabel = ext.uppercase(),
            qualityLabel = quality,
            status = DownloadEntity.STATUS_QUEUED,
            workId = request.id.toString()
        )
        db.downloadDao().upsert(entity)
        workManager.enqueueUniqueWork("dl_$id", ExistingWorkPolicy.REPLACE, request)
        return "Download queued: $title"
    }

    suspend fun pauseDownload(item: DownloadEntity) {
        workManager.cancelUniqueWork("dl_${item.id}")
        db.downloadDao().updateStatus(item.id, DownloadEntity.STATUS_PAUSED)
    }

    suspend fun resumeDownload(item: DownloadEntity) {
        val request = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setInputData(workDataOf(AudioDownloadWorker.KEY_DOWNLOAD_ID to item.id))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        db.downloadDao().upsert(
            item.copy(status = DownloadEntity.STATUS_QUEUED, workId = request.id.toString())
        )
        workManager.enqueueUniqueWork("dl_${item.id}", ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun cancelAndDelete(item: DownloadEntity) {
        workManager.cancelUniqueWork("dl_${item.id}")
        runCatching { File(item.localFilePath).delete() }
        db.downloadDao().deleteById(item.id)
    }
}
