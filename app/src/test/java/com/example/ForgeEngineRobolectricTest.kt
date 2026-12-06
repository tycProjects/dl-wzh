package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.engine.AppBuildSpec
import com.example.engine.ForgeBuildEngine
import com.example.engine.KeystoreManager
import com.example.engine.RawZipKind
import com.example.engine.ZipAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ForgeEngineRobolectricTest {

    @Test
    fun `web to apk generates valid signed apk structure`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = ForgeBuildEngine(context, KeystoreManager(context))
        val spec = AppBuildSpec(
            appName = "Portal Berita",
            packageName = "com.portal.berita",
            versionName = "1.2.0",
            versionCode = 12,
            targetUrl = "https://example.org",
            iconUri = null,
            accentColorArgb = 0xFF00B884.toInt()
        )

        val result = engine.buildWebToApk(spec) {}
        assertTrue(result.outputFile.exists())
        assertTrue(result.sizeBytes > 1000)

        ZipFile(result.outputFile).use { zf ->
            assertNotNull(zf.getEntry("AndroidManifest.xml"))
            val arsc = zf.getEntry("resources.arsc")
            assertNotNull(arsc)
            assertEquals(ZipEntry.STORED, arsc!!.method)
            val dex = zf.getEntry("classes.dex")
            assertNotNull(dex)
            val dexBytes = zf.getInputStream(dex).readBytes()
            assertEquals("dex\n035\u0000", String(dexBytes, 0, 8, Charsets.US_ASCII))
            assertNotNull(zf.getEntry("res/drawable/ic_app.png"))
            assertNotNull(zf.getEntry("META-INF/MANIFEST.MF"))
            assertNotNull(zf.getEntry("META-INF/CERT.SF"))
            assertNotNull(zf.getEntry("META-INF/CERT.RSA"))
        }

        // Verify with Android SDK tools if present in test environment
        val apksigner = File("/opt/android/sdk/build-tools/36.0.0/apksigner")
        if (apksigner.exists()) {
            val proc = ProcessBuilder(apksigner.absolutePath, "verify", "--verbose", result.outputFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            assertEquals("apksigner verify failed:\n$out", 0, code)
        }
        val dexdump = File("/opt/android/sdk/build-tools/36.0.0/dexdump")
        if (dexdump.exists()) {
            val dexOutFile = File(context.cacheDir, "test_classes.dex")
            ZipFile(result.outputFile).use { zf ->
                dexOutFile.writeBytes(zf.getInputStream(zf.getEntry("classes.dex")).readBytes())
            }
            val proc = ProcessBuilder(dexdump.absolutePath, "-f", "-d", dexOutFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            assertEquals("dexdump failed:\n$out", 0, code)
        }
        val aapt2 = File("/opt/android/sdk/build-tools/36.0.0/aapt2")
        if (aapt2.exists()) {
            val proc = ProcessBuilder(aapt2.absolutePath, "dump", "badging", result.outputFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            assertEquals("aapt2 dump badging failed:\n$out", 0, code)
            assertTrue("Missing package name in badging:\n$out", out.contains("com.portal.berita"))
            assertTrue("Missing app label in badging:\n$out", out.contains("Portal Berita"))
        }
    }

    @Test
    fun `raw starter web zip analyzes and builds signed apk`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = ForgeBuildEngine(context, KeystoreManager(context))

        val starter = engine.createSampleStarterWebZip()
        val analyzed = ZipAnalyzer.analyze(context, Uri.fromFile(starter.outputFile))
        assertEquals(RawZipKind.HTML_WEB_BUNDLE, analyzed.kind)
        assertEquals("index.html", analyzed.entryHtmlPath)

        val spec = AppBuildSpec(
            appName = "Starter App",
            packageName = "com.forge.starter",
            versionName = "1.0.0",
            versionCode = 1,
            targetUrl = "",
            iconUri = null,
            accentColorArgb = 0xFF2563EB.toInt()
        )
        val built = engine.buildRawZipToApk(analyzed, spec) {}
        assertTrue(built.outputFile.exists())
        ZipFile(built.outputFile).use { zf ->
            assertNotNull(zf.getEntry("assets/webapp/index.html"))
            assertNotNull(zf.getEntry("assets/webapp/style.css"))
            assertNotNull(zf.getEntry("assets/webapp/app.js"))
        }
    }

    @Test
    fun `web to gradle project zip contains complete buildable structure`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = ForgeBuildEngine(context, KeystoreManager(context))
        val spec = AppBuildSpec(
            appName = "Toko Online",
            packageName = "com.toko.online",
            versionName = "2.0.1",
            versionCode = 20,
            targetUrl = "https://example.com",
            iconUri = null,
            accentColorArgb = 0xFFD97706.toInt()
        )

        val zipRes = engine.buildWebToGradleZip(spec) {}
        assertTrue(zipRes.outputFile.exists())
        ZipFile(zipRes.outputFile).use { zf ->
            assertNotNull(zf.getEntry("settings.gradle.kts"))
            assertNotNull(zf.getEntry("build.gradle.kts"))
            assertNotNull(zf.getEntry("app/build.gradle.kts"))
            assertNotNull(zf.getEntry("app/src/main/AndroidManifest.xml"))
            assertNotNull(zf.getEntry("app/src/main/java/com/toko/online/MainActivity.kt"))
            assertNotNull(zf.getEntry("app/src/main/res/mipmap-xxxhdpi/ic_launcher.png"))
            assertNotNull(zf.getEntry(".github/workflows/build-apk.yml"))
        }
    }
}
