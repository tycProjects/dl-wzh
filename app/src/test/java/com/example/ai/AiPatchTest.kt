package com.example.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPatchTest {

    private fun project(vararg pairs: Pair<String, String>) =
        VirtualProject(pairs.associate { it.first to it.second.toByteArray() })

    @Test
    fun `parser membaca summary, write, replace, delete, dan meta`() {
        val raw = """
            <forge_summary>Menambah tombol dan menghapus file lama.</forge_summary>
            <forge_file path="index.html" action="write">
            <html><body>Halo</body></html>
            </forge_file>
            <forge_file path="app.js" action="replace">
            <find>let a = 1;</find>
            <replace>let a = 2;</replace>
            </forge_file>
            <forge_file path="old.txt" action="delete"/>
            <forge_meta name="Catatan" package="com.forge.catatan" version="1.2.0" color="#FF8800"/>
        """.trimIndent()
        val patch = AiPatchParser.parse(raw)

        assertEquals("Menambah tombol dan menghapus file lama.", patch.summary)
        assertEquals(3, patch.ops.size)
        assertEquals(AiOp.Write("index.html", "<html><body>Halo</body></html>"), patch.ops[0])
        assertEquals(AiOp.Replace("app.js", "let a = 1;", "let a = 2;"), patch.ops[1])
        assertEquals(AiOp.Delete("old.txt"), patch.ops[2])
        assertFalse(patch.incomplete)
        assertNull(patch.plainReply)
        val meta = patch.meta
        assertNotNull(meta)
        assertEquals("Catatan", meta!!.appName)
        assertEquals("com.forge.catatan", meta.packageName)
        assertEquals("1.2.0", meta.versionName)
        assertEquals(0xFFFF8800.toInt(), meta.accentColorArgb)
    }

    @Test
    fun `jawaban tanpa protokol dianggap balasan biasa`() {
        val patch = AiPatchParser.parse("Tentu, file ini sudah benar.")
        assertTrue(patch.ops.isEmpty())
        assertEquals("Tentu, file ini sudah benar.", patch.plainReply)
    }

    @Test
    fun `blok file terpotong ditandai incomplete dan tidak diterapkan`() {
        val raw = """
            <forge_summary>ok</forge_summary>
            <forge_file path="a.txt" action="write">
            lengkap
            </forge_file>
            <forge_file path="b.txt" action="write">
            terpotong di sini
        """.trimIndent()
        val patch = AiPatchParser.parse(raw)
        assertTrue(patch.incomplete)
        assertEquals(1, patch.ops.size)
        assertEquals("a.txt", patch.ops[0].path)
    }

    @Test
    fun `pagar markdown di sekeliling isi file dibuang`() {
        val raw = "<forge_file path=\"x.js\" action=\"write\">\n```js\nconsole.log(1);\n```\n</forge_file>"
        val op = AiPatchParser.parse(raw).ops.single() as AiOp.Write
        assertEquals("console.log(1);", op.content)
    }

    @Test
    fun `apply menulis, mengedit, dan menghapus`() {
        val p = project("app.js" to "let a = 1;\nlet b = 1;", "old.txt" to "x")
        val patch = AiPatch(
            summary = "s",
            ops = listOf(
                AiOp.Write("index.html", "<html></html>"),
                AiOp.Replace("app.js", "let a = 1;", "let a = 2;"),
                AiOp.Delete("old.txt")
            ),
            meta = null, incomplete = false, plainReply = null
        )
        val report = AiPatchApplier.apply(p, patch)
        assertEquals(3, report.applied.size)
        assertTrue(report.skipped.isEmpty())
        assertEquals("let a = 2;\nlet b = 1;", p.readText("app.js"))
        assertEquals("<html></html>", p.readText("index.html"))
        assertFalse(p.contains("old.txt"))
    }

    @Test
    fun `apply menolak path berbahaya`() {
        val p = project("a.txt" to "a")
        val bad = listOf("../evil.sh", "a/../../b", "C:\\x", "")
        val patch = AiPatch("s", bad.map { AiOp.Write(it, "pwn") }, null, false, null)
        val report = AiPatchApplier.apply(p, patch)
        assertTrue(report.applied.isEmpty())
        assertEquals(bad.size, report.skipped.size)
        assertEquals(1, p.fileCount)
    }

    @Test
    fun `replace yang tidak cocok dilewati tanpa merusak file`() {
        val p = project("a.txt" to "halo dunia")
        val patch = AiPatch("s", listOf(AiOp.Replace("a.txt", "tidak ada", "x")), null, false, null)
        val report = AiPatchApplier.apply(p, patch)
        assertEquals(1, report.skipped.size)
        assertEquals("halo dunia", p.readText("a.txt"))
    }

    @Test
    fun `file terpotong di konteks tidak boleh ditulis ulang penuh`() {
        val p = project("big.js" to "isi asli")
        val patch = AiPatch("s", listOf(AiOp.Write("big.js", "kosong")), null, false, null)
        val report = AiPatchApplier.apply(p, patch, protectedFromWrite = setOf("big.js"))
        assertEquals(1, report.skipped.size)
        assertEquals("isi asli", p.readText("big.js"))
    }

    @Test
    fun `stripCommonRoot membuang folder akar tunggal`() {
        val e = listOf("proj/index.html" to ByteArray(1), "proj/css/a.css" to ByteArray(1))
        assertEquals(listOf("index.html", "css/a.css"), VirtualProject.stripCommonRoot(e).map { it.first })
        val mixed = listOf("index.html" to ByteArray(1), "css/a.css" to ByteArray(1))
        assertEquals(listOf("index.html", "css/a.css"), VirtualProject.stripCommonRoot(mixed).map { it.first })
    }

    @Test
    fun `apkMode membedakan web, gradle tanpa aset, dan apk mentah`() {
        assertEquals(VirtualProject.ApkMode.WEB, project("index.html" to "<html/>").apkMode())
        assertEquals(
            VirtualProject.ApkMode.NONE,
            project("app/build.gradle.kts" to "x", "app/src/main/java/A.kt" to "class A").apkMode()
        )
        assertEquals(
            VirtualProject.ApkMode.WEB,
            project("app/build.gradle.kts" to "x", "app/src/main/assets/index.html" to "<html/>").apkMode()
        )
        assertEquals(
            VirtualProject.ApkMode.RAW_APK,
            VirtualProject(mapOf("AndroidManifest.xml" to byteArrayOf(3, 0, 8, 0), "classes.dex" to ByteArray(4))).apkMode()
        )
    }

    @Test
    fun `konteks memprioritaskan file yang disebut dan menandai file terpotong`() {
        val big = "x".repeat(30_000)
        val p = project("a.js" to "small", "big.js" to big, "notes.txt" to "catatan")
        val ctx = AiContextBuilder.build(p, "ubah a.js", budgetChars = 200_000)
        assertTrue(ctx.text.contains("<forge_source path=\"a.js\">"))
        assertTrue(ctx.truncatedPaths.contains("big.js"))
        assertFalse(ctx.truncatedPaths.contains("a.js"))
        assertTrue(ctx.text.indexOf("a.js\">") < ctx.text.indexOf("big.js\">"))
    }
}
