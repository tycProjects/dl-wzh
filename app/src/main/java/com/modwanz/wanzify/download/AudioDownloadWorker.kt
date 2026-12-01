package com.modwanz.wanzify.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.modwanz.wanzify.data.local.AppDatabase
import com.modwanz.wanzify.data.local.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class AudioDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return@withContext Result.failure()
        val dao = AppDatabase.getInstance(applicationContext).downloadDao()
        val entity = dao.getById(downloadId) ?: return@withContext Result.failure()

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
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    dao.updateStatus(downloadId, DownloadEntity.STATUS_FAILED)
                    return@withContext Result.failure()
                }

                val isResumed = response.code == 206
                val body = response.body ?: run {
                    dao.updateStatus(downloadId, DownloadEntity.STATUS_FAILED)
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
                                return@withContext Result.success()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastUpdate > 350L) {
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
                            }
                        }
                    }
                }

                dao.updateProgress(
                    id = downloadId,
                    status = DownloadEntity.STATUS_COMPLETED,
                    progress = 100,
                    downloaded = downloaded,
                    total = if (totalBytes > 0) totalBytes else downloaded
                )
            }
            Result.success()
        } catch (_: Exception) {
            if (isStopped) {
                dao.updateStatus(downloadId, DownloadEntity.STATUS_PAUSED)
                Result.success()
            } else {
                dao.updateStatus(downloadId, DownloadEntity.STATUS_FAILED)
                Result.failure()
            }
        }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
    }
}
