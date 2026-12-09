package com.example.engine

import android.content.Context
import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit

enum class BuildArtifactType(val badge: String) {
    ZIP_TO_APK("ZIP → APK"),
    ZIP_TO_GRADLE("ZIP → GRADLE"),
    WEB_TO_APK("WEB → APK"),
    WEB_TO_GRADLE_ZIP("WEB → GRADLE ZIP"),
    WEB_TO_OFFLINE_ZIP("WEB → OFFLINE ZIP"),
    AI_TO_APK("AI → APK"),
    AI_MODIFIED_ZIP("AI → ZIP")
}

data class AppBuildSpec(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val targetUrl: String,
    val iconUri: Uri?,
    val accentColorArgb: Int,
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val zoomEnabled: Boolean = true,
    val usesCleartextTraffic: Boolean = true,
    val darkTheme: Boolean = true
)

/**
 * Orchestrates all real on-device build pipelines:
 * 1. Web URL -> Signed APK
 * 2. Web URL -> Android Studio Gradle Project ZIP (with GitHub Actions APK workflow)
 * 3. Web URL -> Offline Web Archive ZIP (crawls HTML & assets via OkHttp)
 * 4. Raw ZIP (HTML Bundle / Raw APK Bundle / Gradle Project) -> Signed APK or Normalized Gradle ZIP
 */
