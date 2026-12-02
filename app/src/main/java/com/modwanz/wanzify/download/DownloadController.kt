package com.modwanz.wanzify.download

import android.content.Context
import androidx.work.*
import com.modwanz.wanzify.data.local.AppDatabase
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.data.local.PrefsManager
import com.modwanz.wanzify.data.model.Track
import java.io.File
import java.util.UUID

class DownloadController(
    private val context: Context,
    private val prefs: PrefsManager,
    private val db: AppDatabase
) {
    private val workManager = WorkManager.getInstance(context)

    suspend fun startDownload(track: Track) {
        if (!track.isDownloadPermitted || track.mediaUri.isBlank()) return
        startDirectUrlDownload(
            id = track.id,
            title = track.title,
            artist = track.artist,
            url = track.mediaUri,
            artworkUrl = track.artworkUrl
        )
    }

    suspend fun startDirectUrlDownload(
        id: String = UUID.randomUUID().toString(),
        title: String,
        artist: String,
        url: String,
        artworkUrl: String = ""
    ) {
        val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val ext = url.substringAfterLast('.', "mp3").substringBefore('?').take(5).ifBlank { "mp3" }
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
            status = DownloadEntity.STATUS_QUEUED,
            workId = request.id.toString()
        )
        db.downloadDao().upsert(entity)
        workManager.enqueueUniqueWork("dl_$id", ExistingWorkPolicy.REPLACE, request)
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
