package com.example.data.zip

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.remote.AppErrorException
import com.example.domain.model.AppError
import com.example.domain.model.ExtractedZipFile
import com.example.domain.model.ZipArchiveSelection
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class ZipSecurityLimits(
  val maxEntryCount: Int = 5_000,
  val maxSingleFileBytes: Long = 50L * 1024L * 1024L,
  val maxTotalUncompressedBytes: Long = 250L * 1024L * 1024L,
  val maxCompressionRatio: Double = 100.0,
)

object ZipStreamExtractor {
  suspend fun extractStreamSafely(
    inputStream: InputStream,
    stagingRoot: File,
    limits: ZipSecurityLimits = ZipSecurityLimits(),
  ): List<ExtractedZipFile> =
    withContext(Dispatchers.IO) {
      stagingRoot.mkdirs()
      val canonicalRoot = stagingRoot.canonicalFile
      val buffered = BufferedInputStream(inputStream)

      buffered.mark(4)
      val header = ByteArray(4)
      val headerRead = buffered.read(header)
      buffered.reset()

      val isZipSignature =
        headerRead >= 4 &&
          header[0] == 'P'.code.toByte() &&
          header[1] == 'K'.code.toByte() &&
          ((header[2] == 3.toByte() && header[3] == 4.toByte()) ||
            (header[2] == 5.toByte() && header[3] == 6.toByte()))

      if (!isZipSignature) {
        throw AppErrorException(
          AppError.InvalidZipArchive("Invalid ZIP signature. The file may be corrupted or not a ZIP archive.")
        )
      }

      val results = mutableListOf<ExtractedZipFile>()
      val seenPaths = mutableSetOf<String>()
      var totalExtractedBytes = 0L
      var entryCount = 0
      val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

      ZipInputStream(buffered, StandardCharsets.UTF_8).use { zipStream ->
        var entry: ZipEntry? = zipStream.nextEntry
        while (entry != null) {
          ensureActive()
          entryCount++
          if (entryCount > limits.maxEntryCount) {
            throw AppErrorException(
              AppError.DecompressionLimitExceeded(
                "ZIP archive exceeds maximum allowed entry count (${limits.maxEntryCount})."
              )
            )
          }

          val rawName = entry.name
          val sanitizedPath = ZipProcessor.validateAndNormalizeZipPath(rawName)

          if (entry.isDirectory || rawName.endsWith("/")) {
            val dirFile = File(canonicalRoot, sanitizedPath)
            verifyCanonicalConfinement(canonicalRoot, dirFile, rawName)
            dirFile.mkdirs()
            zipStream.closeEntry()
            entry = zipStream.nextEntry
            continue
          }

          if (sanitizedPath.isEmpty()) {
            zipStream.closeEntry()
            entry = zipStream.nextEntry
            continue
          }

          val uniquePath = resolveDuplicatePath(sanitizedPath, seenPaths)
          seenPaths.add(uniquePath)

          val targetFile = File(canonicalRoot, uniquePath)
          verifyCanonicalConfinement(canonicalRoot, targetFile, rawName)
          targetFile.parentFile?.mkdirs()

          var entryBytes = 0L
          FileOutputStream(targetFile).use { out ->
            while (true) {
              ensureActive()
              val read = zipStream.read(buffer)
              if (read == -1) break
              entryBytes += read
              totalExtractedBytes += read

              if (entryBytes > limits.maxSingleFileBytes) {
                throw AppErrorException(
                  AppError.FileTooLarge(
                    "File '$uniquePath' exceeds maximum single-file size (${limits.maxSingleFileBytes / (1024 * 1024)} MB)."
                  )
                )
              }
              if (totalExtractedBytes > limits.maxTotalUncompressedBytes) {
                throw AppErrorException(
                  AppError.DecompressionLimitExceeded(
                    "Total uncompressed ZIP size exceeds ${limits.maxTotalUncompressedBytes / (1024 * 1024)} MB safety limit."
                  )
                )
              }
              val compressedSize = entry.compressedSize
              if (compressedSize > 0L && entryBytes > 1024L * 1024L) {
                val ratio = entryBytes.toDouble() / compressedSize.toDouble()
                if (ratio > limits.maxCompressionRatio) {
                  throw AppErrorException(
                    AppError.DecompressionLimitExceeded(
                      "Decompression ratio for '$uniquePath' exceeded safety limit (${limits.maxCompressionRatio.toInt()}x)."
                    )
                  )
                }
              }

              out.write(buffer, 0, read)
            }
          }

          results.add(
            ExtractedZipFile(
              relativePath = uniquePath,
              name = targetFile.name,
              sizeBytes = entryBytes,
              stagingPath = targetFile.absolutePath,
              isTextFile = ZipProcessor.isLikelyTextFile(targetFile, uniquePath),
            )
          )

          zipStream.closeEntry()
          entry = zipStream.nextEntry
        }
      }

      if (results.isEmpty()) {
        throw AppErrorException(
          AppError.InvalidZipArchive("The selected ZIP archive contains no extractable files.")
        )
      }

      results
    }

  private fun verifyCanonicalConfinement(canonicalRoot: File, targetFile: File, rawName: String) {
    val canonicalTarget = targetFile.canonicalFile
    val rootPrefix = canonicalRoot.path.trimEnd(File.separatorChar) + File.separator
    if (canonicalTarget.path != canonicalRoot.path && !canonicalTarget.path.startsWith(rootPrefix)) {
      throw AppErrorException(AppError.PathTraversalBlocked(rawName))
    }
  }

