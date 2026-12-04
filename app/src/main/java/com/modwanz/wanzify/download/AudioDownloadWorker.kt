package com.modwanz.wanzify.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.AppDatabase
import com.modwanz.wanzify.data.local.DownloadDao
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit

class AudioDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private class HttpErrorException(val code: Int) : IOException("HTTP $code")
    private class StorageWriteException(msg: String) : IOException(msg)
    private class IntegrityException(msg: String) : IOException(msg)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return@withContext Result.failure()
        val dao = AppDatabase.getInstance(applicationContext).downloadDao()
        val entity = dao.getById(downloadId) ?: return@withContext Result.failure()

        ensureDownloadChannel()
        val notifId = downloadId.hashCode()

        // Validate URL before making any network request
        if (!entity.sourceUrl.startsWith("http://") && !entity.sourceUrl.startsWith("https://")) {
            val msg = "URL unduhan tidak valid."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            return@withContext Result.failure()
        }

        val targetFile = File(entity.localFilePath)
        val parentDir = targetFile.parentFile
        if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
            val msg = "Gagal membuat folder penyimpanan di perangkat."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            return@withContext Result.failure()
        }

        // Check available storage (require at least 5 MB free)
        val freeBytes = parentDir?.usableSpace ?: Long.MAX_VALUE
        if (freeBytes < 5L * 1024L * 1024L) {
            val msg = "Ruang penyimpanan tidak mencukupi. Kosongkan memori lalu coba lagi."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            return@withContext Result.failure()
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()

        try {
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_DOWNLOADING, "")
            notifyProgress(notifId, entity.title, 0, "Menghubungkan ke server...")

            val finalBytes: Long = if (entity.pairedAudioUrl.isNotBlank()) {
                downloadAndMuxVideoAudio(client, entity, targetFile, dao, notifId)
            } else {
                downloadUrlFast(
                    client = client,
                    url = entity.sourceUrl,
                    outFile = targetFile,
                    allowResume = true,
                    startPct = 0,
                    endPct = 100,
                    labelPrefix = "${entity.formatLabel} • ${entity.qualityLabel}",
                    entity = entity,
                    dao = dao,
                    notifId = notifId
                )
            }

            if (finalBytes < 0L) {
                dao.updateStatus(downloadId, DownloadEntity.STATUS_PAUSED)
                notificationManager.cancel(notifId)
                return@withContext Result.success()
            }

            // Post-download file integrity validation (no 0-byte or corrupt files)
            if (!targetFile.exists() || targetFile.length() < 1024L) {
                runCatching { targetFile.delete() }
                throw IntegrityException("File hasil unduhan kosong atau rusak. Unduhan dibatalkan.")
            }

            val exportedUri = publishToMediaStore(targetFile, entity)

            dao.markCompleted(
                id = downloadId,
                status = DownloadEntity.STATUS_COMPLETED,
                downloaded = finalBytes,
                total = finalBytes,
                mediaStoreUri = exportedUri.orEmpty()
            )
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_COMPLETED, "")
            notifyFinished(notifId, entity.title, true, "Selesai (${FormatUtils.formatFileSize(finalBytes)})")
            Result.success()
        } catch (e: HttpErrorException) {
            val (msg, shouldRetry) = classifyHttpError(e.code)
            if (shouldRetry && runAttemptCount < 2) {
                dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_QUEUED, msg)
                notifyProgress(notifId, entity.title, entity.progress, msg)
                Result.retry()
            } else {
                dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
                notifyFinished(notifId, entity.title, false, msg)
                Result.failure()
            }
        } catch (e: StorageWriteException) {
            val msg = e.message ?: "Gagal menulis file ke penyimpanan perangkat."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            Result.failure()
        } catch (e: IntegrityException) {
            val msg = e.message ?: "Validasi integritas file gagal."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            Result.failure()
        } catch (_: MalformedURLException) {
            val msg = "URL sumber media tidak valid."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            Result.failure()
        } catch (_: IllegalArgumentException) {
            val msg = "URL sumber media tidak valid."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            Result.failure()
        } catch (_: SocketTimeoutException) {
            val msg = "Koneksi timeout. Server terlalu lama merespons."
            if (runAttemptCount < 2) {
                dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_QUEUED, "$msg Mencoba lagi...")
                notifyProgress(notifId, entity.title, entity.progress, "Timeout, menyambung ulang...")
                Result.retry()
            } else {
                dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
                notifyFinished(notifId, entity.title, false, msg)
                Result.failure()
            }
        } catch (_: UnknownHostException) {
            val msg = "Tidak dapat menjangkau server. Periksa koneksi internet Anda."
            dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
            notifyFinished(notifId, entity.title, false, msg)
            Result.failure()
        } catch (_: ConnectException) {
            val msg = "Koneksi ke server ditolak atau terputus."
            if (runAttemptCount < 2) {
                dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_QUEUED, "Menyambung ulang...")
                notifyProgress(notifId, entity.title, entity.progress, "Menyambung ulang...")
                Result.retry()
            } else {
                dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
                notifyFinished(notifId, entity.title, false, msg)
                Result.failure()
            }
        } catch (e: Exception) {
            if (isStopped) {
                dao.updateStatus(downloadId, DownloadEntity.STATUS_PAUSED)
                notificationManager.cancel(notifId)
                Result.success()
            } else {
                val lower = e.message.orEmpty().lowercase()
                val msg = if (lower.contains("enospc") || lower.contains("no space")) {
                    "Ruang penyimpanan perangkat penuh."
                } else {
                    "Gagal mengunduh: ${e.message ?: "Kesalahan jaringan tidak terduga"}"
                }
                dao.updateStatusWithError(downloadId, DownloadEntity.STATUS_FAILED, msg)
                notifyFinished(notifId, entity.title, false, msg)
                Result.failure()
            }
        }
    }

    private fun classifyHttpError(code: Int): Pair<String, Boolean> = when {
        code == 403 -> "Akses download ditolak server (HTTP 403). Sumber ini membatasi unduhan langsung." to false
        code == 404 -> "File tidak ditemukan di server (HTTP 404)." to false
        code == 410 -> "Tautan unduhan sudah kedaluwarsa (HTTP 410)." to false
        code == 429 -> "Terlalu banyak permintaan (HTTP 429). Tunggu sebentar lalu coba lagi." to true
        code in 500..599 -> "Server sedang mengalami gangguan (HTTP $code)." to true
        else -> "Server menolak permintaan (HTTP $code)." to false
    }

    private fun resolveUserAgentForUrl(url: String): String = when {
        url.contains("c=ANDROID_VR") ->
            "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        url.contains("c=IOS") ->
            "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
        url.contains("c=TVHTML5") ->
            "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"
        url.contains("c=ANDROID") ->
            "com.google.android.youtube/1.9 (Linux; U; Android 13) gzip"
        else ->
            "WANZIFY/2.3.0 (Android)"
    }

    private suspend fun downloadUrlFast(
        client: OkHttpClient,
        url: String,
        outFile: File,
        allowResume: Boolean,
        startPct: Int,
        endPct: Int,
        labelPrefix: String,
        entity: DownloadEntity,
        dao: DownloadDao,
        notifId: Int
    ): Long {
        val ua = resolveUserAgentForUrl(url)
        val isGoogleVideo = url.contains("googlevideo.com")

        if (isGoogleVideo) {
            val chunkSize = 2L * 1024L * 1024L
            var offset = if (allowResume && outFile.exists()) outFile.length() else 0L
            var totalBytes = entity.totalBytes
            var lastUpdate = 0L
            var speedWindowStart = System.currentTimeMillis()
            var speedWindowBytes = 0L
            val buffer = ByteArray(32768)

            FileOutputStream(outFile, offset > 0L).use { output ->
                while (true) {
                    if (isStopped) return -1L
                    val rangeEnd = offset + chunkSize - 1L
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", ua)
                        .header("Accept", "*/*")
                        .header("Range", "bytes=$offset-$rangeEnd")
                        .build()

                    client.newCall(req).execute().use { resp ->
                        if (resp.code == 416) return offset
                        if (!resp.isSuccessful && resp.code != 206) {
                            throw HttpErrorException(resp.code)
                        }

                        val contentRange = resp.header("Content-Range")
                        if (!contentRange.isNullOrBlank() && contentRange.contains("/")) {
                            val parsedTotal = contentRange.substringAfter("/").trim().toLongOrNull() ?: 0L
                            if (parsedTotal > 0L) totalBytes = parsedTotal
                        }

                        val body = resp.body ?: throw IOException("Empty response body")
                        val chunkLen = body.contentLength()
                        var chunkRead = 0L

                        body.byteStream().use { input ->
                            while (true) {
                                if (isStopped) return -1L
                                val read = input.read(buffer)
                                if (read == -1) break
                                try {
                                    output.write(buffer, 0, read)
                                } catch (ioe: IOException) {
                                    throw StorageWriteException("Gagal menulis data ke penyimpanan: ${ioe.message}")
                                }
                                offset += read
                                chunkRead += read
                                speedWindowBytes += read

                                val now = System.currentTimeMillis()
                                if (now - lastUpdate >= 350L) {
                                    lastUpdate = now
                                    val elapsedSec = ((now - speedWindowStart).coerceAtLeast(200L)) / 1000.0
                                    val speedBps = (speedWindowBytes / elapsedSec).toLong()
                                    if (elapsedSec >= 2.0) {
                                        speedWindowStart = now
                                        speedWindowBytes = 0L
                                    }
                                    val frac = if (totalBytes > 0L) (offset.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0) else 0.0
                                    val pct = (startPct + ((endPct - startPct) * frac).toInt()).coerceIn(startPct, endPct)
                                    val speedStr = if (speedBps > 0L) " • ${FormatUtils.formatFileSize(speedBps)}/s" else ""
                                    dao.updateProgress(entity.id, DownloadEntity.STATUS_DOWNLOADING, pct, offset, totalBytes)
                                    notifyProgress(notifId, entity.title, pct, "$labelPrefix$speedStr")
                                }
                            }
                        }

                        if ((totalBytes > 0L && offset >= totalBytes) || chunkRead < chunkSize || (chunkLen in 1 until chunkSize)) {
                            return offset
                        }
                    }
                }
            }
        }

        // Standard streaming download (Audius, CC Audio/Video, direct permitted URLs)
        val existingBytes = if (allowResume && outFile.exists()) outFile.length() else 0L
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", ua)
            .header("Accept", "*/*")
        if (existingBytes > 0L) {
            reqBuilder.addHeader("Range", "bytes=$existingBytes-")
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 416 && existingBytes > 1024L) {
                return existingBytes
            }
            if (!response.isSuccessful && response.code != 206) {
                throw HttpErrorException(response.code)
            }
            val isResumed = response.code == 206
            val body = response.body ?: throw IOException("Empty response body")
            val contentLength = body.contentLength()
            val totalBytes = if (isResumed && contentLength > 0) {
                existingBytes + contentLength
            } else if (contentLength > 0) {
                contentLength
            } else {
                entity.totalBytes
            }

            var downloaded = if (isResumed) existingBytes else 0L
            val buffer = ByteArray(32768)
            var lastUpdate = 0L
            var speedWindowStart = System.currentTimeMillis()
            var speedWindowBytes = 0L

            FileOutputStream(outFile, isResumed).use { output ->
                body.byteStream().use { input ->
                    while (true) {
                        if (isStopped) return -1L
                        val read = input.read(buffer)
                        if (read == -1) break
                        try {
                            output.write(buffer, 0, read)
                        } catch (ioe: IOException) {
                            throw StorageWriteException("Gagal menulis data ke penyimpanan: ${ioe.message}")
                        }
                        downloaded += read
                        speedWindowBytes += read

                        val now = System.currentTimeMillis()
                        if (now - lastUpdate >= 350L) {
                            lastUpdate = now
                            val elapsedSec = ((now - speedWindowStart).coerceAtLeast(200L)) / 1000.0
                            val speedBps = (speedWindowBytes / elapsedSec).toLong()
                            if (elapsedSec >= 2.0) {
                                speedWindowStart = now
                                speedWindowBytes = 0L
                            }
                            val frac = if (totalBytes > 0L) (downloaded.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0) else 0.0
                            val pct = (startPct + ((endPct - startPct) * frac).toInt()).coerceIn(startPct, endPct)
                            val speedStr = if (speedBps > 0L) " • ${FormatUtils.formatFileSize(speedBps)}/s" else ""
                            dao.updateProgress(entity.id, DownloadEntity.STATUS_DOWNLOADING, pct, downloaded, totalBytes)
                            notifyProgress(notifId, entity.title, pct, "$labelPrefix$speedStr")
                        }
                    }
                }
            }

            // Ensure transfer wasn't truncated mid-stream when Content-Length was known
            if (totalBytes > 0L && downloaded < (totalBytes * 0.98).toLong()) {
                throw IntegrityException("Unduhan terpotong sebelum selesai (${FormatUtils.formatFileSize(downloaded)} / ${FormatUtils.formatFileSize(totalBytes)}).")
            }
            return downloaded
        }
    }

    private suspend fun downloadAndMuxVideoAudio(
        client: OkHttpClient,
        entity: DownloadEntity,
        targetFile: File,
        dao: DownloadDao,
        notifId: Int
    ): Long {
        val tempVideo = File(targetFile.parentFile, "${targetFile.name}.vid.tmp")
        val tempAudio = File(targetFile.parentFile, "${targetFile.name}.aud.tmp")
        try {
            val vidBytes = downloadUrlFast(
                client = client,
                url = entity.sourceUrl,
                outFile = tempVideo,
                allowResume = false,
                startPct = 0,
                endPct = 70,
                labelPrefix = "Video ${entity.qualityLabel}",
                entity = entity,
                dao = dao,
                notifId = notifId
            )
            if (vidBytes < 0L) return -1L

            val audBytes = downloadUrlFast(
                client = client,
                url = entity.pairedAudioUrl,
                outFile = tempAudio,
                allowResume = false,
                startPct = 70,
                endPct = 90,
                labelPrefix = "Audio track",
                entity = entity,
                dao = dao,
                notifId = notifId
            )
            if (audBytes < 0L) return -1L

            dao.updateProgress(entity.id, DownloadEntity.STATUS_DOWNLOADING, 92, vidBytes + audBytes, vidBytes + audBytes)
            notifyProgress(notifId, entity.title, 92, "Menggabungkan video & audio...")

            muxMp4(tempVideo, tempAudio, targetFile)
            return targetFile.length()
        } finally {
            runCatching { tempVideo.delete() }
            runCatching { tempAudio.delete() }
        }
    }

    private fun muxMp4(videoFile: File, audioFile: File, outputFile: File) {
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrackIdx = findTrackIndex(videoExtractor, "video/")
            val audioTrackIdx = findTrackIndex(audioExtractor, "audio/")
            if (videoTrackIdx < 0) throw IllegalStateException("Track video tidak ditemukan")

            videoExtractor.selectTrack(videoTrackIdx)
            val videoFormat = videoExtractor.getTrackFormat(videoTrackIdx)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideoTrack = muxer.addTrack(videoFormat)

            var muxAudioTrack = -1
            if (audioTrackIdx >= 0) {
                audioExtractor.selectTrack(audioTrackIdx)
                val audioFormat = audioExtractor.getTrackFormat(audioTrackIdx)
                muxAudioTrack = muxer.addTrack(audioFormat)
            }

            muxer.start()

            val buffer = ByteBuffer.allocate(1024 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                val sampleSize = videoExtractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = videoExtractor.sampleTime
                bufferInfo.flags = videoExtractor.sampleFlags
                muxer.writeSampleData(muxVideoTrack, buffer, bufferInfo)
                videoExtractor.advance()
            }

            if (muxAudioTrack >= 0) {
                while (true) {
                    val sampleSize = audioExtractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    bufferInfo.offset = 0
                    bufferInfo.size = sampleSize
                    bufferInfo.presentationTimeUs = audioExtractor.sampleTime
                    bufferInfo.flags = audioExtractor.sampleFlags
                    muxer.writeSampleData(muxAudioTrack, buffer, bufferInfo)
                    audioExtractor.advance()
                }
            }
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int {
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return -1
    }

    private fun publishToMediaStore(file: File, entity: DownloadEntity): String? {
        val isVideo = entity.mediaType == DownloadEntity.TYPE_VIDEO
        val mime = when (entity.formatLabel.uppercase()) {
            "MP4" -> "video/mp4"
            "M4A" -> "audio/mp4"
            "WEBM" -> "audio/webm"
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

    private fun notifyFinished(id: Int, title: String, success: Boolean, message: String) {
        val n = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        runCatching { notificationManager.notify(id, n) }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        private const val CHANNEL_ID = "wanzify_downloads_channel"
    }
}
