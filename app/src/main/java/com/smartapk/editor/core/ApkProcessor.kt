package com.smartapk.editor.core

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class ApkEntryInfo(val path: String, val sizeBytes: Long, val isCompressed: Boolean)

data class ApkMetadata(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val entries: List<ApkEntryInfo>
)

private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
    var bytesWritten: Long = 0
        private set
    override fun write(b: Int) { out.write(b); bytesWritten++ }
    override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); bytesWritten += len }
}

object ApkProcessor {

    fun inspectApk(context: Context, apkFile: File): ApkMetadata {
        val pm = context.packageManager
        val flags = PackageManager.GET_META_DATA
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }
        pkgInfo?.applicationInfo?.apply {
            sourceDir = apkFile.absolutePath
            publicSourceDir = apkFile.absolutePath
        }
        val appName = pkgInfo?.applicationInfo?.loadLabel(pm)?.toString() ?: "Unknown App"
        val packageName = pkgInfo?.packageName ?: "com.unknown.app"
        val versionName = pkgInfo?.versionName ?: "1.0"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo?.longVersionCode ?: 1L
        else @Suppress("DEPRECATION") (pkgInfo?.versionCode ?: 1).toLong()

        val entries = mutableListOf<ApkEntryInfo>()
        ZipFile(apkFile).use { zip ->
            val en = zip.entries()
            while (en.hasMoreElements()) {
                val e = en.nextElement()
                entries.add(ApkEntryInfo(e.name, e.size, e.method == ZipEntry.DEFLATED))
            }
        }
        return ApkMetadata(appName, packageName, versionName, versionCode, entries.sortedBy { it.path })
    }

    fun rebuildApk(
        sourceApk: File,
        unsignedOutputApk: File,
        stringReplacements: Map<String, String>,
        newIconBitmap: Bitmap?,
        extraAssets: Map<String, ByteArray> = emptyMap()
    ) {
        ZipFile(sourceApk).use { zip ->
            val cos = CountingOutputStream(FileOutputStream(unsignedOutputApk))
            ZipOutputStream(cos).use { zos ->
                val entries = zip.entries()
                val writtenNames = mutableSetOf<String>()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val name = entry.name
                    if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") || name == "META-INF/MANIFEST.MF")) {
                        continue
                    }
                    var data = extraAssets[name] ?: zip.getInputStream(entry).readBytes()

                    if (name == "AndroidManifest.xml" && stringReplacements.isNotEmpty()) {
                        data = AxmlEditor.patchStrings(data, stringReplacements)
                    } else if (newIconBitmap != null && isLauncherIconEntry(name)) {
                        val size = detectIconSize(name, data)
                        val scaled = Bitmap.createScaledBitmap(newIconBitmap, size, size, true)
                        val baos = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
                        data = baos.toByteArray()
                    }
                    writeAlignedEntry(zos, cos, name, data, entry.method == ZipEntry.STORED)
                    writtenNames.add(name)
                }
                for ((assetName, assetBytes) in extraAssets) {
                    if (!writtenNames.contains(assetName)) {
                        writeAlignedEntry(zos, cos, assetName, assetBytes, false)
                    }
                }
            }
        }
    }

    fun rebuildApkFromDir(dir: File, unsignedOutputApk: File) {
        val cos = CountingOutputStream(FileOutputStream(unsignedOutputApk))
        ZipOutputStream(cos).use { zos ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(dir).path.replace(File.separatorChar, '/')
                if (rel.startsWith("META-INF/") && (rel.endsWith(".SF") || rel.endsWith(".RSA") || rel.endsWith(".DSA") || rel == "META-INF/MANIFEST.MF")) {
                    return@forEach
                }
                val data = f.readBytes()
                writeAlignedEntry(zos, cos, rel, data, rel == "resources.arsc" || rel.endsWith(".so"))
            }
        }
    }

    private fun writeAlignedEntry(zos: ZipOutputStream, cos: CountingOutputStream, name: String, data: ByteArray, wasStored: Boolean) {
        val outEntry = ZipEntry(name)
        val mustStore = name == "resources.arsc" || name.endsWith(".so") || wasStored
        if (mustStore) {
            outEntry.method = ZipEntry.STORED
            outEntry.size = data.size.toLong()
            outEntry.compressedSize = data.size.toLong()
            val crc = CRC32(); crc.update(data)
            outEntry.crc = crc.value
            val headerSize = 30 + name.toByteArray(Charsets.UTF_8).size
            val align = if (name.endsWith(".so")) 4096 else 4
            val mod = ((cos.bytesWritten + headerSize) % align).toInt()
            if (mod != 0) outEntry.extra = ByteArray(align - mod)
        } else {
            outEntry.method = ZipEntry.DEFLATED
        }
        zos.putNextEntry(outEntry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun isLauncherIconEntry(name: String): Boolean {
        return name.endsWith(".png") && (name.contains("ic_launcher") || name.contains("app_icon")) &&
            (name.startsWith("res/mipmap") || name.startsWith("res/drawable"))
    }

    private fun detectIconSize(name: String, originalBytes: ByteArray): Int {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size, opts)
        if (opts.outWidth > 0) return opts.outWidth
        return when {
            name.contains("xxxhdpi") -> 192
            name.contains("xxhdpi") -> 144
            name.contains("xhdpi") -> 96
            name.contains("hdpi") -> 72
            else -> 48
        }
    }
}