  private fun resolveDuplicatePath(path: String, seenPaths: Set<String>): String {
    if (!seenPaths.contains(path)) return path
    val lastSlash = path.lastIndexOf('/')
    val dir = if (lastSlash >= 0) path.substring(0, lastSlash + 1) else ""
    val fileName = if (lastSlash >= 0) path.substring(lastSlash + 1) else path
    val dot = fileName.lastIndexOf('.')
    val stem = if (dot > 0) fileName.substring(0, dot) else fileName
    val ext = if (dot > 0) fileName.substring(dot) else ""
    var idx = 1
    while (true) {
      val candidate = "$dir${stem}_($idx)$ext"
      if (!seenPaths.contains(candidate)) return candidate
      idx++
    }
  }
}

@Singleton
class ZipProcessor
@Inject
constructor(
  @ApplicationContext private val context: Context,
) {
  private val limits = ZipSecurityLimits()

  suspend fun inspectAndStageZipUri(
    uri: Uri,
    limitsOverride: ZipSecurityLimits = limits,
  ): ZipArchiveSelection =
    withContext(Dispatchers.IO) {
      val metadata = queryOpenableMetadata(uri)
      val fileName = metadata.first ?: "archive.zip"
      val fileSize = metadata.second

      if (!fileName.endsWith(".zip", ignoreCase = true)) {
        val mime = context.contentResolver.getType(uri)
        if (mime != null && !mime.contains("zip", ignoreCase = true) && mime != "application/octet-stream") {
          throw AppErrorException(
            AppError.InvalidZipArchive("Selected file '$fileName' is not a valid .zip archive.")
          )
        }
      }

      val stagingRoot =
        File(context.filesDir, "zip_staging/${UUID.randomUUID()}").apply { mkdirs() }

      try {
        context.contentResolver.openInputStream(uri)?.use { rawStream ->
          val extracted =
            ZipStreamExtractor.extractStreamSafely(
              inputStream = rawStream,
              stagingRoot = stagingRoot,
              limits = limitsOverride,
            )
          ZipArchiveSelection(
            id = stagingRoot.name,
            uriString = uri.toString(),
            fileName = fileName,
            sizeBytes = fileSize,
            entries = extracted,
          )
        }
          ?: throw AppErrorException(
            AppError.InvalidZipArchive("Unable to open selected ZIP archive.")
          )
      } catch (t: Throwable) {
        stagingRoot.deleteRecursively()
        if (t is AppErrorException) throw t
        throw AppErrorException(
          AppError.InvalidZipArchive("Failed to read ZIP archive: ${t.message ?: "Malformed archive"}")
        )
      }
    }

  fun cleanupStagingFolder(selection: ZipArchiveSelection) {
    val stagingDir = File(context.filesDir, "zip_staging/${selection.id}")
    if (stagingDir.exists()) {
      stagingDir.deleteRecursively()
    }
  }

  private fun queryOpenableMetadata(uri: Uri): Pair<String?, Long> {
    var displayName: String? = null
    var sizeBytes = 0L
    runCatching {
      context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
        }
      }
    }
    return displayName to sizeBytes
  }

  companion object {
    private val textExtensions =
      setOf(
        "txt", "md", "markdown", "json", "xml", "yml", "yaml", "toml", "properties",
        "kt", "kts", "java", "js", "jsx", "ts", "tsx", "py", "rb", "go", "rs",
        "c", "cpp", "h", "hpp", "cs", "swift", "php", "html", "htm", "css", "scss",
        "sql", "sh", "bash", "zsh", "gradle", "gitignore", "gitattributes", "env",
        "dockerfile", "makefile", "csv", "svg", "ini", "cfg", "conf",
      )

    fun validateAndNormalizeZipPath(rawEntryName: String): String {
      if (rawEntryName.contains('\u0000')) {
        throw AppErrorException(AppError.PathTraversalBlocked(rawEntryName))
      }
      val unixified = rawEntryName.replace('\\', '/')
      if (unixified.startsWith("/") || Regex("^[A-Za-z]:").containsMatchIn(unixified)) {
        throw AppErrorException(AppError.PathTraversalBlocked(rawEntryName))
      }
      val segments = unixified.split('/').filter { it.isNotEmpty() }
      for (seg in segments) {
        if (seg == "." || seg == "..") {
          throw AppErrorException(AppError.PathTraversalBlocked(rawEntryName))
        }
      }
      return segments.joinToString("/")
    }

    fun isLikelyTextFile(file: File?, path: String): Boolean {
      val name = path.substringAfterLast('/').lowercase()
      val ext = name.substringAfterLast('.', "")
      if (name in setOf("readme", "license", "makefile", "dockerfile", ".gitignore", ".env", ".env.example")) {
        return true
      }
      if (ext in textExtensions) return true
      if (file == null || !file.exists() || file.length() > 1_000_000L) return false
      return runCatching {
          val sample = ByteArray(minOf(512, file.length().toInt()))
          file.inputStream().use { it.read(sample) }
          sample.none { it == 0.toByte() }
        }
        .getOrDefault(false)
    }

    fun isTextExtension(path: String): Boolean {
      val name = path.substringAfterLast('/').lowercase()
      val ext = name.substringAfterLast('.', "")
      return ext in textExtensions ||
        name in setOf("readme", "license", "makefile", "dockerfile", ".gitignore", ".env", ".env.example")
    }
  }
}
