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
        val rawEntries = if (deviceProfile != null) {
            ZipAnalyzer.readAllZipEntries(
                context = context,
                uri = analyzed.sourceUri,
                maxSingleEntryBytes = deviceProfile.maxSingleEntryBytes,
                maxTotalBytes = deviceProfile.maxZipTotalBytes,
                bufferSizeBytes = deviceProfile.ioBufferBytes
            )
        } else {
            ZipAnalyzer.readAllZipEntries(context, analyzed.sourceUri)
        }
        onLog("Membaca ${rawEntries.size} file dari ${analyzed.sourceName} (${analyzed.kind.labelId})")

        return when (analyzed.kind) {
            RawZipKind.RAW_APK_BUNDLE -> {
                onLog("Mode Raw APK Bundle: menyelaraskan resources.arsc & menandatangani ulang v1+v2...")
                val normalizedEntries = rawEntries.map { e ->
                    val isStored = e.name == "resources.arsc" || e.name.endsWith(".png", true) || e.name.endsWith(".so", true)
                    e.copy(stored = isStored)
                }
                val outFile = uniqueFile("${slugify(spec.appName)}_signed.apk")
                ApkPackager.packageAndSignApk(normalizedEntries, identity, outFile, onLog)
            }

            RawZipKind.HTML_WEB_BUNDLE, RawZipKind.GRADLE_ANDROID_PROJECT, RawZipKind.GENERIC_ARCHIVE -> {
                val cleanPkg = sanitizePackageName(spec.packageName)
                val prefix = analyzed.commonRootPrefix
                val webEntries = mutableListOf<ApkPackager.ZipEntryInput>()
                var entryHtml = analyzed.entryHtmlPath

                if (analyzed.kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
                    // Extract web assets from src/main/assets if present
                    val assetEntries = rawEntries.filter { it.name.contains("src/main/assets/", ignoreCase = true) }
                    if (assetEntries.isNotEmpty()) {
                        for (e in assetEntries) {
                            val rel = e.name.substringAfter("src/main/assets/").trimStart('/')
                            if (rel.isNotEmpty()) {
                                webEntries.add(ApkPackager.ZipEntryInput("assets/webapp/$rel", e.data, stored = false))
                            }
                        }
                        entryHtml = webEntries.firstOrNull { it.name.endsWith("index.html", true) }?.name?.removePrefix("assets/webapp/")
                            ?: webEntries.firstOrNull { it.name.endsWith(".html", true) }?.name?.removePrefix("assets/webapp/")
                    }
                }

                if (webEntries.isEmpty()) {
                    for (e in rawEntries) {
                        val stripped = e.name.removePrefix(prefix).trimStart('/')
                        if (stripped.isNotEmpty()) {
                            webEntries.add(ApkPackager.ZipEntryInput("assets/webapp/$stripped", e.data, stored = false))
                        }
                    }
                }

                if (entryHtml == null) {
                    onLog("Tidak ditemukan index.html; membuat halaman indeks arsip otomatis...")
                    val generatedIndex = buildArchiveIndexHtml(spec.appName, webEntries.map { it.name.removePrefix("assets/webapp/") })
                    webEntries.add(ApkPackager.ZipEntryInput("assets/webapp/index.html", generatedIndex.toByteArray(Charsets.UTF_8), stored = false))
                    entryHtml = "index.html"
                }

                val targetUrl = "file:///android_asset/webapp/${entryHtml.trimStart('/')}"
                onLog("Target aset lokal: $targetUrl (${webEntries.size} aset)")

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

                val allEntries = listOf(
                    ApkPackager.ZipEntryInput("AndroidManifest.xml", manifestBytes, stored = false),
                    ApkPackager.ZipEntryInput("resources.arsc", arscBytes, stored = true),
                    ApkPackager.ZipEntryInput("classes.dex", dexBytes, stored = false),
                    ApkPackager.ZipEntryInput("res/drawable/ic_app.png", iconPng, stored = true)
                ) + webEntries

                val outFile = uniqueFile("${slugify(spec.appName)}_zipbuild.apk")
                ApkPackager.packageAndSignApk(allEntries, identity, outFile, onLog)
            }
        }
    }

    fun exportNormalizedGradleProjectZip(
        analyzed: AnalyzedZip,
        spec: AppBuildSpec,
        deviceProfile: DeviceProfile? = null,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        onLog("Mengemas proyek Gradle dari ${analyzed.sourceName}...")
        val rawEntries = if (deviceProfile != null) {
            ZipAnalyzer.readAllZipEntries(
                context = context,
                uri = analyzed.sourceUri,
                maxSingleEntryBytes = deviceProfile.maxSingleEntryBytes,
                maxTotalBytes = deviceProfile.maxZipTotalBytes,
                bufferSizeBytes = deviceProfile.ioBufferBytes
            )
        } else {
            ZipAnalyzer.readAllZipEntries(context, analyzed.sourceUri)
        }
        val prefix = analyzed.commonRootPrefix
        val outEntries = mutableListOf<ApkPackager.ZipEntryInput>()
        var hasGithubWorkflow = false

        for (e in rawEntries) {
            val rel = e.name.removePrefix(prefix).trimStart('/')
            if (rel.isEmpty()) continue
            if (rel.startsWith(".github/workflows/")) hasGithubWorkflow = true

            val updatedData = when {
                rel.endsWith("app/build.gradle.kts") || rel.endsWith("app/build.gradle") -> {
                    val text = e.data.toString(Charsets.UTF_8)
                    val patched = text
                        .replace(Regex("""applicationId\s*=?\s*["'][^"']+["']"""), """applicationId = "${sanitizePackageName(spec.packageName)}"""")
                        .replace(Regex("""versionName\s*=?\s*["'][^"']+["']"""), """versionName = "${spec.versionName}"""")
                        .replace(Regex("""versionCode\s*=?\s*\d+"""), """versionCode = ${spec.versionCode}""")
                    patched.toByteArray(Charsets.UTF_8)
                }
                rel.endsWith("res/values/strings.xml") -> {
                    val text = e.data.toString(Charsets.UTF_8)
                    text.replace(
                        Regex("""<string\s+name=["']app_name["'][^>]*>[^<]*</string>"""),
                        """<string name="app_name">${escapeXml(spec.appName)}</string>"""
                    ).toByteArray(Charsets.UTF_8)
                }
                else -> e.data
            }
            outEntries.add(ApkPackager.ZipEntryInput(rel, updatedData, stored = false))
        }

        if (!hasGithubWorkflow) {
            onLog("Menambahkan GitHub Actions workflow (.github/workflows/build-apk.yml)...")
            outEntries.add(
                ApkPackager.ZipEntryInput(
                    ".github/workflows/build-apk.yml",
                    githubActionsWorkflowYaml().toByteArray(Charsets.UTF_8)
                )
            )
        }

        val outFile = uniqueFile("${slugify(spec.appName)}_gradle_project.zip")
        val res = ApkPackager.packagePlainZip(outEntries, outFile)
        onLog("Proyek Gradle ZIP selesai (${res.entryCount} file, ${res.sizeBytes} byte).")
        return res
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

    private fun buildArchiveIndexHtml(title: String, files: List<String>): String {
        val items = files.take(200).joinToString("\n") {
            "<li><a href=\"$it\">$it</a></li>"
        }
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>${escapeXml(title)}</title>
              <style>
                body { font-family: system-ui, sans-serif; background: #0d1117; color: #e6edf3; padding: 20px; }
                h1 { color: #00e5a3; font-size: 20px; }
                ul { list-style: none; padding: 0; }
                li { margin: 8px 0; background: #161b22; padding: 10px 14px; border-radius: 10px; }
                a { color: #4fd8eb; text-decoration: none; word-break: break-all; }
              </style>
            </head>
            <body>
              <h1>${escapeXml(title)}</h1>
              <ul>$items</ul>
            </body>
            </html>
        """.trimIndent()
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
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        val identity = keystoreManager.getOrCreateIdentity()
        val cleanPkg = sanitizePackageName(spec.packageName)

        // Check if raw APK bundle
        val hasBinaryManifest = workspaceEntries.containsKey("AndroidManifest.xml") &&
            workspaceEntries["AndroidManifest.xml"]?.let {
                it.size >= 4 && it[0] == 0x03.toByte() && it[1] == 0x00.toByte() && it[2] == 0x08.toByte()
            } == true
        val hasDex = workspaceEntries.keys.any { it.equals("classes.dex", true) }

        if (hasBinaryManifest && hasDex) {
            onLog("Workspace berisi Raw APK Bundle; menyelaraskan & menandatangani ulang v1+v2...")
            val entries = workspaceEntries.map { (path, bytes) ->
                val stored = path == "resources.arsc" || path.endsWith(".png", true) || path.endsWith(".so", true)
                ApkPackager.ZipEntryInput(path, bytes, stored = stored)
            }
            val outFile = uniqueFile("${slugify(spec.appName)}_ai_signed.apk")
            return ApkPackager.packageAndSignApk(entries, identity, outFile, onLog)
        }

        // Collect web assets (either root/relative or under src/main/assets/)
        val webEntries = mutableListOf<ApkPackager.ZipEntryInput>()
        val assetsPrefix = "src/main/assets/"
        val hasSrcAssets = workspaceEntries.keys.any { it.contains(assetsPrefix, ignoreCase = true) }

        if (hasSrcAssets) {
            for ((path, bytes) in workspaceEntries) {
                if (path.contains(assetsPrefix, ignoreCase = true)) {
                    val rel = path.substringAfter(assetsPrefix).trimStart('/')
                    if (rel.isNotEmpty()) {
                        webEntries.add(ApkPackager.ZipEntryInput("assets/webapp/$rel", bytes, stored = false))
                    }
                }
            }
        } else {
            for ((path, bytes) in workspaceEntries) {
                val rel = path.trimStart('/')
                if (rel.isNotEmpty()) {
                    webEntries.add(ApkPackager.ZipEntryInput("assets/webapp/$rel", bytes, stored = false))
                }
            }
        }

        var entryHtml = webEntries
            .map { it.name.removePrefix("assets/webapp/") }
            .filter { it.endsWith("index.html", true) || it.endsWith("index.htm", true) }
            .minByOrNull { it.length }
            ?: webEntries
                .map { it.name.removePrefix("assets/webapp/") }
                .filter { it.endsWith(".html", true) || it.endsWith(".htm", true) }
                .minByOrNull { it.length }

        if (entryHtml == null) {
            onLog("Menyusun index.html ringkasan untuk workspace...")
            val generatedIndex = buildArchiveIndexHtml(
                spec.appName,
                webEntries.map { it.name.removePrefix("assets/webapp/") }
            )
            webEntries.add(
                ApkPackager.ZipEntryInput(
                    "assets/webapp/index.html",
                    generatedIndex.toByteArray(Charsets.UTF_8),
                    stored = false
                )
            )
            entryHtml = "index.html"
        }

        val targetUrl = "file:///android_asset/webapp/${entryHtml.trimStart('/')}"
        onLog("Mengemas ${webEntries.size} file AI/workspace ke APK ($targetUrl)...")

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

        val allEntries = listOf(
            ApkPackager.ZipEntryInput("AndroidManifest.xml", manifestBytes, stored = false),
            ApkPackager.ZipEntryInput("resources.arsc", arscBytes, stored = true),
            ApkPackager.ZipEntryInput("classes.dex", dexBytes, stored = false),
            ApkPackager.ZipEntryInput("res/drawable/ic_app.png", iconPng, stored = true)
        ) + webEntries

        val outFile = uniqueFile("${slugify(spec.appName)}_ai_build.apk")
        return ApkPackager.packageAndSignApk(allEntries, identity, outFile, onLog)
    }

    fun exportWorkspaceToZip(
        workspaceEntries: Map<String, ByteArray>,
        appName: String,
        onLog: (String) -> Unit
    ): ApkPackager.BuildResult {
        onLog("Mengemas ${workspaceEntries.size} file hasil edit AI ke ZIP...")
        val entries = workspaceEntries.entries.sortedBy { it.key }.map { (path, bytes) ->
            ApkPackager.ZipEntryInput(path.trimStart('/'), bytes, stored = false)
        }
        val outFile = uniqueFile("${slugify(appName)}_ai_modified.zip")
        val res = ApkPackager.packagePlainZip(entries, outFile)
        onLog("ZIP hasil edit AI siap (${res.sizeBytes} byte).")
        return res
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
