package com.cxmt.manager

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object FileOps {

    fun unique(f: File): File {
        if (!f.exists()) return f
        val base = f.nameWithoutExtension
        val ext = if (f.extension.isEmpty()) "" else "." + f.extension
        var i = 1
        var n = File(f.parentFile, "$base ($i)$ext")
        while (n.exists()) {
            i++
            n = File(f.parentFile, "$base ($i)$ext")
        }
        return n
    }

    fun copy(src: File, dstDir: File): File {
        val target = unique(File(dstDir, src.name))
        if (src.isDirectory) {
            if (dstDir.canonicalPath.startsWith(src.canonicalPath)) {
                throw IOException("Não é possível copiar uma pasta para dentro dela mesma")
            }
            src.copyRecursively(target, false)
        } else {
            src.copyTo(target, false)
        }
        return target
    }

    fun move(src: File, dstDir: File) {
        if (src.parentFile?.canonicalPath == dstDir.canonicalPath) return
        val target = unique(File(dstDir, src.name))
        if (src.renameTo(target)) return
        copy(src, dstDir)
        if (!src.deleteRecursively()) throw IOException("Falha ao apagar origem: ${src.name}")
    }

    fun delete(f: File) {
        if (!f.deleteRecursively()) throw IOException("Falha ao excluir: ${f.name}")
    }

    fun zip(files: List<File>, out: File) {
        ZipOutputStream(BufferedOutputStream(FileOutputStream(out))).use { z ->
            fun add(f: File, path: String) {
                if (f.isDirectory) {
                    val kids = f.listFiles() ?: return
                    if (kids.isEmpty()) {
                        z.putNextEntry(ZipEntry("$path/"))
                        z.closeEntry()
                    }
                    kids.forEach { add(it, "$path/${it.name}") }
                } else {
                    z.putNextEntry(ZipEntry(path))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
            }
            files.forEach { add(it, it.name) }
        }
    }

    fun unzip(zip: File, dest: File) {
        dest.mkdirs()
        val root = dest.canonicalPath
        ZipFile(zip).use { zf ->
            val en = zf.entries()
            while (en.hasMoreElements()) {
                val e = en.nextElement()
                val out = File(dest, e.name)
                val p = out.canonicalPath
                if (p != root && !p.startsWith(root + File.separator)) {
                    throw SecurityException("Entrada inválida: ${e.name}")
                }
                if (e.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    zf.getInputStream(e).use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                }
            }
        }
    }

    fun listZip(zip: File, max: Int = 1000): List<Pair<String, Long>> {
        val res = ArrayList<Pair<String, Long>>()
        ZipFile(zip).use { zf ->
            val en = zf.entries()
            while (en.hasMoreElements() && res.size < max) {
                val e = en.nextElement()
                res.add(e.name to e.size)
            }
        }
        return res
    }

    fun extractEntry(zip: File, name: String, cacheDir: File): File {
        val out = File(File(cacheDir, "entry"), name.substringAfterLast('/'))
        out.parentFile?.mkdirs()
        ZipFile(zip).use { zf ->
            val e = zf.getEntry(name) ?: throw IOException("Entrada não encontrada: $name")
            zf.getInputStream(e).use { i -> out.outputStream().use { o -> i.copyTo(o) } }
        }
        return out
    }

    fun replaceInZip(zip: File, entry: String, src: File) {
        val tmp = File(zip.parentFile, zip.name + ".tmp")
        ZipFile(zip).use { zf ->
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { z ->
                val en = zf.entries()
                while (en.hasMoreElements()) {
                    val e = en.nextElement()
                    val ne = ZipEntry(e.name)
                    if (e.name == entry) {
                        z.putNextEntry(ne)
                        src.inputStream().use { it.copyTo(z) }
                        z.closeEntry()
                    } else {
                        if (e.method == ZipEntry.STORED) {
                            ne.method = ZipEntry.STORED
                            ne.size = e.size
                            ne.compressedSize = e.size
                            ne.crc = e.crc
                        }
                        z.putNextEntry(ne)
                        if (!e.isDirectory) zf.getInputStream(e).use { it.copyTo(z) }
                        z.closeEntry()
                    }
                }
            }
        }
        if (!zip.delete() || !tmp.renameTo(zip)) throw IOException("Falha ao substituir o ZIP")
    }

    fun hash(f: File, algo: String): String {
        val md = MessageDigest.getInstance(algo)
        f.inputStream().use { i ->
            val buf = ByteArray(65536)
            while (true) {
                val n = i.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun hexDump(f: File, limit: Int = 4096): String {
        val data = f.inputStream().use { i ->
            val buf = ByteArray(limit)
            val n = i.read(buf)
            if (n <= 0) ByteArray(0) else buf.copyOf(n)
        }
        val sb = StringBuilder()
        var off = 0
        while (off < data.size) {
            val end = minOf(off + 16, data.size)
            sb.append("%08x  ".format(off))
            for (k in off until off + 16) {
                if (k < end) sb.append("%02x ".format(data[k])) else sb.append("   ")
            }
            sb.append(" |")
            for (k in off until end) {
                val c = data[k].toInt() and 0xFF
                sb.append(if (c in 32..126) c.toChar() else '.')
            }
            sb.append("|\n")
            off += 16
        }
        return sb.toString()
    }

    fun totalSize(f: File): Long =
        if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun human(b: Long): String {
        if (b < 1024) return "$b B"
        val u = arrayOf("KB", "MB", "GB", "TB")
        var v = b.toDouble()
        var i = -1
        while (v >= 1024 && i < u.size - 1) {
            v /= 1024
            i++
        }
        return "%.1f %s".format(v, u[i])
    }

    private val textExt = setOf(
        "txt", "md", "json", "xml", "html", "htm", "css", "js", "kt", "java", "smali", "gradle",
        "properties", "yml", "yaml", "ini", "cfg", "conf", "log", "csv", "sh", "py", "c", "cpp",
        "h", "sql", "toml", "gd", "tscn", "tres", "bat", "rc"
    )

    fun isText(f: File) = f.extension.lowercase() in textExt
    fun isZip(f: File) = f.extension.lowercase() in setOf("zip", "jar", "apks", "xapk", "aab", "mtz")
    fun isApk(f: File) = f.extension.lowercase() == "apk"
}
