package com.modwanz.wanzify.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.AppDatabase
import com.modwanz.wanzify.data.local.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class AudioDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return@withContext Result.failure()
        val dao = AppDatabase.getInstance(applicationContext).downloadDao()
        val entity = dao.getById(downloadId) ?: return@withContext Result.failure()

        ensureDownloadChannel()
        val notifId = downloadId.hashCode()

        val targetFile = File(entity.localFilePath)
        targetFile.parentFile?.mkdirs()

        val existingBytes = if (targetFile.exists()) targetFile.length() else 0L

        val client = OkHttpClient()
        val reqBuilder = Request.Builder().url(entity.sourceUrl)
        if (existingBytes > 0L) {
            reqBuilder.addHeader("Range", "bytes=$existingBytes-")
        }

        try {
            dao.updateStatus(downloadId, DownloadEntity.STATUS_DOWNLOADING)
            notifyProgress(notifId, entity.title, 0, "Starting download...")

            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    dao.updateStatus(downloadId, DownloadEntity.STATUS_FAILED)
                    notifyFinished(notifId, entity.title, false)
                    return@withContext Result.failure()
                }

                val isResumed = response.code == 206
                val body = response.body ?: run {
                    dao.updateStatus(downloadId, DownloadEntity.STATUS_FAILED)
                    notifyFinished(notifId, entity.title, false)
                    return@withContext Result.failure()
                }

                val contentLength = body.contentLength()
                val totalBytes = if (isResumed && contentLength > 0) {
                    existingBytes + contentLength
                } else if (contentLength > 0) {
                    contentLength
                } else {
                    entity.totalBytes
                }

                var downloaded = if (isResumed) existingBytes else 0L
                val buffer = ByteArray(8192)
                var lastUpdate = 0L

                FileOutputStream(targetFile, isResumed).use { output ->
                    body.byteStream().use { input ->
                        while (true) {
                            if (isStopped) {
                                dao.updateStatus(downloadId, DownloadEntity.STATUS_PAUSED)
                                notificationManager.cancel(notifId)
                                return@withContext Result.success()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastUpdate > 400L) {
                                lastUpdate = now
                                val progress = if (totalBytes > 0) {
                                    ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                                } else 0
                                dao.updateProgress(
                                    id = downloadId,
                                    status = DownloadEntity.STATUS_DOWNLOADING,
                                    progress = progress,
                                    downloaded = downloaded,
                                    total = totalBytes
                                )
                                notifyProgress(notifId, entity.title, progress, "${entity.formatLabel} • ${entity.qualityLabel}")
                            }
                        }
                    }
                }

                // Publish to Android MediaStore (Scoped Storage) so File Manager & Gallery show it
                val exportedUri = publishToMediaStore(targetFile, entity)

                dao.markCompleted(
                    id = downloadId,
                    status = DownloadEntity.STATUS_COMPLETED,
                    downloaded = downloaded,
                    total = if (totalBytes > 0) totalBytes else downloaded,
                    mediaStoreUri = exportedUri.orEmpty()
                )
                notifyFinished(notifId, entity.title, true)
            }
            Result.success()
        } catch (_: Exception) {
            if (isStopped) {
                dao.updateStatus(downloadId, DownloadEntity.STATUS_PAUSED)
                notificationManager.cancel(notifId)
                Result.success()
            } else {
                dao.updateStatus(downloadId, DownloadEntity.STATUS_FAILED)
                notifyFinished(notifId, entity.title, false)
                Result.failure()
            }
        }
    }

    private fun publishToMediaStore(file: File, entity: DownloadEntity): String? {
        val isVideo = entity.mediaType == DownloadEntity.TYPE_VIDEO
        val mime = when (entity.formatLabel.uppercase()) {
            "MP4" -> "video/mp4"
            "M4A" -> "audio/mp4"
            "WAV" -> "audio/wav"
            "FLAC" -> "audio/flac"
            else -> if (isVideo) "video/mp4" else "audio/mpeg"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return runCatching {
                val resolver = applicationContext.contentResolver
                val collection = if (isVideo) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val relPath = if (isVideo) {
                    "${Environment.DIRECTORY_MOVIES}/WANZIFY"
                } else {
                    "${Environment.DIRECTORY_MUSIC}/WANZIFY"
                }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val uri = resolver.insert(collection, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(file).use { input ->
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri.toString()
            }.getOrNull()
        } else {
            runCatching {
                MediaScannerConnection.scanFile(
                    applicationContext,
                    arrayOf(file.absolutePath),
                    arrayOf(mime),
                    null
                )
            }
            return null
        }
    }

    private fun ensureDownloadChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WANZIFY Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progress notifications for audio and video downloads"
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun notifyProgress(id: Int, title: String, progress: Int, subtitle: String) {
        val n = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle(title)
            .setContentText("$subtitle ($progress%)")
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress, progress == 0)
            .build()
        runCatching { notificationManager.notify(id, n) }
    }

    private fun notifyFinished(id: Int, title: String, success: Boolean) {
        val n = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle(title)
            .setContentText(if (success) "Download completed" else "Download failed")
            .setAutoCancel(true)
            .build()
        runCatching { notificationManager.notify(id, n) }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        private const val CHANNEL_ID = "wanzify_downloads_channel"
    }
}
