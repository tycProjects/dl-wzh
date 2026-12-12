package com.example.data.network

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class ChunkedAssetDownloader(context: Context) {

  private val packsDir = File(context.applicationContext.filesDir, "asset_packs").apply { mkdirs() }
  private val client = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(120, TimeUnit.SECONDS)
    .writeTimeout(120, TimeUnit.SECONDS)
    .build()

  data class DownloadProgress(
    val packId: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val resumed: Boolean
  )

  fun listLocalDownloadedPacks(): JSONArray {
    val arr = JSONArray()
    val files = packsDir.listFiles() ?: return arr
    files.filter { it.name.endsWith(".meta.json") }.forEach { mf ->
      try {
        arr.put(JSONObject(mf.readText()))
      } catch (_: Exception) {}
    }
    return arr
  }

  suspend fun fetchLimits(serverBaseUrl: String): JSONObject = withContext(Dispatchers.IO) {
    val url = "${serverBaseUrl.trimEnd('/')}/api/assets/limits"
    val req = Request.Builder().url(url).get().build()
    client.newCall(req).execute().use { res ->
      if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code}")
      JSONObject(res.body?.string() ?: "{}")
    }
  }

  suspend fun checkDifferentialManifest(serverBaseUrl: String, haveMapJson: String): JSONObject =
    withContext(Dispatchers.IO) {
      val haveObj = try { JSONObject(haveMapJson) } catch (_: Exception) { JSONObject() }
      val payload = JSONObject().put("have", haveObj)
      val req = Request.Builder()
        .url("${serverBaseUrl.trimEnd('/')}/api/assets/manifest/diff")
        .post(payload.toString().toRequestBody("application/json".toMediaType()))
        .build()
      client.newCall(req).execute().use { res ->
        if (!res.isSuccessful) throw IllegalStateException("Manifest HTTP ${res.code}")
        JSONObject(res.body?.string() ?: "{}")
      }
    }

  /**
   * Resumable streaming download with ZERO artificial MB/GB cap inside the app.
   * Supports HTTP Range continuation from partially downloaded .part files and SHA-256 verification.
   */
  suspend fun downloadPackResumable(
    serverBaseUrl: String,
    packId: String,
    expectedSha256: String,
    expectedVersion: String,
    onProgress: (DownloadProgress) -> Unit = {}
  ): File = withContext(Dispatchers.IO) {
    val safeId = packId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    val partFile = File(packsDir, "$safeId.part")
    val finalFile = File(packsDir, "$safeId.pak")
    val metaFile = File(packsDir, "$safeId.meta.json")

    if (finalFile.exists() && metaFile.exists()) {
      val actualSha = computeFileSha256(finalFile)
      if (expectedSha256.isBlank() || actualSha.equals(expectedSha256, ignoreCase = true)) {
        return@withContext finalFile
      }
    }

    val existingBytes = if (partFile.exists()) partFile.length() else 0L
    val streamUrl = "${serverBaseUrl.trimEnd('/')}/api/assets/stream/$safeId"
    val reqBuilder = Request.Builder().url(streamUrl).get()
    if (existingBytes > 0L) {
      reqBuilder.addHeader("Range", "bytes=$existingBytes-")
    }

    client.newCall(reqBuilder.build()).execute().use { response ->
      if (response.code == 416) {
        partFile.delete()
        throw IllegalStateException("Серверный Range сброшен, повторите загрузку")
      }
      if (!response.isSuccessful && response.code != 206) {
        throw IllegalStateException("Ошибка загрузки ресурса: HTTP ${response.code}")
      }

      val isPartial = response.code == 206
      val append = isPartial && existingBytes > 0L
      val headerSha = response.header("X-Pack-SHA256")?.lowercase() ?: expectedSha256.lowercase()
      val headerVer = response.header("X-Pack-Version") ?: expectedVersion
      val contentLen = response.body?.contentLength() ?: -1L
      val totalExpected = if (append && contentLen > 0) existingBytes + contentLen else contentLen

      val bodyStream = response.body?.byteStream() ?: throw IllegalStateException("Пустой поток ответа")
      var totalWritten = if (append) existingBytes else 0L

      FileOutputStream(partFile, append).use { fos ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
          val read = bodyStream.read(buffer)
          if (read == -1) break
          fos.write(buffer, 0, read)
          totalWritten += read
          onProgress(DownloadProgress(safeId, totalWritten, totalExpected, append))
        }
        fos.flush()
      }

      val computedSha = computeFileSha256(partFile)
      if (headerSha.isNotBlank() && !computedSha.equals(headerSha, ignoreCase = true)) {
        partFile.delete()
        throw IllegalStateException("Контрольная сумма SHA-256 не совпала ($computedSha != $headerSha)")
      }

      if (finalFile.exists()) finalFile.delete()
      if (!partFile.renameTo(finalFile)) {
        partFile.copyTo(finalFile, overwrite = true)
        partFile.delete()
      }

      metaFile.writeText(
        JSONObject()
          .put("packId", safeId)
          .put("version", headerVer)
          .put("sha256", computedSha)
          .put("totalBytes", finalFile.length())
          .put("localPath", finalFile.absolutePath)
          .toString()
      )

      finalFile
    }
  }

  private fun computeFileSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buf = ByteArray(64 * 1024)
      while (true) {
        val read = input.read(buf)
        if (read == -1) break
        digest.update(buf, 0, read)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
}
