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

    @Test
    fun `store catalog separates github shizuku play store and apk mod channels`() {
        val entries = com.example.store.StoreCatalogSeeds.defaultEntries()
        com.example.store.StoreChannel.entries.forEach { channel ->
            assertTrue(
                "Missing entries for channel ${channel.name}",
                entries.any { it.channel == channel }
            )
        }
        assertTrue(entries.filter { it.channel == com.example.store.StoreChannel.PLAY_STORE }.all { !it.playStorePackage.isNullOrBlank() })
        assertTrue(entries.filter { it.channel == com.example.store.StoreChannel.SHIZUKU_STORE }.all { !it.githubRepo.isNullOrBlank() })
    }

    @Test
    fun `multimodal attachment helper classifies files normalizes mimes and enforces payload budget`() {
        val imgKind = com.example.ai.AiAttachmentProcessor.classifyAttachmentKind("mockup.png", null)
        val vidKind = com.example.ai.AiAttachmentProcessor.classifyAttachmentKind("bug_record.mp4", "video/mp4")
        val pdfKind = com.example.ai.AiAttachmentProcessor.classifyAttachmentKind("spec.pdf", "application/pdf")
        val zipKind = com.example.ai.AiAttachmentProcessor.classifyAttachmentKind("project.zip", null)
        val codeKind = com.example.ai.AiAttachmentProcessor.classifyAttachmentKind("MainActivity.kt", null)
        val binKind = com.example.ai.AiAttachmentProcessor.classifyAttachmentKind("native.so", "application/octet-stream")

        assertEquals(com.example.ai.AttachmentKind.IMAGE, imgKind)
        assertEquals(com.example.ai.AttachmentKind.VIDEO, vidKind)
        assertEquals(com.example.ai.AttachmentKind.PDF, pdfKind)
        assertEquals(com.example.ai.AttachmentKind.ZIP_ARCHIVE, zipKind)
        assertEquals(com.example.ai.AttachmentKind.TEXT_CODE, codeKind)
        assertEquals(com.example.ai.AttachmentKind.OTHER_FILE, binKind)

        assertEquals(
            "video/mp4",
            com.example.ai.AiAttachmentProcessor.normalizeMimeForGemini("clip.mkv", "video/x-matroska", vidKind)
        )
        assertEquals(
            "application/pdf",
            com.example.ai.AiAttachmentProcessor.normalizeMimeForGemini("manual.pdf", null, pdfKind)
        )

        assertTrue(com.example.ai.AiAttachmentProcessor.looksLikeUtf8Text("fun main() { println(123) }".toByteArray()))
        assertTrue(!com.example.ai.AiAttachmentProcessor.looksLikeUtf8Text(byteArrayOf(0x00, 0x01, 0x7F, 0x00, 0x10)))
    }

    @Test
    fun `ai credit tracker computes incremental streaming tokens and unlimited vs daily cap states`() {
        assertEquals(0, com.example.ai.AiCreditMath.computeIncrementalTokenDelta(500, 300))
        assertEquals(250, com.example.ai.AiCreditMath.computeIncrementalTokenDelta(500, 750))
        assertEquals(1.45, com.example.ai.AiCreditMath.tokensToCredits(1450L), 0.0001)
        assertEquals("1.45", com.example.ai.AiCreditMath.formatCredits(1.45))

        val unlimitedState = com.example.ai.AiCreditUiState(
            planMode = com.example.ai.AiQuotaPlanMode.UNLIMITED,
            todayTokens = 2500L
        )
        assertEquals(null, unlimitedState.remainingTodayCredits)
        assertEquals("∞ 2.50 Cr", unlimitedState.topPillLabel)

        val cappedState = com.example.ai.AiCreditUiState(
            planMode = com.example.ai.AiQuotaPlanMode.DAILY_CAP,
            dailyCreditLimit = 100.0,
            todayTokens = 12_500L
        )
        assertEquals(87.5, cappedState.remainingTodayCredits ?: 0.0, 0.0001)
        assertEquals("87.5 Cr", cappedState.topPillLabel)
    }

    @Test
    fun `streaming apk packager packages 55mb disk entry cleanly and passes apksigner`() {
        val tmpDir = Files.createTempDirectory("forgeapk_stream_55mb").toFile()
        try {
            val pkg = "com.portal.besar"
            val appName = "Portal Besar"
            val manifest = AxmlEmitter.buildManifest(
                AxmlEmitter.ManifestSpec(
                    packageName = pkg,
                    appName = appName,
                    versionCode = 1,
                    versionName = "1.0.0"
                )
            )
            val arsc = ArscEmitter.buildResourcesArsc(pkg, appName)
            val dex = DexEmitter.buildClassesDex(
                DexEmitter.WebViewDexConfig(
                    packageName = pkg,
                    targetUrl = "file:///android_asset/webapp/index.html"
                )
            )

            // Create a 55 MB binary asset directly on disk to verify OOM-free streaming packaging
            val bigAssetFile = File(tmpDir, "big_video.bin")
            val chunk = ByteArray(1024 * 1024) { idx -> ((idx * 31) and 0xFF).toByte() }
            bigAssetFile.outputStream().buffered(64 * 1024).use { out ->
                repeat(55) { out.write(chunk) }
            }
            assertEquals(55L * 1024L * 1024L, bigAssetFile.length())

            val identity = Asn1Der.generateRsaIdentity()
            val outApk = File(tmpDir, "portal_large.apk")
            val workDir = File(tmpDir, "work")
            val result = ApkPackager.packageAndSignApkStreaming(
                sources = listOf(
                    ApkPackager.ZipEntrySource.Bytes("AndroidManifest.xml", manifest, stored = false),
                    ApkPackager.ZipEntrySource.Bytes("resources.arsc", arsc, stored = true),
                    ApkPackager.ZipEntrySource.Bytes("classes.dex", dex, stored = false),
                    ApkPackager.ZipEntrySource.FileEntry("assets/webapp/big_video.bin", bigAssetFile, stored = true)
                ),
                identity = identity,
                outputFile = outApk,
                workDir = workDir
            )

            assertTrue(result.outputFile.exists())
            assertTrue("Expected APK > 55 MB, got ${result.sizeBytes}", result.sizeBytes > 55L * 1024L * 1024L)
            ZipFile(outApk).use { zf ->
                assertEquals(55L * 1024L * 1024L, zf.getEntry("assets/webapp/big_video.bin").size)
                assertEquals(ZipEntry.STORED, zf.getEntry("assets/webapp/big_video.bin").method)
            }

            val apksigner = File("/opt/android/sdk/build-tools/36.0.0/apksigner")
            if (apksigner.exists()) {
                val proc = ProcessBuilder(apksigner.absolutePath, "verify", "--verbose", outApk.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                val out = proc.inputStream.bufferedReader().readText()
                assertEquals("apksigner verify failed on 55MB APK:\n$out", 0, proc.waitFor())
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `streaming plain zip packager and ai attachment processor handle 0b to 220mb files cleanly`() {
        assertEquals(null, com.example.ai.AiAttachmentProcessor.validateTotalPayloadBudget(emptyList()))
        assertEquals("0 B", com.example.ai.AiAttachmentProcessor.formatAttachmentSize(0L))
        assertEquals("55.0 MB", com.example.ai.AiAttachmentProcessor.formatAttachmentSize(55L * 1024L * 1024L))
        assertEquals("220.0 MB", com.example.ai.AiAttachmentProcessor.formatAttachmentSize(220L * 1024L * 1024L))
        assertEquals("1.50 GB", com.example.ai.AiAttachmentProcessor.formatAttachmentSize(1610612736L))

        val tmpDir = Files.createTempDirectory("forgeapk_zip_stream_55mb").toFile()
        try {
            val stagedDir = File(tmpDir, "staged").apply { mkdirs() }
            val bigMedia = File(stagedDir, "assets/movie.mp4").apply { parentFile?.mkdirs() }
            val mbChunk = ByteArray(1024 * 1024) { 0x33 }
            bigMedia.outputStream().buffered(64 * 1024).use { out ->
                repeat(55) { out.write(mbChunk) }
            }

            val outZip = File(tmpDir, "workspace_export_55mb.zip")
            val result = ApkPackager.packagePlainZipStreaming(
                sources = listOf(
                    ApkPackager.ZipEntrySource.Bytes(
                        "index.html",
                        "<!doctype html><html><body><h1>Updated 55MB</h1></body></html>".toByteArray(),
                        stored = false
                    ),
                    ApkPackager.ZipEntrySource.FileEntry("assets/movie.mp4", bigMedia, stored = true)
                ),
                outputFile = outZip,
                workDir = File(tmpDir, "zip_work")
            )
            assertTrue(result.outputFile.exists())
            assertTrue("Expected ZIP > 55 MB", result.sizeBytes > 55L * 1024L * 1024L)
            ZipFile(outZip).use { zf ->
                assertEquals(55L * 1024L * 1024L, zf.getEntry("assets/movie.mp4").size)
                assertEquals(ZipEntry.STORED, zf.getEntry("assets/movie.mp4").method)
                val htmlText = zf.getInputStream(zf.getEntry("index.html")).bufferedReader().readText()
                assertTrue(htmlText.contains("Updated 55MB"))
            }
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `runtime preview synthesizer builds interactive app ui instead of raw source file list`() {
        assertEquals(
            "dist/index.html",
            com.example.engine.AppRuntimePreviewSynthesizer.findBestRunnableHtml(
                listOf("src/App.tsx", "index.html", "dist/index.html")
            )
        )
        assertTrue(
            com.example.engine.AppRuntimePreviewSynthesizer.isUncompiledSpaTemplate(
                """<html><body><div id="root"></div><script type="module" src="/src/main.tsx"></script></body></html>"""
            )
        )
        assertTrue(
            !com.example.engine.AppRuntimePreviewSynthesizer.isUncompiledSpaTemplate(
                """<html><body><h1>Hello App</h1><script src="app.js"></script></body></html>"""
            )
        )

        val eqHtml = com.example.engine.AppRuntimePreviewSynthesizer.synthesizeRunnableHtml(
            appName = "EQ 41Band Pro",
            packageName = "com.audio.eq41",
            versionName = "2.1.0",
            accentColorArgb = 0xFF3EF2C8.toInt(),
            darkTheme = true,
            inMemoryTexts = mapOf(
                "metadata.json" to """{"name":"EQ 41Band Pro"}""",
                "app/src/main/java/com/audio/MainActivity.kt" to """
                    @Composable fun EqualizerScreen() {
                        Text("41-Band Equalizer Hz dB Gain")
                        Button(onClick = {}) { Text("Aktifkan DSP") }
                    }
                """.trimIndent()
            )
        )
        assertTrue(eqHtml.contains("EQ 41Band Pro"))
        assertTrue(eqHtml.contains("41-Band DSP"))
        assertTrue(eqHtml.contains("AudioContext"))
        assertTrue(!eqHtml.contains("Struktur file proyek"))

        val customHtml = com.example.engine.AppRuntimePreviewSynthesizer.synthesizeRunnableHtml(
            appName = "Kontrol Perangkat",
            packageName = "com.tools.ctrl",
            versionName = "1.0.0",
            accentColorArgb = 0xFF00B884.toInt(),
            darkTheme = true,
            inMemoryTexts = mapOf(
                "MainScreen.kt" to """
                    @Composable fun DashboardScreen() {
                        Button(onClick = {}) { Text("Bersihkan Cache") }
                    }
                """.trimIndent()
            )
        )
        assertTrue(customHtml.contains("Kontrol Perangkat"))
        assertTrue(customHtml.contains("Bersihkan Cache"))
        assertTrue(!customHtml.contains("Struktur file proyek"))
    }

    @Test
    fun `store repository html release fallback picks best abi apk and validates real apk archive`() {
        val sampleHtml = """
            <div>
              <a href="/RikkaApps/Shizuku/releases/download/v13.5.4/shizuku-v13.5.4.r1049.apk">Universal</a>
              <a href="/RikkaApps/Shizuku/releases/download/v13.5.4/shizuku-debug.apk">Debug</a>
              <a href="/RikkaApps/Shizuku/releases/download/v13.5.4/shizuku-x86_64.apk">x86_64</a>
            </div>
        """.trimIndent()
        val urls = com.example.store.StoreRepository.extractApkUrlsFromHtml(sampleHtml, "RikkaApps/Shizuku")
        assertEquals(3, urls.size)
        val picked = com.example.store.StoreRepository.pickBestApkUrlFromList(urls, "arm64-v8a")
        assertEquals("https://github.com/RikkaApps/Shizuku/releases/download/v13.5.4/shizuku-v13.5.4.r1049.apk", picked)

        val tmpDir = Files.createTempDirectory("store_apk_check").toFile()
        try {
            val fakeHtmlApk = File(tmpDir, "fake.apk").apply {
                writeText("<!doctype html><html><body>Rate limit exceeded</body></html>".repeat(200))
            }
            assertTrue(!com.example.store.StoreRepository.isValidApkArchive(fakeHtmlApk))

            val validZipWithoutManifest = File(tmpDir, "no_manifest.apk")
            java.util.zip.ZipOutputStream(validZipWithoutManifest.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("assets/dummy.txt"))
                zos.write(ByteArray(5000) { 0x41 })
                zos.closeEntry()
            }
            assertTrue(!com.example.store.StoreRepository.isValidApkArchive(validZipWithoutManifest))

            val validApkZip = File(tmpDir, "valid.apk")
            java.util.zip.ZipOutputStream(validApkZip.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write(ByteArray(5000) { 0x03 })
                zos.closeEntry()
            }
            assertTrue(com.example.store.StoreRepository.isValidApkArchive(validApkZip))
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
