package com.example

import com.example.engine.ApkPackager
import com.example.engine.ArscEmitter
import com.example.engine.Asn1Der
import com.example.engine.AxmlEmitter
import com.example.engine.DexEmitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class ForgeEngineUnitTest {

    @Test
    fun `generated apk passes apksigner dexdump and aapt2 badging`() {
        val tmpDir = Files.createTempDirectory("forgeapk_test").toFile()
        try {
            val pkg = "com.portal.berita"
            val appName = "Portal Berita"
            val manifest = AxmlEmitter.buildManifest(
                AxmlEmitter.ManifestSpec(
                    packageName = pkg,
                    appName = appName,
                    versionCode = 12,
                    versionName = "1.2.0"
                )
            )
            val arsc = ArscEmitter.buildResourcesArsc(pkg, appName)
            val dex = DexEmitter.buildClassesDex(
                DexEmitter.WebViewDexConfig(
                    packageName = pkg,
                    targetUrl = "https://example.org"
                )
            )
            // Minimal valid 1x1 PNG
            val minimalPng = byteArrayOf(
                0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
                0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(), 0x89.toByte(),
                0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
                0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
                0x0D, 0x0A, 0x2D, 0xB4.toByte(),
                0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
                0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
            )

            val identity = Asn1Der.generateRsaIdentity()
            val outApk = File(tmpDir, "portal.apk")
            val result = ApkPackager.packageAndSignApk(
                entries = listOf(
                    ApkPackager.ZipEntryInput("AndroidManifest.xml", manifest, stored = false),
                    ApkPackager.ZipEntryInput("resources.arsc", arsc, stored = true),
                    ApkPackager.ZipEntryInput("classes.dex", dex, stored = false),
                    ApkPackager.ZipEntryInput("res/drawable/ic_app.png", minimalPng, stored = true)
                ),
                identity = identity,
                outputFile = outApk
            )

            assertTrue(result.outputFile.exists())
            ZipFile(outApk).use { zf ->
                assertEquals(ZipEntry.STORED, zf.getEntry("resources.arsc").method)
            }

            val apksigner = File("/opt/android/sdk/build-tools/36.0.0/apksigner")
            if (apksigner.exists()) {
                val proc = ProcessBuilder(apksigner.absolutePath, "verify", "--verbose", outApk.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader().readText()
                assertEquals("apksigner verify failed:\n$out", 0, proc.waitFor())
            }

            val dexdump = File("/opt/android/sdk/build-tools/36.0.0/dexdump")
            if (dexdump.exists()) {
                val dexFile = File(tmpDir, "classes.dex").apply { writeBytes(dex) }
                val proc = ProcessBuilder(dexdump.absolutePath, "-f", "-d", dexFile.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader().readText()
                assertEquals("dexdump failed:\n$out", 0, proc.waitFor())
            }

            val aapt2 = File("/opt/android/sdk/build-tools/36.0.0/aapt2")
            if (aapt2.exists()) {
                val proc = ProcessBuilder(aapt2.absolutePath, "dump", "badging", outApk.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader().readText()
                assertEquals("aapt2 dump badging failed:\n$out", 0, proc.waitFor())
                assertTrue("Missing package name in badging:\n$out", out.contains("com.portal.berita"))
                assertTrue("Missing label in badging:\n$out", out.contains("Portal Berita"))
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `static code audit detects html script mismatch missing asset and js brace error`() {
        val repo = com.example.ai.AiForgeRepository()
        val files = listOf(
            com.example.ai.AiGeneratedFile(
                path = "index.html",
                content = """
                    <!DOCTYPE html>
                    <html>
                    <body>
                    <script src="missing.js"></script>
                    <script>console.log('hi')
                    </body>
                    </html>
                """.trimIndent()
            ),
            com.example.ai.AiGeneratedFile(
                path = "app.js",
                content = "function run() { if (true) { return 1; }"
            )
        )
        val issues = repo.runLocalStaticAudit(files)
        assertTrue("Expected unclosed script error", issues.any { it.filePath == "index.html" && it.message.contains("<script>") })
        assertTrue("Expected missing asset warning", issues.any { it.filePath == "index.html" && it.message.contains("missing.js") })
        assertTrue("Expected unclosed brace error in app.js", issues.any { it.filePath == "app.js" && it.message.contains("{") })
    }
}
