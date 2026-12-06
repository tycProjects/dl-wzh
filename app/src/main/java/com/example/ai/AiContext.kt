package com.example.ai

data class AiContext(
    val text: String,
    /** File yang isinya dipotong di konteks (tidak boleh ditimpa penuh). */
    val truncatedPaths: Set<String>,
    val omittedCount: Int
)

/** Menyusun cuplikan proyek (pohon file + isi teks) yang muat di jendela konteks AI. */
object AiContextBuilder {

    private const val PER_FILE_CAP = 24_000
    private const val MENTIONED_CAP = 60_000
    private val KEY_NAMES = listOf(
        "index.html", "androidmanifest.xml", "build.gradle", "settings.gradle", "mainactivity",
        "package.json", "strings.xml", "manifest.json", "app.js", "main.js", "style.css"
    )

    fun build(project: VirtualProject, userPrompt: String, budgetChars: Int = 90_000): AiContext {
        val promptLower = userPrompt.lowercase()
        val entries = project.files.entries.toList()

        val tree = buildString {
            appendLine("FILE TREE (${entries.size} file, ${project.totalBytes} byte):")
            entries.take(400).forEach { appendLine("${it.key}  (${it.value.size} B)") }
            if (entries.size > 400) appendLine("... dan ${entries.size - 400} file lain")
        }

        fun priority(path: String, size: Int): Long {
            val lower = path.lowercase()
            val base = lower.substringAfterLast('/')
            val mentioned = promptLower.contains(lower) || (base.length >= 3 && promptLower.contains(base))
            val key = KEY_NAMES.any { base.contains(it) }
            val tier = when { mentioned -> 0L; key -> 1L; else -> 2L }
            return tier * 1_000_000_000L + size
        }

        val textFiles = entries
            .filter { VirtualProject.isTextPath(it.key, it.value) }
            .sortedBy { priority(it.key, it.value.size) }

        val sb = StringBuilder()
        val truncated = mutableSetOf<String>()
        var used = tree.length
        var included = 0
        for (e in textFiles) {
            val lower = e.key.lowercase()
            val base = lower.substringAfterLast('/')
            val mentioned = promptLower.contains(lower) || (base.length >= 3 && promptLower.contains(base))
            val cap = if (mentioned) MENTIONED_CAP else PER_FILE_CAP
            val full = e.value.toString(Charsets.UTF_8)
            val body = if (full.length > cap) full.take(cap) else full
            val cost = body.length + e.key.length + 80
            if (used + cost > budgetChars) continue
            used += cost
            included++
            sb.append("<forge_source path=\"").append(e.key).append("\">\n").append(body)
            if (full.length > cap) {
                truncated += e.key
                sb.append("\n[TERPOTONG: ${full.length - cap} karakter lagi tidak ditampilkan; JANGAN tulis-ulang file ini, gunakan replace]")
            }
            sb.append("\n</forge_source>\n")
        }
        val omitted = textFiles.size - included
        val out = buildString {
            append("<forge_project>\n").append(tree)
            if (omitted > 0) appendLine("\n(${omitted} file teks tidak disertakan isinya karena batas konteks; sebutkan nama file di permintaan agar disertakan.)")
            appendLine("\nFILE CONTENTS:")
            append(sb)
            append("</forge_project>")
        }
        return AiContext(out, truncated, omitted)
    }
}