class ForgeBuildEngine(
    private val context: Context,
    private val keystoreManager: KeystoreManager
) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val buildsDir: File
        get() = File(context.filesDir, "builds").apply { mkdirs() }

    fun buildWebToApk(
        spec: AppBuildSpec,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        val cleanPkg = sanitizePackageName(spec.packageName)
        val normalizedUrl = normalizeUrl(spec.targetUrl)
        onLog("Memulai build Web → APK untuk $normalizedUrl")
        onLog("Package: $cleanPkg (v${spec.versionName} / ${spec.versionCode})")

        val iconPng = IconRenderer.loadOrGenerateIconPng(
            context, spec.iconUri, spec.appName, spec.accentColorArgb, 192
        )
        onLog("Ikon PNG dirender (${iconPng.size} byte)")

        val manifestBytes = AxmlEmitter.buildManifest(
            AxmlEmitter.ManifestSpec(
                packageName = cleanPkg,
                appName = spec.appName,
                versionCode = spec.versionCode,
                versionName = spec.versionName,
                usesCleartextTraffic = spec.usesCleartextTraffic,
                darkTheme = spec.darkTheme
            )
        )
        val arscBytes = ArscEmitter.buildResourcesArsc(cleanPkg, spec.appName)
        val dexBytes = DexEmitter.buildClassesDex(
            DexEmitter.WebViewDexConfig(
                packageName = cleanPkg,
                targetUrl = normalizedUrl,
                javaScriptEnabled = spec.javaScriptEnabled,
                domStorageEnabled = spec.domStorageEnabled,
                zoomEnabled = spec.zoomEnabled,
                allowFileAccess = true
            )
        )
        onLog("Binary AXML (${manifestBytes.size}B), ARSC (${arscBytes.size}B), DEX (${dexBytes.size}B) selesai.")

        val entries = listOf(
            ApkPackager.ZipEntryInput("AndroidManifest.xml", manifestBytes, stored = false),
            ApkPackager.ZipEntryInput("resources.arsc", arscBytes, stored = true),
            ApkPackager.ZipEntryInput("classes.dex", dexBytes, stored = false),
            ApkPackager.ZipEntryInput("res/drawable/ic_app.png", iconPng, stored = true)
        )

        val identity = keystoreManager.getOrCreateIdentity()
        val outFile = uniqueFile("${slugify(spec.appName)}_v${spec.versionName}.apk")
        return ApkPackager.packageAndSignApk(entries, identity, outFile, onLog)
    }

    fun buildRawZipToApk(
        analyzed: AnalyzedZip,
        spec: AppBuildSpec,
        deviceProfile: DeviceProfile? = null,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        val identity = keystoreManager.getOrCreateIdentity()
        val bufSize = deviceProfile?.ioBufferBytes ?: 32768
        val workDir = File(context.cacheDir, "raw_build_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val staged = ZipAnalyzer.extractArchiveToDirectory(
                context = context,
                uri = analyzed.sourceUri,
                destDir = workDir,
                commonRootPrefix = "",
                maxEditorChars = deviceProfile?.maxEditorChars ?: 45_000,
                bufferSizeBytes = bufSize
            )
            onLog("Membaca ${staged.allRelativePaths.size} file dari ${analyzed.sourceName} via disk streaming (${analyzed.kind.labelId})")

            return when (analyzed.kind) {
                RawZipKind.RAW_APK_BUNDLE -> {
                    onLog("Mode Raw APK Bundle: menyelaraskan resources.arsc & menandatangani ulang v1+v2...")
                    val sources = staged.allRelativePaths.mapNotNull { rel ->
                        val f = File(staged.rootDir, rel)
                        if (!f.exists()) return@mapNotNull null
                        val isStored = rel == "resources.arsc" || rel.endsWith(".png", true) || rel.endsWith(".webp", true) || rel.endsWith(".so", true)
                        ApkPackager.ZipEntrySource.FileEntry(rel, f, stored = isStored)
                    }
                    val outFile = uniqueFile("${slugify(spec.appName)}_signed.apk")
                    ApkPackager.packageAndSignApkStreaming(sources, identity, outFile, workDir = context.cacheDir, onLog = onLog)
                }

                RawZipKind.HTML_WEB_BUNDLE, RawZipKind.GRADLE_ANDROID_PROJECT, RawZipKind.GENERIC_ARCHIVE -> {
                    val cleanPkg = sanitizePackageName(spec.packageName)
                    val prefix = analyzed.commonRootPrefix
                    val webSources = mutableListOf<ApkPackager.ZipEntrySource>()
                    var entryHtml = analyzed.entryHtmlPath

                    if (analyzed.kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
                        val assetPaths = staged.allRelativePaths.filter { it.contains("src/main/assets/", ignoreCase = true) }
                        if (assetPaths.isNotEmpty()) {
                            for (rawRel in assetPaths) {
                                val f = File(staged.rootDir, rawRel)
                                if (!f.exists()) continue
                                val rel = rawRel.substringAfter("src/main/assets/").trimStart('/')
                                if (rel.isNotEmpty()) {
                                    val stored = shouldStoreMedia(rel)
                                    webSources.add(ApkPackager.ZipEntrySource.FileEntry("assets/webapp/$rel", f, stored = stored))
                                }
                            }
                            entryHtml = webSources.firstOrNull { it.name.endsWith("index.html", true) }?.name?.removePrefix("assets/webapp/")
                                ?: webSources.firstOrNull { it.name.endsWith(".html", true) }?.name?.removePrefix("assets/webapp/")
                        }
                    }

                    if (webSources.isEmpty()) {
                        for (rawRel in staged.allRelativePaths) {
                            val f = File(staged.rootDir, rawRel)
                            if (!f.exists()) continue
                            val stripped = rawRel.removePrefix(prefix).trimStart('/')
                            if (stripped.isNotEmpty()) {
                                val stored = shouldStoreMedia(stripped)
                                webSources.add(ApkPackager.ZipEntrySource.FileEntry("assets/webapp/$stripped", f, stored = stored))
                            }
                        }
                    }

                    if (entryHtml != null) {
                        val relDisk = if (analyzed.kind == RawZipKind.GRADLE_ANDROID_PROJECT &&
                            staged.allRelativePaths.any { it.contains("src/main/assets/", ignoreCase = true) }
                        ) {
                            staged.allRelativePaths.firstOrNull {
                                it.contains("src/main/assets/", ignoreCase = true) &&
                                    it.substringAfter("src/main/assets/").trimStart('/').equals(entryHtml, ignoreCase = true)
                            }
                        } else {
                            staged.allRelativePaths.firstOrNull {
                                it.removePrefix(prefix).trimStart('/').equals(entryHtml, ignoreCase = true) ||
                                    it.equals(entryHtml, ignoreCase = true)
                            }
                        }
                        val diskHtml = relDisk?.let { File(staged.rootDir, it) }
                        if (diskHtml != null && diskHtml.exists() && diskHtml.length() <= 256_000L) {
                            val rawHtml = runCatching { diskHtml.readText(Charsets.UTF_8) }.getOrDefault("")
                            if (rawHtml.isNotBlank() && AppRuntimePreviewSynthesizer.isUncompiledSpaTemplate(rawHtml)) {
                                entryHtml = null
                            }
                        }
                    }

                    if (entryHtml == null) {
                        onLog("Menyusun UI aplikasi interaktif dari source code proyek...")
                        val generatedIndex = AppRuntimePreviewSynthesizer.synthesizeRunnableHtml(
                            appName = spec.appName,
                            packageName = cleanPkg,
                            versionName = spec.versionName,
                            accentColorArgb = spec.accentColorArgb,
                            darkTheme = spec.darkTheme,
                            stagedDir = staged.rootDir
                        )
                        webSources.removeAll { it.name.equals("assets/webapp/index.html", true) }
                        webSources.add(
                            ApkPackager.ZipEntrySource.Bytes(
                                "assets/webapp/index.html",
                                generatedIndex.toByteArray(Charsets.UTF_8),
                                stored = false
                            )
                        )
                        entryHtml = "index.html"
                    }

                    val targetUrl = "file:///android_asset/webapp/${entryHtml.trimStart('/')}"
                    onLog("Target aset lokal: $targetUrl (${webSources.size} aset)")

                    val iconPng = IconRenderer.loadOrGenerateIconPng(
                        context, spec.iconUri, spec.appName, spec.accentColorArgb, 192
                    )
                    val manifestBytes = AxmlEmitter.buildManifest(
                        AxmlEmitter.ManifestSpec(
                            packageName = cleanPkg,
                            appName = spec.appName,
                            versionCode = spec.versionCode,
                            versionName = spec.versionName,
                            usesCleartextTraffic = spec.usesCleartextTraffic,
                            darkTheme = spec.darkTheme
                        )
                    )
                    val arscBytes = ArscEmitter.buildResourcesArsc(cleanPkg, spec.appName)
                    val dexBytes = DexEmitter.buildClassesDex(
                        DexEmitter.WebViewDexConfig(
                            packageName = cleanPkg,
                            targetUrl = targetUrl,
                            javaScriptEnabled = spec.javaScriptEnabled,
                            domStorageEnabled = spec.domStorageEnabled,
                            zoomEnabled = spec.zoomEnabled,
                            allowFileAccess = true
                        )
                    )

                    val allSources = listOf(
                        ApkPackager.ZipEntrySource.Bytes("AndroidManifest.xml", manifestBytes, stored = false),
                        ApkPackager.ZipEntrySource.Bytes("resources.arsc", arscBytes, stored = true),
                        ApkPackager.ZipEntrySource.Bytes("classes.dex", dexBytes, stored = false),
                        ApkPackager.ZipEntrySource.Bytes("res/drawable/ic_app.png", iconPng, stored = true)
                    ) + webSources

                    val outFile = uniqueFile("${slugify(spec.appName)}_zipbuild.apk")
                    ApkPackager.packageAndSignApkStreaming(allSources, identity, outFile, workDir = context.cacheDir, onLog = onLog)
                }
            }
        } finally {
            workDir.deleteRecursively()
        }
    }

    fun exportNormalizedGradleProjectZip(
        analyzed: AnalyzedZip,
        spec: AppBuildSpec,
        deviceProfile: DeviceProfile? = null,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        onLog("Mengemas proyek Gradle dari ${analyzed.sourceName} via disk streaming...")
        val workDir = File(context.cacheDir, "gradle_exp_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val staged = ZipAnalyzer.extractArchiveToDirectory(
                context = context,
                uri = analyzed.sourceUri,
                destDir = workDir,
                commonRootPrefix = "",
                maxEditorChars = deviceProfile?.maxEditorChars ?: 45_000,
                bufferSizeBytes = deviceProfile?.ioBufferBytes ?: 32768
            )
            val prefix = analyzed.commonRootPrefix
            val outSources = mutableListOf<ApkPackager.ZipEntrySource>()
            var hasGithubWorkflow = false

            for (rawRel in staged.allRelativePaths) {
                val f = File(staged.rootDir, rawRel)
                if (!f.exists()) continue
                val rel = rawRel.removePrefix(prefix).trimStart('/')
                if (rel.isEmpty()) continue
                if (rel.startsWith(".github/workflows/")) hasGithubWorkflow = true

                val source = when {
                    rel.endsWith("app/build.gradle.kts") || rel.endsWith("app/build.gradle") -> {
                        val text = f.readText(Charsets.UTF_8)
                        val patched = text
                            .replace(Regex("""applicationId\s*=?\s*["'][^"']+["']"""), """applicationId = "${sanitizePackageName(spec.packageName)}"""")
                            .replace(Regex("""versionName\s*=?\s*["'][^"']+["']"""), """versionName = "${spec.versionName}"""")
                            .replace(Regex("""versionCode\s*=?\s*\d+"""), """versionCode = ${spec.versionCode}""")
                        ApkPackager.ZipEntrySource.Bytes(rel, patched.toByteArray(Charsets.UTF_8), stored = false)
                    }
                    rel.endsWith("res/values/strings.xml") -> {
                        val text = f.readText(Charsets.UTF_8)
                        val patched = text.replace(
                            Regex("""<string\s+name=["']app_name["'][^>]*>[^<]*</string>"""),
                            """<string name="app_name">${escapeXml(spec.appName)}</string>"""
                        )
                        ApkPackager.ZipEntrySource.Bytes(rel, patched.toByteArray(Charsets.UTF_8), stored = false)
                    }
                    else -> ApkPackager.ZipEntrySource.FileEntry(rel, f, stored = false)
                }
                outSources.add(source)
            }

            if (!hasGithubWorkflow) {
                onLog("Menambahkan GitHub Actions workflow (.github/workflows/build-apk.yml)...")
                outSources.add(
                    ApkPackager.ZipEntrySource.Bytes(
                        ".github/workflows/build-apk.yml",
                        githubActionsWorkflowYaml().toByteArray(Charsets.UTF_8)
                    )
                )
            }

            val outFile = uniqueFile("${slugify(spec.appName)}_gradle_project.zip")
            val res = ApkPackager.packagePlainZipStreaming(outSources, outFile, workDir = context.cacheDir)
            onLog("Proyek Gradle ZIP selesai (${res.entryCount} file, ${res.sizeBytes} byte).")
            return res
        } finally {
            workDir.deleteRecursively()
        }
    }

    fun buildWebToGradleZip(
        spec: AppBuildSpec,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        val cleanPkg = sanitizePackageName(spec.packageName)
        val pkgPath = cleanPkg.replace('.', '/')
        val url = normalizeUrl(spec.targetUrl)
        val slug = slugify(spec.appName)

        onLog("Membuat proyek Android Studio Gradle untuk $url...")
        val baseIcon = IconRenderer.loadOrGenerateIconPng(
            context, spec.iconUri, spec.appName, spec.accentColorArgb, 192
        )

        val entries = mutableListOf<ApkPackager.ZipEntryInput>()
        fun addText(path: String, content: String) {
            entries.add(ApkPackager.ZipEntryInput(path, content.toByteArray(Charsets.UTF_8)))
        }

        addText("settings.gradle.kts", """
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories {
                    google()
                    mavenCentral()
                }
            }
            rootProject.name = "${escapeKotlin(spec.appName)}"
            include(":app")
        """.trimIndent())

        addText("build.gradle.kts", """
            plugins {
                id("com.android.application") version "8.7.3" apply false
                id("org.jetbrains.kotlin.android") version "2.0.21" apply false
            }
        """.trimIndent())

        addText("gradle.properties", """
            org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
            android.useAndroidX=true
            kotlin.code.style=official
            android.nonTransitiveRClass=true
        """.trimIndent())

        addText("gradle/wrapper/gradle-wrapper.properties", """
            distributionBase=GRADLE_USER_HOME
            distributionPath=wrapper/dists
            distributionUrl=https\://services.gradle.org/distributions/gradle-8.10.2-bin.zip
            networkTimeout=10000
            validateDistributionUrl=true
            zipStoreBase=GRADLE_USER_HOME
            zipStorePath=wrapper/dists
        """.trimIndent())

        addText("app/build.gradle.kts", """
            plugins {
                id("com.android.application")
                id("org.jetbrains.kotlin.android")
            }

            android {
                namespace = "$cleanPkg"
                compileSdk = 35

                defaultConfig {
                    applicationId = "$cleanPkg"
                    minSdk = 24
                    targetSdk = 35
                    versionCode = ${spec.versionCode}
                    versionName = "${escapeKotlin(spec.versionName)}"
                }

                buildTypes {
                    release {
                        isMinifyEnabled = false
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro"
                        )
                    }
                }
                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
                kotlinOptions {
                    jvmTarget = "17"
                }
            }

            dependencies {
                implementation("androidx.core:core-ktx:1.15.0")
                implementation("androidx.appcompat:appcompat:1.7.0")
            }
        """.trimIndent())

        addText("app/proguard-rules.pro", "# Keep WebView JS interfaces if added\n")

        addText("app/src/main/AndroidManifest.xml", """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="android.permission.INTERNET" />
                <application
                    android:allowBackup="true"
                    android:icon="@mipmap/ic_launcher"
                    android:label="@string/app_name"
                    android:roundIcon="@mipmap/ic_launcher"
                    android:supportsRtl="true"
                    android:usesCleartextTraffic="${spec.usesCleartextTraffic}"
                    android:theme="@style/Theme.AppCompat.DayNight.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true"
                        android:configChanges="orientation|screenSize|keyboardHidden">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent())

        addText("app/src/main/res/values/strings.xml", """
            <resources>
                <string name="app_name">${escapeXml(spec.appName)}</string>
            </resources>
        """.trimIndent())

        addText("app/src/main/java/$pkgPath/MainActivity.kt", """
            package $cleanPkg

            import android.annotation.SuppressLint
            import android.os.Bundle
            import android.webkit.WebResourceRequest
            import android.webkit.WebView
            import android.webkit.WebViewClient
            import androidx.activity.OnBackPressedCallback
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
                private lateinit var webView: WebView

                @SuppressLint("SetJavaScriptEnabled")
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    webView = WebView(this).apply {
                        settings.javaScriptEnabled = ${spec.javaScriptEnabled}
                        settings.domStorageEnabled = ${spec.domStorageEnabled}
                        settings.builtInZoomControls = ${spec.zoomEnabled}
                        settings.displayZoomControls = false
                        settings.allowFileAccess = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean = false
                        }
                        loadUrl("${escapeKotlin(url)}")
                    }
                    setContentView(webView)

                    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                        override fun handleOnBackPressed() {
                            if (webView.canGoBack()) {
                                webView.goBack()
                            } else {
                                isEnabled = false
                                onBackPressedDispatcher.onBackPressed()
                            }
                        }
                    })
                }
            }
        """.trimIndent())

        val densities = listOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192)
        for ((density, px) in densities) {
            val resized = IconRenderer.resizePng(baseIcon, px)
            entries.add(ApkPackager.ZipEntryInput("app/src/main/res/mipmap-$density/ic_launcher.png", resized, stored = true))
        }

        addText(".github/workflows/build-apk.yml", githubActionsWorkflowYaml())
        addText("README.md", """
            # ${spec.appName}
            Proyek Android WebView dibuat oleh ForgeAPK Studio.
            - Target URL: $url
            - Package ID: $cleanPkg
            - Versi: ${spec.versionName} (${spec.versionCode})

            Buka folder ini di Android Studio atau push ke GitHub untuk build APK otomatis via GitHub Actions.
        """.trimIndent())

        val outFile = uniqueFile("${slug}_android_project.zip")
        val res = ApkPackager.packagePlainZip(entries, outFile)
        onLog("Proyek Android Studio ZIP dibuat (${res.entryCount} file, ${res.sizeBytes} byte).")
        return res
    }

    fun buildWebToOfflineZip(
        spec: AppBuildSpec,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        val url = normalizeUrl(spec.targetUrl)
        onLog("Mengunduh halaman utama: $url ...")
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .build()

        val htmlBytes: ByteArray
        val finalUrl: String
        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gagal mengunduh halaman (HTTP ${resp.code})")
            }
            finalUrl = resp.request.url.toString()
            htmlBytes = resp.body?.bytes() ?: throw IllegalStateException("Respons halaman kosong.")
        }

        var htmlText = htmlBytes.toString(Charsets.UTF_8)
        onLog("Halaman diunduh (${htmlBytes.size} byte). Memindai aset CSS/JS/Gambar...")

        val baseUri = URI(finalUrl)
        val entries = mutableListOf<ApkPackager.ZipEntryInput>()
        val downloadedMap = LinkedHashMap<String, String>()

        val assetRegex = Regex("""(?:src|href)=["']([^"'#]+\.(?:css|js|png|jpg|jpeg|webp|svg|ico)(?:\?[^"']*)?)["']""", RegexOption.IGNORE_CASE)
        val matches = assetRegex.findAll(htmlText).map { it.groupValues[1] }.distinct().take(24).toList()

        for ((idx, rawRef) in matches.withIndex()) {
            val resolved = runCatching { baseUri.resolve(rawRef).toString() }.getOrNull() ?: continue
            if (!resolved.startsWith("http")) continue
            runCatching {
                val assetReq = Request.Builder().url(resolved).build()
                httpClient.newCall(assetReq).execute().use { r ->
                    if (r.isSuccessful) {
                        val bytes = r.body?.bytes()
                        if (bytes != null && bytes.size <= 512 * 1024) {
                            val cleanExt = resolved.substringBefore('?').substringAfterLast('.', "bin").take(5)
                            val localName = "assets/res_$idx.$cleanExt"
                            entries.add(ApkPackager.ZipEntryInput(localName, bytes))
                            downloadedMap[rawRef] = localName
                        }
                    }
                }
            }
        }

        for ((orig, local) in downloadedMap) {
            htmlText = htmlText.replace("\"$orig\"", "\"$local\"").replace("'$orig'", "'$local'")
        }
        onLog("${downloadedMap.size} aset lokal dibundel ke folder assets/.")

        entries.add(0, ApkPackager.ZipEntryInput("index.html", htmlText.toByteArray(Charsets.UTF_8)))
        val manifestJson = """
            {
              "name": "${escapeKotlin(spec.appName)}",
              "short_name": "${escapeKotlin(spec.appName.take(12))}",
              "start_url": "index.html",
              "display": "standalone",
              "source_url": "${escapeKotlin(finalUrl)}"
            }
        """.trimIndent()
        entries.add(ApkPackager.ZipEntryInput("manifest.json", manifestJson.toByteArray(Charsets.UTF_8)))

        val outFile = uniqueFile("${slugify(spec.appName)}_offline_web.zip")
        val res = ApkPackager.packagePlainZip(entries, outFile)
        onLog("Arsip Web Offline ZIP selesai (${res.entryCount} file, ${res.sizeBytes} byte).")
        return res
    }

    fun createSampleStarterWebZip(): ApkPackager.BuildResult {
        val html = """
            <!DOCTYPE html>
            <html lang="id">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>Starter Web App</title>
              <link rel="stylesheet" href="style.css">
            </head>
            <body>
              <main class="card">
                <span class="badge">HTML5 BUNDLE</span>
                <h1>Aplikasi Web Lokal</h1>
                <p>Dibangun dari file ZIP mentah menggunakan ForgeAPK Studio.</p>
                <button id="pingBtn">Uji Interaksi JS</button>
                <p id="status"></p>
              </main>
              <script src="app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val css = """
            body { margin: 0; font-family: system-ui, sans-serif; background: #0d1117; color: #e6edf3; display: grid; place-items: center; min-height: 100vh; padding: 20px; }
            .card { background: #161b22; border: 1px solid #30363d; border-radius: 18px; padding: 24px; max-width: 360px; text-align: center; }
            .badge { background: #00e5a322; color: #00e5a3; padding: 4px 10px; border-radius: 999px; font-size: 12px; font-weight: 700; }
            button { background: #00e5a3; color: #06281e; border: none; padding: 12px 18px; border-radius: 12px; font-weight: 700; cursor: pointer; margin-top: 12px; }
        """.trimIndent()
        val js = """
            document.getElementById('pingBtn').addEventListener('click', () => {
              document.getElementById('status').textContent = 'JavaScript aktif pada ' + new Date().toLocaleTimeString();
            });
        """.trimIndent()

        val entries = listOf(
            ApkPackager.ZipEntryInput("index.html", html.toByteArray(Charsets.UTF_8)),
            ApkPackager.ZipEntryInput("style.css", css.toByteArray(Charsets.UTF_8)),
            ApkPackager.ZipEntryInput("app.js", js.toByteArray(Charsets.UTF_8))
        )
        val outFile = uniqueFile("starter_web_bundle.zip")
        return ApkPackager.packagePlainZip(entries, outFile)
    }


    private fun githubActionsWorkflowYaml(): String = """
        name: Build Android APK
        on:
          workflow_dispatch:
          push:
            branches: [ main, master ]
        jobs:
          build:
            runs-on: ubuntu-latest
            steps:
              - uses: actions/checkout@v4
              - uses: actions/setup-java@v4
                with:
                  distribution: 'temurin'
                  java-version: '17'
              - name: Setup Gradle
                uses: gradle/actions/setup-gradle@v4
              - name: Build Debug APK
                run: gradle assembleDebug
              - name: Upload APK
                uses: actions/upload-artifact@v4
                with:
                  name: app-debug
                  path: app/build/outputs/apk/debug/*.apk
    """.trimIndent()

    fun buildWorkspaceToApk(
        workspaceEntries: Map<String, ByteArray>,
        spec: AppBuildSpec,
        stagedDir: File? = null,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        val identity = keystoreManager.getOrCreateIdentity()
        val cleanPkg = sanitizePackageName(spec.packageName)

        val mergedSources = collectMergedWorkspaceSources(workspaceEntries, stagedDir)

        // Check if raw APK bundle
        val manifestHead = workspaceEntries["AndroidManifest.xml"]?.take(4)?.toByteArray()
            ?: stagedDir?.let { dir ->
                val f = File(dir, "AndroidManifest.xml")
                if (f.exists() && f.length() >= 4L) f.inputStream().use { ByteArray(4).also { b -> it.read(b) } } else null
            }
        val hasBinaryManifest = manifestHead != null &&
            manifestHead.size >= 4 &&
            manifestHead[0] == 0x03.toByte() &&
            manifestHead[1] == 0x00.toByte() &&
            manifestHead[2] == 0x08.toByte()
        val hasDex = mergedSources.containsKey("classes.dex") ||
            mergedSources.keys.any { it.equals("classes.dex", true) }

        if (hasBinaryManifest && hasDex) {
            onLog("Workspace berisi Raw APK Bundle; menyelaraskan & menandatangani ulang v1+v2 (${mergedSources.size} entri)...")
            val sources = mergedSources.values.map { src ->
                val isStored = src.name == "resources.arsc" || src.name.endsWith(".png", true) || src.name.endsWith(".webp", true) || src.name.endsWith(".so", true)
                when (src) {
                    is ApkPackager.ZipEntrySource.Bytes -> src.copy(stored = isStored)
                    is ApkPackager.ZipEntrySource.FileEntry -> src.copy(stored = isStored)
                }
            }
            val outFile = uniqueFile("${slugify(spec.appName)}_ai_signed.apk")
            return ApkPackager.packageAndSignApkStreaming(sources, identity, outFile, workDir = context.cacheDir, onLog = onLog)
        }

        // Collect web assets (either root/relative or under src/main/assets/)
        val webSources = mutableListOf<ApkPackager.ZipEntrySource>()
        val assetsPrefix = "src/main/assets/"
        val hasSrcAssets = mergedSources.keys.any { it.contains(assetsPrefix, ignoreCase = true) }

        if (hasSrcAssets) {
            for ((path, src) in mergedSources) {
                if (path.contains(assetsPrefix, ignoreCase = true)) {
                    val rel = path.substringAfter(assetsPrefix).trimStart('/')
                    if (rel.isNotEmpty()) {
                        val stored = shouldStoreMedia(rel)
                        val mapped = when (src) {
                            is ApkPackager.ZipEntrySource.Bytes -> src.copy(name = "assets/webapp/$rel", stored = stored)
                            is ApkPackager.ZipEntrySource.FileEntry -> src.copy(name = "assets/webapp/$rel", stored = stored)
                        }
                        webSources.add(mapped)
                    }
                }
            }
        } else {
            for ((path, src) in mergedSources) {
                val rel = path.trimStart('/')
                if (rel.isNotEmpty()) {
                    val stored = shouldStoreMedia(rel)
                    val mapped = when (src) {
                        is ApkPackager.ZipEntrySource.Bytes -> src.copy(name = "assets/webapp/$rel", stored = stored)
                        is ApkPackager.ZipEntrySource.FileEntry -> src.copy(name = "assets/webapp/$rel", stored = stored)
                    }
                    webSources.add(mapped)
                }
            }
        }

        var entryHtml = AppRuntimePreviewSynthesizer.findBestRunnableHtml(
            webSources.map { it.name.removePrefix("assets/webapp/") }
        )
        if (entryHtml != null) {
            val matchingSource = webSources.firstOrNull {
                it.name.removePrefix("assets/webapp/").equals(entryHtml, ignoreCase = true)
            }
            val htmlText = when (matchingSource) {
                is ApkPackager.ZipEntrySource.Bytes ->
                    matchingSource.data.take(64_000).toByteArray().toString(Charsets.UTF_8)
                is ApkPackager.ZipEntrySource.FileEntry ->
                    if (matchingSource.file.exists() && matchingSource.file.length() <= 256_000L) {
                        runCatching { matchingSource.file.readText(Charsets.UTF_8) }.getOrDefault("")
                    } else ""
                null -> ""
            }
            if (htmlText.isNotBlank() && AppRuntimePreviewSynthesizer.isUncompiledSpaTemplate(htmlText)) {
                entryHtml = null
            }
        }

        if (entryHtml == null) {
            onLog("Menyusun UI aplikasi interaktif dari workspace...")
            val textSamples = LinkedHashMap<String, String>()
            val sampleExts = setOf("kt", "java", "xml", "json", "tsx", "jsx", "ts", "js", "dart", "css", "py")
            for ((path, src) in mergedSources) {
                if (textSamples.size >= 50) break
                val ext = path.substringAfterLast('.', "").lowercase()
                if (ext !in sampleExts) continue
                if (src is ApkPackager.ZipEntrySource.Bytes && src.data.size <= 80_000) {
                    textSamples[path] = src.data.toString(Charsets.UTF_8)
                }
            }
            val generatedIndex = AppRuntimePreviewSynthesizer.synthesizeRunnableHtml(
                appName = spec.appName,
                packageName = cleanPkg,
                versionName = spec.versionName,
                accentColorArgb = spec.accentColorArgb,
                darkTheme = spec.darkTheme,
                inMemoryTexts = textSamples,
                stagedDir = stagedDir
            )
            webSources.removeAll { it.name.equals("assets/webapp/index.html", true) }
            webSources.add(
                ApkPackager.ZipEntrySource.Bytes(
                    "assets/webapp/index.html",
                    generatedIndex.toByteArray(Charsets.UTF_8),
                    stored = false
                )
            )
            entryHtml = "index.html"
        }

        val targetUrl = "file:///android_asset/webapp/${entryHtml.trimStart('/')}"
        onLog("Mengemas ${webSources.size} file AI/workspace via streaming ($targetUrl)...")

        val iconPng = IconRenderer.loadOrGenerateIconPng(
            context, spec.iconUri, spec.appName, spec.accentColorArgb, 192
        )
        val manifestBytes = AxmlEmitter.buildManifest(
            AxmlEmitter.ManifestSpec(
                packageName = cleanPkg,
                appName = spec.appName,
                versionCode = spec.versionCode,
                versionName = spec.versionName,
                usesCleartextTraffic = spec.usesCleartextTraffic,
                darkTheme = spec.darkTheme
            )
        )
        val arscBytes = ArscEmitter.buildResourcesArsc(cleanPkg, spec.appName)
        val dexBytes = DexEmitter.buildClassesDex(
            DexEmitter.WebViewDexConfig(
                packageName = cleanPkg,
                targetUrl = targetUrl,
                javaScriptEnabled = spec.javaScriptEnabled,
                domStorageEnabled = spec.domStorageEnabled,
                zoomEnabled = spec.zoomEnabled,
                allowFileAccess = true
            )
        )

        val allSources = listOf(
            ApkPackager.ZipEntrySource.Bytes("AndroidManifest.xml", manifestBytes, stored = false),
            ApkPackager.ZipEntrySource.Bytes("resources.arsc", arscBytes, stored = true),
            ApkPackager.ZipEntrySource.Bytes("classes.dex", dexBytes, stored = false),
            ApkPackager.ZipEntrySource.Bytes("res/drawable/ic_app.png", iconPng, stored = true)
        ) + webSources

        val outFile = uniqueFile("${slugify(spec.appName)}_ai_build.apk")
        return ApkPackager.packageAndSignApkStreaming(allSources, identity, outFile, workDir = context.cacheDir, onLog = onLog)
    }

    fun exportWorkspaceToZip(
        workspaceEntries: Map<String, ByteArray>,
        appName: String,
        stagedDir: File? = null,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        val merged = collectMergedWorkspaceSources(workspaceEntries, stagedDir)
        onLog("Mengemas ${merged.size} file hasil workspace ke ZIP via streaming...")
        val sources = merged.entries.sortedBy { it.key }.map { (path, src) ->
            val clean = path.trimStart('/')
            when (src) {
                is ApkPackager.ZipEntrySource.Bytes -> src.copy(name = clean, stored = false)
                is ApkPackager.ZipEntrySource.FileEntry -> src.copy(name = clean, stored = false)
            }
        }
        val outFile = uniqueFile("${slugify(appName)}_ai_modified.zip")
        val res = ApkPackager.packagePlainZipStreaming(sources, outFile, workDir = context.cacheDir)
        onLog("ZIP hasil workspace siap (${res.sizeBytes} byte).")
        return res
    }

    private fun collectMergedWorkspaceSources(
        workspaceEntries: Map<String, ByteArray>,
        stagedDir: File?
    ): LinkedHashMap<String, ApkPackager.ZipEntrySource> {
        val merged = LinkedHashMap<String, ApkPackager.ZipEntrySource>()
        if (stagedDir != null && stagedDir.exists() && stagedDir.isDirectory) {
            val rootPath = stagedDir.canonicalFile.path
            stagedDir.walkTopDown().forEach { file ->
                if (file.isFile) {
                    val rel = file.canonicalFile.path
                        .removePrefix(rootPath)
                        .trimStart(File.separatorChar)
                        .replace(File.separatorChar, '/')
                    if (rel.isNotEmpty()) {
                        merged[rel] = ApkPackager.ZipEntrySource.FileEntry(rel, file, stored = false)
                    }
                }
            }
        }
        for ((rawPath, bytes) in workspaceEntries) {
            val rel = rawPath.trimStart('/')
            if (rel.isNotEmpty()) {
                merged[rel] = ApkPackager.ZipEntrySource.Bytes(rel, bytes, stored = false)
            }
        }
        return merged
    }

    private fun shouldStoreMedia(path: String): Boolean {
        val lower = path.lowercase()
        return lower == "resources.arsc" ||
            lower.endsWith(".png") ||
            lower.endsWith(".webp") ||
            lower.endsWith(".jpg") ||
            lower.endsWith(".jpeg") ||
            lower.endsWith(".mp4") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".mp3") ||
            lower.endsWith(".ogg") ||
            lower.endsWith(".so")
    }

    fun sanitizePackageName(raw: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .split('.')
            .filter { it.isNotBlank() }
            .map { seg -> if (seg.first().isDigit()) "a$seg" else seg }
        return when {
            cleaned.size >= 2 -> cleaned.joinToString(".")
            cleaned.size == 1 -> "com.forge.${cleaned[0]}"
            else -> "com.forge.webapp"
        }
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun slugify(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "app" }.take(24)

    private fun uniqueFile(baseName: String): File {
        val dot = baseName.lastIndexOf('.')
        val stem = if (dot > 0) baseName.substring(0, dot) else baseName
        val ext = if (dot > 0) baseName.substring(dot) else ""
        return File(buildsDir, "${stem}_${System.currentTimeMillis() % 100000}$ext")
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun escapeKotlin(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\$", "\\$")
}
