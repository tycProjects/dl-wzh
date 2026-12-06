package com.example.ai

/**
 * Proyek di memori: peta path -> byte. Dibangun dari ZIP yang diunggah (atau dari nol
 * oleh AI), diubah lewat [AiPatchApplier], lalu dikemas ulang menjadi ZIP/APK.
 * Tidak bergantung pada Android agar mudah diuji.
 */
class VirtualProject(initial: Map<String, ByteArray> = emptyMap()) {

    private val map = LinkedHashMap<String, ByteArray>(initial)

    val files: Map<String, ByteArray> get() = map
    val isEmpty: Boolean get() = map.isEmpty()
    val fileCount: Int get() = map.size
    val totalBytes: Long get() = map.values.sumOf { it.size.toLong() }
    val paths: List<String> get() = map.keys.toList()

    fun contains(path: String) = map.containsKey(path)
    fun bytes(path: String): ByteArray? = map[path]
    fun write(path: String, data: ByteArray) { map[path] = data }
    fun delete(path: String): Boolean = map.remove(path) != null
    fun clear() = map.clear()

    fun readText(path: String): String? {
        val b = map[path] ?: return null
        return if (isTextPath(path, b)) b.toString(Charsets.UTF_8) else null
    }

    enum class ApkMode { WEB, RAW_APK, NONE }

    /** Menentukan apakah proyek ini bisa dibungkus langsung menjadi APK di perangkat. */
    fun apkMode(): ApkMode {
        val names = map.keys
        val lower = names.map { it.lowercase() }
        val rawApk = "androidmanifest.xml" in lower && lower.any { it == "classes.dex" }
        if (rawApk) return ApkMode.RAW_APK
        val isGradle = lower.any {
            it.endsWith("build.gradle") || it.endsWith("build.gradle.kts") ||
                it.endsWith("settings.gradle") || it.endsWith("settings.gradle.kts")
        }
        val hasHtml = lower.any { it.endsWith(".html") || it.endsWith(".htm") }
        if (isGradle) {
            val hasAssetHtml = lower.any {
                it.contains("src/main/assets/") && (it.endsWith(".html") || it.endsWith(".htm"))
            }
            return if (hasAssetHtml) ApkMode.WEB else ApkMode.NONE
        }
        return if (hasHtml) ApkMode.WEB else ApkMode.NONE
    }

    fun kindLabel(): String {
        val lower = map.keys.map { it.lowercase() }
        return when {
            apkMode() == ApkMode.RAW_APK -> "APK mentah"
            lower.any { it.endsWith("build.gradle") || it.endsWith("build.gradle.kts") } -> "Proyek Gradle Android"
            lower.any { it.endsWith(".html") || it.endsWith(".htm") } -> "Proyek Web / HTML5"
            else -> "Arsip umum"
        }
    }

    companion object {
        private val TEXT_EXT = setOf(
            "html", "htm", "css", "js", "mjs", "cjs", "ts", "tsx", "jsx", "json", "xml", "txt", "md",
            "kt", "kts", "java", "gradle", "properties", "pro", "yml", "yaml", "toml", "svg", "csv",
            "sh", "bat", "ini", "cfg", "conf", "gitignore", "env", "sql", "py", "rb", "php", "c", "h",
            "cpp", "dart", "swift", "vue", "scss", "less", "webmanifest", "map", "lock", "tsv"
        )
        private val BINARY_EXT = setOf(
            "png", "jpg", "jpeg", "gif", "webp", "ico", "bmp", "mp3", "mp4", "wav", "ogg", "woff", "woff2",
            "ttf", "otf", "eot", "zip", "jar", "apk", "dex", "so", "arsc", "class", "pdf", "bin", "aab"
        )
        private val TEXT_NAMES = setOf("gradlew", "license", "readme", "makefile", "dockerfile", ".gitignore")

        fun isTextPath(path: String, data: ByteArray): Boolean {
            val name = path.substringAfterLast('/').lowercase()
            val ext = name.substringAfterLast('.', "")
            if (name in TEXT_NAMES || ext in TEXT_EXT) return !hasNul(data)
            if (ext in BINARY_EXT) return false
            return !hasNul(data)
        }

        private fun hasNul(data: ByteArray): Boolean {
            val n = minOf(data.size, 4096)
            for (i in 0 until n) if (data[i] == 0.toByte()) return true
            return false
        }

        /**
         * Mengubah path dari AI/zip menjadi path relatif yang aman, atau null bila berbahaya
         * (path absolut, '..', karakter kontrol, terlalu panjang).
         */
        fun normalizePath(raw: String): String? {
            var p = raw.trim().replace('\\', '/')
            while (p.startsWith("./")) p = p.removePrefix("./")
            p = p.trimStart('/')
            if (p.isEmpty() || p.length > 240) return null
            if (p.any { it.code < 32 || it == ':' }) return null
            val segs = p.split('/')
            if (segs.any { it.isEmpty() || it == "." || it == ".." }) return null
            return segs.joinToString("/")
        }

        /** Membuang folder akar tunggal (mis. "proyek/") bila semua entri berada di dalamnya. */
        fun stripCommonRoot(entries: List<Pair<String, ByteArray>>): List<Pair<String, ByteArray>> {
            if (entries.isEmpty()) return entries
            val first = entries.first().first.substringBefore('/', "")
            if (first.isEmpty()) return entries
            val prefix = "$first/"
            return if (entries.all { it.first.startsWith(prefix) }) {
                entries.map { it.first.removePrefix(prefix) to it.second }.filter { it.first.isNotEmpty() }
            } else entries
        }
    }
}
