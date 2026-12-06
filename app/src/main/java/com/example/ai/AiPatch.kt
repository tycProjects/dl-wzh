package com.example.ai

sealed class AiOp {
    abstract val path: String
    data class Write(override val path: String, val content: String) : AiOp()
    data class Replace(override val path: String, val find: String, val replace: String) : AiOp()
    data class Delete(override val path: String) : AiOp()
}

data class AiMeta(
    val appName: String?,
    val packageName: String?,
    val versionName: String?,
    val accentColorArgb: Int?
)

data class AiPatch(
    val summary: String,
    val ops: List<AiOp>,
    val meta: AiMeta?,
    /** true bila jawaban terpotong di tengah blok file (blok terakhir diabaikan). */
    val incomplete: Boolean,
    /** Teks mentah bila AI tidak memakai protokol sama sekali (mis. hanya menjawab pertanyaan). */
    val plainReply: String?
)

data class ApplyReport(val applied: List<String>, val skipped: List<String>)

object AiPatchParser {

    private val opts = setOf(RegexOption.DOT_MATCHES_ALL)
    private val summaryRe = Regex("<forge_summary>(.*?)</forge_summary>", opts)
    private val metaRe = Regex("<forge_meta\\s+([^>]*?)/?>", opts)
    private val attrRe = Regex("(\\w+)\\s*=\\s*\"([^\"]*)\"")
    private val fileRe = Regex("<forge_file\\s+([^>]*?)(?:/>|>(.*?)</forge_file>)", opts)
    private val findRe = Regex("<find>(.*?)</find>", opts)
    private val replaceRe = Regex("<replace>(.*?)</replace>", opts)

    fun parse(rawInput: String): AiPatch {
        val raw = rawInput.trim()
        val summary = summaryRe.find(raw)?.groupValues?.get(1)?.trim().orEmpty()

        val meta = metaRe.find(raw)?.let { m ->
            val a = attrRe.findAll(m.groupValues[1]).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
            AiMeta(
                appName = a["name"]?.trim()?.takeIf { it.isNotBlank() },
                packageName = a["package"]?.trim()?.takeIf { it.isNotBlank() },
                versionName = a["version"]?.trim()?.takeIf { it.isNotBlank() },
                accentColorArgb = a["color"]?.let { parseColor(it) }
            )
        }

        val ops = mutableListOf<AiOp>()
        var parsedBlocks = 0
        for (m in fileRe.findAll(raw)) {
            parsedBlocks++
            val attrs = attrRe.findAll(m.groupValues[1]).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
            val path = attrs["path"] ?: continue
            val action = (attrs["action"] ?: "write").lowercase()
            val body = m.groups[2]?.value
            when (action) {
                "delete" -> ops += AiOp.Delete(path)
                "replace" -> {
                    val b = body ?: continue
                    val find = findRe.find(b)?.groupValues?.get(1) ?: continue
                    val rep = replaceRe.find(b)?.groupValues?.get(1) ?: ""
                    ops += AiOp.Replace(path, trimOneNewline(find), trimOneNewline(rep))
                }
                else -> {
                    val b = body ?: continue
                    ops += AiOp.Write(path, unwrapFence(trimOneNewline(b)))
                }
            }
        }
        val opened = Regex("<forge_file\\b").findAll(raw).count()
        val incomplete = opened > parsedBlocks

        val usedProtocol = summary.isNotEmpty() || opened > 0 || meta != null
        return AiPatch(
            summary = summary.ifBlank { if (ops.isNotEmpty()) "(AI tidak memberi ringkasan)" else "" },
            ops = ops,
            meta = meta,
            incomplete = incomplete,
            plainReply = if (usedProtocol) null else raw
        )
    }

    private fun trimOneNewline(s: String): String {
        var r = s
        if (r.startsWith("\r\n")) r = r.substring(2) else if (r.startsWith("\n")) r = r.substring(1)
        if (r.endsWith("\r\n")) r = r.substring(0, r.length - 2) else if (r.endsWith("\n")) r = r.substring(0, r.length - 1)
        return r
    }

    /** Jika seluruh isi file dibungkus pagar markdown ```lang ... ```, buang pagarnya. */
    private fun unwrapFence(s: String): String {
        val t = s.trim()
        if (t.startsWith("```") && t.endsWith("```") && t.length >= 6) {
            val firstNl = t.indexOf('\n')
            if (firstNl > 0) return t.substring(firstNl + 1, t.length - 3).trimEnd('\n')
        }
        return s
    }

    private fun parseColor(raw: String): Int? {
        val h = raw.trim().removePrefix("#")
        if (h.length != 6 || !h.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        return (0xFF000000L or h.toLong(16)).toInt()
    }
}

object AiPatchApplier {

    private const val MAX_PROJECT_BYTES = 96L * 1024 * 1024

    /**
     * Menerapkan operasi AI ke [project]. Operasi yang gagal dilewati dan dilaporkan,
     * tidak menggagalkan operasi lain.
     * @param protectedFromWrite file yang konteksnya terpotong: tidak boleh ditimpa penuh.
     */
    fun apply(
        project: VirtualProject,
        patch: AiPatch,
        protectedFromWrite: Set<String> = emptySet()
    ): ApplyReport {
        val applied = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        for (op in patch.ops) {
            val path = VirtualProject.normalizePath(op.path)
            if (path == null) {
                skipped += "Path tidak aman ditolak: ${op.path.take(80)}"
                continue
            }
            when (op) {
                is AiOp.Write -> {
                    val data = op.content.toByteArray(Charsets.UTF_8)
                    when {
                        path in protectedFromWrite && project.contains(path) ->
                            skipped += "$path: konteks terpotong, tulis-ulang penuh ditolak (minta AI memakai replace)"
                        project.totalBytes + data.size > MAX_PROJECT_BYTES ->
                            skipped += "$path: melebihi batas ukuran proyek"
                        else -> {
                            val existed = project.contains(path)
                            project.write(path, data)
                            applied += (if (existed) "Ubah " else "Baru ") + "$path (${op.content.lines().size} baris)"
                        }
                    }
                }
                is AiOp.Replace -> {
                    val text = project.readText(path)
                    if (text == null) {
                        skipped += "$path: tidak ada / bukan file teks"
                        continue
                    }
                    var find = op.find
                    var idx = text.indexOf(find)
                    if (idx < 0 && find.trim().isNotEmpty()) {
                        find = find.trim()
                        idx = text.indexOf(find)
                    }
                    if (idx < 0 || find.isEmpty()) {
                        skipped += "$path: teks yang dicari tidak ditemukan"
                        continue
                    }
                    val multiple = text.indexOf(find, idx + find.length) >= 0
                    val updated = text.substring(0, idx) + op.replace + text.substring(idx + find.length)
                    project.write(path, updated.toByteArray(Charsets.UTF_8))
                    applied += "Edit $path" + if (multiple) " (kemunculan pertama dari beberapa)" else ""
                }
                is AiOp.Delete -> {
                    if (project.delete(path)) applied += "Hapus $path" else skipped += "$path: tidak ada untuk dihapus"
                }
            }
        }
        return ApplyReport(applied, skipped)
    }
}
