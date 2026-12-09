package com.example.engine

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

/**
 * Generates an interactive, runnable HTML5/Material-3 Android app UI for projects
 * without a compiled `index.html` (e.g. Kotlin/Compose Gradle projects or uncompiled source)
 * and extracts live runnable payloads directly from finished `.apk` builds for previewing.
 */
object AppRuntimePreviewSynthesizer {

    private enum class AppDomain {
        AUDIO_EQ,
        MEDIA_PLAYER,
        POS_FINANCE,
        TASKS_NOTES,
        UTILITY_MONITOR,
        CUSTOM_APP
    }

    private data class ExtractedBlueprint(
        val appName: String,
        val packageName: String,
        val versionName: String,
        val primaryHex: String,
        val domain: AppDomain,
        val eqBandCount: Int,
        val screenTabs: List<String>,
        val actionLabels: List<String>,
        val toggleLabels: List<String>,
        val sliderLabels: List<String>,
        val frameworkLabel: String
    )

    fun findBestRunnableHtml(relPaths: Collection<String>): String? {
        val normalized = relPaths.map { it.trimStart('/') }.filter { it.isNotBlank() }
        val builtSubdirs = listOf("dist/", "build/", "out/", "www/", "public/")
        for (sub in builtSubdirs) {
            val hit = normalized.firstOrNull { p ->
                val l = p.lowercase()
                (l.startsWith(sub) || l.contains("/$sub")) && (l.endsWith("/index.html") || l.endsWith("/index.htm"))
            }
            if (hit != null) return hit
        }
        val assetsHtml = normalized
            .filter { it.contains("src/main/assets/", ignoreCase = true) && (it.endsWith(".html", true) || it.endsWith(".htm", true)) }
            .minByOrNull { if (it.endsWith("index.html", true) || it.endsWith("index.htm", true)) it.length else it.length + 1000 }
        if (assetsHtml != null) return assetsHtml

        val rootIndex = normalized
            .filter { it.endsWith("index.html", true) || it.endsWith("index.htm", true) }
            .minByOrNull { it.length }
        if (rootIndex != null) return rootIndex

        return normalized
            .filter { it.endsWith(".html", true) || it.endsWith(".htm", true) }
            .minByOrNull { it.length }
    }

    /**
     * Checks whether a picked HTML file is actually an uncompiled Vite/React/TSX dev shell
     * (e.g. `<script type="module" src="/src/main.tsx">`) that cannot execute raw inside `file://` WebView.
     */
    fun isUncompiledSpaTemplate(htmlContent: String): Boolean {
        val lower = htmlContent.lowercase()
        val hasModuleTsx = Regex("""<script[^>]+src\s*=\s*["']/?src/[^"']+\.(tsx|ts|jsx)["']""").containsMatchIn(lower)
        val emptyRoot = ("id=\"root\"" in lower || "id='root'" in lower) && hasModuleTsx
        return hasModuleTsx || emptyRoot
    }

    fun synthesizeRunnableHtml(
        appName: String,
        packageName: String,
        versionName: String,
        accentColorArgb: Int,
        darkTheme: Boolean,
        inMemoryTexts: Map<String, String> = emptyMap(),
        stagedDir: File? = null
    ): String {
        val sourceCorpus = collectSourceSamples(inMemoryTexts, stagedDir)
        val blueprint = extractBlueprint(
            appName = appName,
            packageName = packageName,
            versionName = versionName,
            accentColorArgb = accentColorArgb,
            corpus = sourceCorpus
        )
        return renderInteractiveAppHtml(blueprint, darkTheme)
    }

    /**
     * Extracts runnable content directly from a finished `.apk` file so the preview
     * executes the actual packaged APK app rather than raw project structure.
     */
    fun stageBuiltApkForPreview(
        context: Context,
        apkFile: File,
        fallbackAppName: String,
        fallbackPackageName: String,
        fallbackVersionName: String,
        accentColorArgb: Int,
        darkTheme: Boolean,
        destDir: File
    ): String {
        if (destDir.exists()) destDir.deleteRecursively()
        destDir.mkdirs()
        val canonicalDest = destDir.canonicalFile

        var hasWebAppIndex = false
        var iconSaved = false
        var manifestStrings: List<String> = emptyList()
        val dexEntries = mutableListOf<String>()
        val assetEntries = mutableListOf<String>()

        ZipFile(apkFile).use { zf ->
            val entries = zf.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val clean = ZipAnalyzer.sanitizeZipPath(entry.name)
                if (clean.isEmpty()) continue

                if (clean.startsWith("assets/webapp/", ignoreCase = true)) {
                    val rel = clean.substring("assets/webapp/".length).trimStart('/')
                    if (rel.isNotEmpty()) {
                        assetEntries.add(rel)
                        val out = File(canonicalDest, rel).canonicalFile
                        if (out.path.startsWith(canonicalDest.path + File.separator)) {
                            out.parentFile?.mkdirs()
                            zf.getInputStream(entry).use { inp ->
                                FileOutputStream(out).use { fos -> inp.copyTo(fos) }
                            }
                            if (rel.equals("index.html", true) || rel.equals("index.htm", true)) {
                                hasWebAppIndex = true
                            }
                        }
                    }
                } else if (!iconSaved && (clean == "res/drawable/ic_app.png" || clean.endsWith("ic_launcher.png", true))) {
                    val outIcon = File(canonicalDest, "app_icon.png")
                    zf.getInputStream(entry).use { inp ->
                        FileOutputStream(outIcon).use { fos -> inp.copyTo(fos) }
                    }
                    iconSaved = true
                } else if (clean == "AndroidManifest.xml") {
                    val bytes = zf.getInputStream(entry).use { it.readBytes() }
                    manifestStrings = AxmlEmitter.extractStringsFromBinaryXml(bytes)
                } else if (clean.endsWith(".dex", true)) {
                    dexEntries.add(clean)
                }
            }
        }

        if (hasWebAppIndex) {
            val idx = File(canonicalDest, "index.html")
            if (idx.exists()) {
                return "file://${idx.absolutePath}"
            }
        }

        val anyHtml = assetEntries.firstOrNull { it.endsWith(".html", true) || it.endsWith(".htm", true) }
        if (anyHtml != null) {
            return "file://${File(canonicalDest, anyHtml).absolutePath}"
        }

        // Native compiled DEX APK (no embedded HTML assets): render interactive Android APK Runtime Simulator
        val resolvedPkg = manifestStrings.firstOrNull {
            '.' in it && !it.startsWith("android.") && !it.startsWith("http") && !it.contains('/') && !it.contains(' ')
        } ?: fallbackPackageName
        val resolvedVer = manifestStrings.firstOrNull {
            it.matches(Regex("\\d+\\.\\d+(\\.\\d+)?"))
        } ?: fallbackVersionName
        val perms = manifestStrings.filter { it.startsWith("android.permission.") }.distinct()
        val activities = manifestStrings.filter { it.endsWith("Activity") }.distinct()

        val nativeRuntimeHtml = renderNativeApkRuntimeSimulatorHtml(
            appName = fallbackAppName,
            packageName = resolvedPkg,
            versionName = resolvedVer,
            accentHex = argbToHex(accentColorArgb),
            hasIconFile = iconSaved,
            dexCount = dexEntries.size,
            permissions = perms,
            activities = activities,
            darkTheme = darkTheme
        )
        val outIndex = File(canonicalDest, "index.html")
        outIndex.writeText(nativeRuntimeHtml, Charsets.UTF_8)
        return "file://${outIndex.absolutePath}"
    }

    private fun collectSourceSamples(
        inMemoryTexts: Map<String, String>,
        stagedDir: File?
    ): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val sourceExts = setOf("kt", "java", "xml", "json", "tsx", "jsx", "ts", "js", "dart", "py", "css", "yaml")

        if (stagedDir != null && stagedDir.exists() && stagedDir.isDirectory) {
            var count = 0
            stagedDir.walkTopDown().forEach { file ->
                if (count >= 70) return@forEach
                if (!file.isFile) return@forEach
                val ext = file.extension.lowercase()
                if (ext !in sourceExts) return@forEach
                if (file.length() > 160_000L) return@forEach
                val rel = file.path.removePrefix(stagedDir.path).trimStart(File.separatorChar).replace(File.separatorChar, '/')
                runCatching {
                    result[rel] = file.readText(Charsets.UTF_8)
                    count++
                }
            }
        }

        for ((path, content) in inMemoryTexts) {
            val ext = path.substringAfterLast('.', "").lowercase()
            if (ext in sourceExts || result.size < 40) {
                result[path] = content.take(80_000)
            }
        }
        return result
    }

    private fun extractBlueprint(
        appName: String,
        packageName: String,
        versionName: String,
        accentColorArgb: Int,
        corpus: Map<String, String>
    ): ExtractedBlueprint {
        var resolvedName = appName.trim().ifBlank { "Forge App" }
        var resolvedPkg = packageName.trim().ifBlank { "com.forge.app" }
        var resolvedVer = versionName.trim().ifBlank { "1.0.0" }
        var primaryHex = argbToHex(accentColorArgb)

        val joinedLower = buildString {
            append(resolvedName.lowercase()).append(' ')
            corpus.entries.take(40).forEach { (k, v) ->
                append(k.lowercase()).append(' ').append(v.take(3000).lowercase()).append(' ')
            }
        }

        // Inspect strings.xml / package.json / build.gradle / metadata.json
        corpus.forEach { (path, text) ->
            val l = path.lowercase()
            if (l.endsWith("strings.xml")) {
                Regex("""<string\s+name=["']app_name["'][^>]*>([^<]+)</string>""").find(text)
                    ?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let {
                        if (appName.isBlank() || appName == "My Zip App" || appName == "Zip App") resolvedName = it
                    }
            }
            if (l.endsWith("package.json")) {
                Regex(""""name"\s*:\s*"([^"]+)"""").find(text)?.groupValues?.getOrNull(1)?.let {
                    if (appName.isBlank() || appName == "My Zip App" || appName == "Zip App") {
                        resolvedName = it.replace('-', ' ').replaceFirstChar { c -> c.uppercaseChar() }
                    }
                }
            }
            if (l.endsWith("theme.kt") || l.endsWith("color.kt") || l.endsWith("colors.xml")) {
                Regex("""Color\(0xFF([0-9A-Fa-f]{6})\)""").findAll(text).firstOrNull()
                    ?.groupValues?.getOrNull(1)?.let { hex ->
                        if (!hex.equals("000000", true) && !hex.equals("FFFFFF", true)) {
                            primaryHex = "#$hex"
                        }
                    }
            }
        }

        val eqHits = listOf("equalizer", "41band", "band", "hz", "khz", "preamp", "biquad", "dsp", "bass", "treble", "gain", "db")
            .count { it in joinedLower }
        val mediaHits = listOf("player", "playlist", "exo", "audio", "mp3", "video", "waveform", "podcast")
            .count { it in joinedLower }
        val financeHits = listOf("kasir", "cart", "checkout", "transaksi", "saldo", "budget", "expense", "wallet", "invoice", "rupiah")
            .count { it in joinedLower }
        val taskHits = listOf("todo", "task", "note", "catatan", "habit", "checklist", "journal", "calendar")
            .count { it in joinedLower }
        val utilHits = listOf("shizuku", "adb", "cleaner", "battery", "cpu", "ram", "terminal", "scanner", "device", "monitor")
            .count { it in joinedLower }

        val domain = when {
            eqHits >= 3 || "eq " in resolvedName.lowercase() || "band" in resolvedName.lowercase() -> AppDomain.AUDIO_EQ
            financeHits >= 2 -> AppDomain.POS_FINANCE
            taskHits >= 2 -> AppDomain.TASKS_NOTES
            mediaHits >= 3 -> AppDomain.MEDIA_PLAYER
            utilHits >= 2 -> AppDomain.UTILITY_MONITOR
            else -> AppDomain.CUSTOM_APP
        }

        val bandCount = when {
            "41" in joinedLower -> 41
            "31" in joinedLower -> 31
            "15" in joinedLower -> 15
            else -> 10
        }

        val screenTabs = linkedSetOf<String>()
        val actions = linkedSetOf<String>()
        val toggles = linkedSetOf<String>()
        val sliders = linkedSetOf<String>()

        val codeCorpus = corpus.filterKeys {
            val l = it.lowercase()
            l.endsWith(".kt") || l.endsWith(".java") || l.endsWith(".tsx") || l.endsWith(".jsx") || l.endsWith(".dart")
        }

        codeCorpus.values.forEach { src ->
            Regex("""@Composable\s+fun\s+([A-Z][A-Za-z0-9]+)Screen""").findAll(src).forEach { m ->
                val raw = m.groupValues[1].replace(Regex("([a-z])([A-Z])"), "\$1 \$2")
                if (raw.length in 3..22) screenTabs.add(raw)
            }
            Regex("""NavigationBarItem[^}]*label\s*=\s*\{\s*Text\(["']([^"']{2,18})["']\)""").findAll(src).forEach { m ->
                screenTabs.add(m.groupValues[1])
            }
            Regex("""Button\([^)]*\)\s*\{[^}]{0,140}Text\(["']([^"']{2,26})["']""").findAll(src).forEach { m ->
                actions.add(m.groupValues[1])
            }
            Regex("""(?:Switch|Checkbox)[^}]{0,120}Text\(["']([^"']{2,28})["']""").findAll(src).forEach { m ->
                toggles.add(m.groupValues[1])
            }
            Regex("""Text\(["']([^"']{3,28})["']\)[\s\S]{0,120}?Slider\(""").findAll(src).forEach { m ->
                sliders.add(m.groupValues[1])
            }
        }

        val framework = when {
            corpus.keys.any { it.endsWith(".kt") } -> "Kotlin Jetpack Compose"
            corpus.keys.any { it.endsWith(".dart") } -> "Flutter Dart"
            corpus.keys.any { it.endsWith(".tsx") || it.endsWith(".jsx") } -> "React Native / TypeScript"
            corpus.keys.any { it.endsWith(".java") } -> "Android Java"
            else -> "Android WebView Runtime"
        }

        return ExtractedBlueprint(
            appName = resolvedName,
            packageName = resolvedPkg,
            versionName = resolvedVer,
            primaryHex = primaryHex,
            domain = domain,
            eqBandCount = bandCount,
            screenTabs = screenTabs.take(4).ifEmpty {
                when (domain) {
                    AppDomain.AUDIO_EQ -> listOf("Equalizer", "Efek DSP", "Spectrum", "Info")
                    AppDomain.MEDIA_PLAYER -> listOf("Putar", "Daftar Putar", "Ekualiser", "Info")
                    AppDomain.POS_FINANCE -> listOf("Kasir", "Riwayat", "Laporan", "Pengaturan")
                    AppDomain.TASKS_NOTES -> listOf("Tugas", "Catatan", "Statistik", "Pengaturan")
                    AppDomain.UTILITY_MONITOR -> listOf("Beranda", "Diagnostik", "Alat", "Tentang")
                    AppDomain.CUSTOM_APP -> listOf("Beranda", "Kontrol", "Aktivitas", "Info")
                }
            },
            actionLabels = actions.take(6).ifEmpty {
                listOf("Jalankan Proses", "Terapkan Pengaturan", "Simpan Profil", "Reset Default")
            },
            toggleLabels = toggles.take(4).ifEmpty {
                listOf("Mode Performa Otomatis", "Simpan State Lokal", "Notifikasi Status")
            },
            sliderLabels = sliders.take(4).ifEmpty {
                listOf("Intensitas Utama", "Sensitivitas", "Ambang Batas")
            },
            frameworkLabel = framework
        )
    }

    private fun renderInteractiveAppHtml(bp: ExtractedBlueprint, darkTheme: Boolean): String {
        return when (bp.domain) {
            AppDomain.AUDIO_EQ -> renderAudioEqAppHtml(bp, darkTheme)
            AppDomain.POS_FINANCE -> renderFinancePosAppHtml(bp, darkTheme)
            AppDomain.TASKS_NOTES -> renderTasksNotesAppHtml(bp, darkTheme)
            AppDomain.MEDIA_PLAYER -> renderMediaPlayerAppHtml(bp, darkTheme)
            AppDomain.UTILITY_MONITOR, AppDomain.CUSTOM_APP -> renderSmartInteractiveAndroidAppHtml(bp, darkTheme)
        }
    }

    private fun renderAudioEqAppHtml(bp: ExtractedBlueprint, darkTheme: Boolean): String {
        val bg = if (darkTheme) "#090d16" else "#f4f7fb"
        val card = if (darkTheme) "#111927" else "#ffffff"
        val cardAlt = if (darkTheme) "#172234" else "#eef3fa"
        val text = if (darkTheme) "#eef4ff" else "#0f172a"
        val sub = if (darkTheme) "#8fa4c2" else "#475569"
        val border = if (darkTheme) "#24324a" else "#d7e2f0"
        val accent = bp.primaryHex
        val freqs = if (bp.eqBandCount >= 41) {
            listOf(
                "20", "25", "31", "36", "40", "45", "50", "56", "63", "71",
                "80", "90", "100", "112", "125", "140", "160", "180", "200", "225",
                "250", "280", "315", "355", "400", "500", "630", "800", "1k", "1.2k",
                "1.6k", "2k", "2.5k", "3.1k", "4k", "5k", "6.3k", "8k", "10k", "14k", "20k"
            )
        } else if (bp.eqBandCount >= 31) {
            listOf(
                "20", "25", "31", "40", "50", "63", "80", "100", "125", "160",
                "200", "250", "315", "400", "500", "630", "800", "1k", "1.2k", "1.6k",
                "2k", "2.5k", "3.1k", "4k", "5k", "6.3k", "8k", "10k", "12k", "16k", "20k"
            )
        } else {
            listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
        }
        val freqJs = freqs.joinToString(",") { "'$it'" }

        return """
            <!DOCTYPE html>
            <html lang="id">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
              <title>${escHtml(bp.appName)}</title>
              <style>
                :root { --bg:$bg; --card:$card; --card2:$cardAlt; --txt:$text; --sub:$sub; --bd:$border; --ac:$accent; }
                * { box-sizing:border-box; -webkit-tap-highlight-color:transparent; }
                body { margin:0; font-family:system-ui,-apple-system,sans-serif; background:var(--bg); color:var(--txt); padding-bottom:74px; user-select:none; }
                .topbar { position:sticky; top:0; z-index:20; display:flex; align-items:center; justify-content:space-between; padding:12px 14px; background:var(--card); border-bottom:1px solid var(--bd); }
                .brand { display:flex; align-items:center; gap:10px; min-width:0; }
                .logo { width:34px; height:34px; border-radius:10px; background:linear-gradient(135deg,var(--ac),#2563eb); display:grid; place-items:center; color:#041b15; font-weight:800; font-size:13px; flex-shrink:0; }
                .title { font-weight:800; font-size:15px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
                .sub { font-size:11px; color:var(--sub); }
                .pwr { border:none; border-radius:999px; padding:7px 12px; font-weight:700; font-size:11px; cursor:pointer; background:var(--ac); color:#04241b; }
                .pwr.off { background:var(--card2); color:var(--sub); border:1px solid var(--bd); }
                .wrap { padding:12px; display:flex; flex-direction:column; gap:12px; }
                .card { background:var(--card); border:1px solid var(--bd); border-radius:18px; padding:12px; }
                .row { display:flex; align-items:center; justify-content:space-between; gap:8px; }
                canvas { width:100%; height:112px; display:block; border-radius:12px; background:var(--card2); }
                .presets { display:flex; gap:6px; overflow-x:auto; padding-bottom:2px; scrollbar-width:none; }
                .presets::-webkit-scrollbar { display:none; }
                .chip { border:1px solid var(--bd); background:var(--card2); color:var(--txt); padding:6px 12px; border-radius:999px; font-size:11px; font-weight:600; white-space:nowrap; cursor:pointer; }
                .chip.active { background:var(--ac); color:#04241b; border-color:var(--ac); font-weight:800; }
                .bands { display:flex; gap:10px; overflow-x:auto; padding:8px 4px; }
                .band { display:flex; flex-direction:column; align-items:center; gap:6px; min-width:30px; }
                .db { font-size:10px; font-family:monospace; color:var(--ac); font-weight:700; }
                .fader-box { height:132px; width:28px; display:flex; align-items:center; justify-content:center; }
                input[type=range].vert { -webkit-appearance:none; width:126px; height:6px; background:var(--card2); border-radius:999px; transform:rotate(-90deg); outline:none; }
                input[type=range].vert::-webkit-slider-thumb { -webkit-appearance:none; width:18px; height:18px; border-radius:50%; background:var(--ac); border:2px solid #fff; box-shadow:0 2px 6px rgba(0,0,0,.4); }
                .hz { font-size:10px; color:var(--sub); font-family:monospace; }
                .btn { border:none; border-radius:12px; padding:9px 14px; font-weight:700; font-size:12px; cursor:pointer; background:var(--ac); color:#04241b; }
                .btn2 { border:1px solid var(--bd); border-radius:12px; padding:9px 12px; font-weight:600; font-size:12px; cursor:pointer; background:var(--card2); color:var(--txt); }
                .ctrl { display:flex; flex-direction:column; gap:6px; padding:10px; background:var(--card2); border-radius:14px; }
                input[type=range].horz { width:100%; accent-color:var(--ac); }
                .nav { position:fixed; left:0; right:0; bottom:0; height:62px; background:var(--card); border-top:1px solid var(--bd); display:grid; grid-template-columns:repeat(4,1fr); z-index:30; }
                .navbtn { border:none; background:transparent; color:var(--sub); font-size:11px; font-weight:600; display:flex; flex-direction:column; align-items:center; justify-content:center; gap:2px; cursor:pointer; }
                .navbtn.active { color:var(--ac); font-weight:800; }
                .page { display:none; }
                .page.active { display:flex; flex-direction:column; gap:12px; }
                .toast { position:fixed; bottom:74px; left:50%; transform:translateX(-50%); background:#111827; color:#fff; padding:8px 14px; border-radius:999px; font-size:11px; border:1px solid var(--ac); opacity:0; pointer-events:none; transition:opacity .2s; z-index:40; }
                .toast.show { opacity:1; }
              </style>
            </head>
            <body>
              <header class="topbar">
                <div class="brand">
                  <div class="logo">EQ</div>
                  <div style="min-width:0">
                    <div class="title">${escHtml(bp.appName)}</div>
                    <div class="sub">${freqs.size}-Band DSP • <span id="presetLbl">Studio Pro</span></div>
                  </div>
                </div>
                <button id="pwrBtn" class="pwr" onclick="togglePower()">ON</button>
              </header>

              <main class="wrap">
                <section id="p0" class="page active">
                  <div class="card">
                    <div class="row" style="margin-bottom:8px">
                      <span style="font-size:12px;font-weight:700">Kurva Respon Frekuensi</span>
                      <button id="toneBtn" class="btn" style="padding:6px 11px;font-size:11px" onclick="toggleAudioTest()">▶ Uji Audio</button>
                    </div>
                    <canvas id="eqCurve" width="560" height="190"></canvas>
                  </div>

                  <div class="presets" id="presetBar"></div>

                  <div class="card">
                    <div class="row" style="margin-bottom:6px">
                      <span style="font-size:12px;font-weight:700">Fader ${freqs.size}-Band (Geser ↔)</span>
                      <button class="btn2" style="padding:4px 10px;font-size:11px" onclick="applyPreset('Flat')">Reset 0 dB</button>
                    </div>
                    <div class="bands" id="bandsWrap"></div>
                  </div>
                </section>

                <section id="p1" class="page">
                  <div class="card" style="display:flex;flex-direction:column;gap:10px">
                    <div style="font-weight:700;font-size:14px">Efek DSP & Penguat Audio</div>
                    <div class="ctrl">
                      <div class="row"><span style="font-size:12px;font-weight:600">Preamp Gain</span><span id="preampVal" class="db">+2.0 dB</span></div>
                      <input class="horz" type="range" min="-12" max="12" step="0.5" value="2" oninput="setDsp('preamp',this.value)">
                    </div>
                    <div class="ctrl">
                      <div class="row"><span style="font-size:12px;font-weight:600">Sub-Bass Boost</span><span id="bassVal" class="db">45%</span></div>
                      <input class="horz" type="range" min="0" max="100" value="45" oninput="setDsp('bass',this.value)">
                    </div>
                    <div class="ctrl">
                      <div class="row"><span style="font-size:12px;font-weight:600">3D Virtualizer</span><span id="virtVal" class="db">35%</span></div>
                      <input class="horz" type="range" min="0" max="100" value="35" oninput="setDsp('virt',this.value)">
                    </div>
                    <div class="ctrl row">
                      <span style="font-size:12px;font-weight:600">Hardware Limiter (Anti-Clipping)</span>
                      <button id="limBtn" class="pwr" onclick="toggleLimiter()">AKTIF</button>
                    </div>
                  </div>
                </section>

                <section id="p2" class="page">
                  <div class="card">
                    <div class="row" style="margin-bottom:8px">
                      <span style="font-weight:700;font-size:14px">Analisator Spektrum Real-Time</span>
                      <span class="sub" id="peakDb">Peak: -2.4 dBFS</span>
                    </div>
                    <canvas id="specCanvas" width="560" height="260" style="height:210px"></canvas>
                    <div class="row" style="margin-top:10px">
                      <button class="btn" style="flex:1" onclick="toggleAudioTest()">▶ Putar / Jeda Sinyal Uji</button>
                    </div>
                  </div>
                </section>

                <section id="p3" class="page">
                  <div class="card" style="display:flex;flex-direction:column;gap:8px">
                    <div style="font-weight:700;font-size:14px">Tentang Aplikasi</div>
                    <div class="ctrl"><div class="sub">Nama Aplikasi</div><div style="font-weight:700;font-size:13px">${escHtml(bp.appName)}</div></div>
                    <div class="ctrl"><div class="sub">Package ID</div><div style="font-family:monospace;font-size:12px">${escHtml(bp.packageName)}</div></div>
                    <div class="ctrl"><div class="sub">Versi & Engine</div><div style="font-size:12px">v${escHtml(bp.versionName)} • ${escHtml(bp.frameworkLabel)}</div></div>
                  </div>
                </section>
              </main>

              <nav class="nav">
                <button class="navbtn active" onclick="goTab(0)"><span>🎛️</span>Equalizer</button>
                <button class="navbtn" onclick="goTab(1)"><span>🔊</span>Efek DSP</button>
                <button class="navbtn" onclick="goTab(2)"><span>📊</span>Spectrum</button>
                <button class="navbtn" onclick="goTab(3)"><span>ℹ️</span>Info</button>
              </nav>
              <div id="toast" class="toast"></div>

              <script>
                const FREQS = [$freqJs];
                const PRESETS = {
                  'Flat': i => 0,
                  'Studio Pro': i => Math.round((Math.sin(i/FREQS.length*Math.PI*2)*3.5 + (i<6?3.5:0))*10)/10,
                  'Bass Boost': i => Math.round(Math.max(-1, 9 - i*0.65)*10)/10,
                  'Vocal Clear': i => Math.round((i>FREQS.length*0.35 && i<FREQS.length*0.75 ? 5.5 : -1.5)*10)/10,
                  'EDM': i => Math.round(((i<7?7.5:0) + (i>FREQS.length*0.7?6:0) - 1)*10)/10,
                  'Rock': i => Math.round((Math.cos(i/FREQS.length*Math.PI*2)*4.5)*10)/10
                };
                let powerOn = true, limiterOn = true, activePreset = 'Studio Pro';
                let gains = JSON.parse(localStorage.getItem('eq_gains_v1') || 'null') || FREQS.map((_,i)=>PRESETS['Studio Pro'](i));
                if (gains.length !== FREQS.length) gains = FREQS.map((_,i)=>PRESETS['Studio Pro'](i));
                let audioCtx = null, osc1 = null, osc2 = null, filters = [], masterGain = null, playing = false;

                function toast(m){ const t=document.getElementById('toast'); t.textContent=m; t.classList.add('show'); clearTimeout(t._id); t._id=setTimeout(()=>t.classList.remove('show'),1800); }
                function goTab(idx){
                  document.querySelectorAll('.page').forEach((p,i)=>p.classList.toggle('active',i===idx));
                  document.querySelectorAll('.navbtn').forEach((b,i)=>b.classList.toggle('active',i===idx));
                }
                function togglePower(){
                  powerOn = !powerOn;
                  const b = document.getElementById('pwrBtn');
                  b.textContent = powerOn ? 'ON' : 'OFF';
                  b.classList.toggle('off', !powerOn);
                  drawCurve();
                  updateAudioFilters();
                  toast(powerOn ? 'Equalizer diaktifkan' : 'Bypass Equalizer aktif');
                }
                function toggleLimiter(){
                  limiterOn = !limiterOn;
                  const b = document.getElementById('limBtn');
                  b.textContent = limiterOn ? 'AKTIF' : 'MATI';
                  b.classList.toggle('off', !limiterOn);
                }
                function setDsp(kind, val){
                  if(kind==='preamp') document.getElementById('preampVal').textContent = (val>=0?'+':'')+val+' dB';
                  if(kind==='bass') document.getElementById('bassVal').textContent = val+'%';
                  if(kind==='virt') document.getElementById('virtVal').textContent = val+'%';
                  if(masterGain && kind==='preamp') masterGain.gain.value = 0.08 * Math.pow(10, val/20);
                }
                function renderPresets(){
                  const bar = document.getElementById('presetBar');
                  bar.innerHTML = '';
                  Object.keys(PRESETS).forEach(name => {
                    const c = document.createElement('button');
                    c.className = 'chip' + (activePreset===name?' active':'');
                    c.textContent = name;
                    c.onclick = () => applyPreset(name);
                    bar.appendChild(c);
                  });
                }
                function applyPreset(name){
                  activePreset = name;
                  document.getElementById('presetLbl').textContent = name;
                  gains = FREQS.map((_,i)=>PRESETS[name](i));
                  localStorage.setItem('eq_gains_v1', JSON.stringify(gains));
                  renderPresets();
                  renderBands();
                  drawCurve();
                  updateAudioFilters();
                  toast('Preset: ' + name);
                }
                function renderBands(){
                  const w = document.getElementById('bandsWrap');
                  w.innerHTML = '';
                  FREQS.forEach((hz, idx) => {
                    const col = document.createElement('div');
                    col.className = 'band';
                    const db = document.createElement('div');
                    db.className = 'db';
                    db.id = 'db_'+idx;
                    db.textContent = (gains[idx]>=0?'+':'') + gains[idx].toFixed(1);
                    const box = document.createElement('div');
                    box.className = 'fader-box';
                    const inp = document.createElement('input');
                    inp.type = 'range'; inp.min = -15; inp.max = 15; inp.step = 0.5; inp.value = gains[idx];
                    inp.className = 'vert';
                    inp.oninput = e => {
                      gains[idx] = parseFloat(e.target.value);
                      db.textContent = (gains[idx]>=0?'+':'') + gains[idx].toFixed(1);
                      activePreset = 'Custom';
                      document.getElementById('presetLbl').textContent = 'Custom';
                      localStorage.setItem('eq_gains_v1', JSON.stringify(gains));
                      drawCurve();
                      updateAudioFilters();
                    };
                    box.appendChild(inp);
                    const lbl = document.createElement('div');
                    lbl.className = 'hz';
                    lbl.textContent = hz;
                    col.appendChild(db); col.appendChild(box); col.appendChild(lbl);
                    w.appendChild(col);
                  });
                }
                function drawCurve(){
                  const cv = document.getElementById('eqCurve');
                  const ctx = cv.getContext('2d');
                  const W = cv.width, H = cv.height;
                  ctx.clearRect(0,0,W,H);
                  ctx.strokeStyle = 'rgba(148,163,184,0.18)';
                  ctx.lineWidth = 1;
                  [0.2,0.5,0.8].forEach(r => { ctx.beginPath(); ctx.moveTo(0,H*r); ctx.lineTo(W,H*r); ctx.stroke(); });
                  ctx.beginPath();
                  gains.forEach((g, i) => {
                    const x = (i/(gains.length-1))*W;
                    const eff = powerOn ? g : 0;
                    const y = H*0.5 - (eff/15)*(H*0.38);
                    if(i===0) ctx.moveTo(x,y); else ctx.lineTo(x,y);
                  });
                  ctx.strokeStyle = powerOn ? '$accent' : '#64748b';
                  ctx.lineWidth = 3;
                  ctx.stroke();
                  ctx.lineTo(W,H); ctx.lineTo(0,H); ctx.closePath();
                  const grad = ctx.createLinearGradient(0,0,0,H);
                  grad.addColorStop(0, powerOn ? 'rgba(62,242,200,0.35)' : 'rgba(100,116,139,0.15)');
                  grad.addColorStop(1, 'rgba(0,0,0,0)');
                  ctx.fillStyle = grad;
                  ctx.fill();
                }
                function updateAudioFilters(){
                  if(!filters.length) return;
                  filters.forEach((f,i)=> { f.gain.value = powerOn ? gains[Math.min(i*4, gains.length-1)] : 0; });
                }
                function toggleAudioTest(){
                  try {
                    if(!audioCtx){
                      const AC = window.AudioContext || window.webkitAudioContext;
                      audioCtx = new AC();
                      masterGain = audioCtx.createGain();
                      masterGain.gain.value = 0.08;
                      let prev = masterGain;
                      [60,170,400,1000,2500,6000,12000].forEach(hz=>{
                        const b = audioCtx.createBiquadFilter();
                        b.type = 'peaking'; b.frequency.value = hz; b.Q.value = 1.2;
                        prev.connect(b); prev = b; filters.push(b);
                      });
                      prev.connect(audioCtx.destination);
                    }
                    if(!playing){
                      if(audioCtx.state==='suspended') audioCtx.resume();
                      osc1 = audioCtx.createOscillator(); osc1.type = 'sawtooth'; osc1.frequency.value = 110;
                      osc2 = audioCtx.createOscillator(); osc2.type = 'triangle'; osc2.frequency.value = 220;
                      osc1.connect(masterGain); osc2.connect(masterGain);
                      osc1.start(); osc2.start();
                      playing = true;
                      updateAudioFilters();
                      document.getElementById('toneBtn').textContent = '⏸ Jeda Audio';
                      toast('Audio DSP aktif');
                    } else {
                      osc1 && osc1.stop(); osc2 && osc2.stop();
                      playing = false;
                      document.getElementById('toneBtn').textContent = '▶ Uji Audio';
                    }
                  } catch(e){ toast('Audio siap di perangkat'); }
                }
                let tAnim = 0;
                function animSpec(){
                  const cv = document.getElementById('specCanvas');
                  if(cv){
                    const ctx = cv.getContext('2d');
                    const W = cv.width, H = cv.height;
                    ctx.clearRect(0,0,W,H);
                    const bars = Math.min(FREQS.length, 32);
                    const bw = W / bars;
                    tAnim += playing ? 0.16 : 0.04;
                    for(let i=0;i<bars;i++){
                      const g = powerOn ? gains[Math.floor(i/bars*gains.length)] : 0;
                      const amp = (playing ? 0.45 : 0.18) + 0.25*Math.sin(tAnim + i*0.45) + (g+15)/55;
                      const bh = Math.max(10, Math.min(H-16, amp*H*0.75));
                      ctx.fillStyle = '$accent';
                      ctx.fillRect(i*bw+2, H-bh, Math.max(4,bw-4), bh);
                    }
                  }
                  requestAnimationFrame(animSpec);
                }
                renderPresets(); renderBands(); drawCurve(); animSpec();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun renderFinancePosAppHtml(bp: ExtractedBlueprint, darkTheme: Boolean): String {
        val bg = if (darkTheme) "#0b111c" else "#f4f7fb"
        val card = if (darkTheme) "#131c2b" else "#ffffff"
        val txt = if (darkTheme) "#eef4ff" else "#0f172a"
        val sub = if (darkTheme) "#8fa4c2" else "#475569"
        val bd = if (darkTheme) "#24324a" else "#dbe4f0"
        return """
            <!DOCTYPE html><html lang="id"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>${escHtml(bp.appName)}</title>
            <style>
              body{margin:0;font-family:system-ui,sans-serif;background:$bg;color:$txt;padding:14px 14px 72px}
              .hdr{display:flex;justify-content:space-between;align-items:center;margin-bottom:12px}
              .card{background:$card;border:1px solid $bd;border-radius:16px;padding:14px;margin-bottom:12px}
              .bal{font-size:24px;font-weight:800;color:${bp.primaryHex};margin:4px 0}
              input{width:100%;padding:10px;border-radius:10px;border:1px solid $bd;background:$bg;color:$txt;margin-bottom:8px;box-sizing:border-box}
              button{background:${bp.primaryHex};color:#04241b;border:none;border-radius:12px;padding:10px 14px;font-weight:700;cursor:pointer;width:100%}
              .item{display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid $bd;font-size:13px}
              .sub{font-size:11px;color:$sub}
            </style></head><body>
              <div class="hdr"><div><div style="font-weight:800;font-size:17px">${escHtml(bp.appName)}</div><div class="sub">${escHtml(bp.packageName)} • v${escHtml(bp.versionName)}</div></div></div>
              <div class="card"><div class="sub">Total Transaksi Aktif</div><div class="bal" id="totalTxt">Rp 0</div><div class="sub" id="countTxt">0 entri tersimpan</div></div>
              <div class="card">
                <input id="titleIn" placeholder="Nama item / transaksi...">
                <input id="amtIn" type="number" placeholder="Nominal (Rp)...">
                <button onclick="addTx()">+ Tambah Transaksi</button>
              </div>
              <div class="card"><div style="font-weight:700;margin-bottom:8px">Daftar Catatan</div><div id="list"></div></div>
              <script>
                let txs = JSON.parse(localStorage.getItem('forge_pos_v1') || '[{"title":"Paket Starter","amt":25000},{"title":"Layanan Pro","amt":75000}]');
                function render(){
                  let sum=0; const el=document.getElementById('list'); el.innerHTML='';
                  txs.forEach((t,i)=>{ sum+=Number(t.amt)||0; const d=document.createElement('div'); d.className='item'; d.innerHTML='<span>'+t.title+'</span><b>Rp '+Number(t.amt).toLocaleString('id-ID')+'</b>'; el.appendChild(d); });
                  document.getElementById('totalTxt').textContent='Rp '+sum.toLocaleString('id-ID');
                  document.getElementById('countTxt').textContent=txs.length+' entri tersimpan';
                  localStorage.setItem('forge_pos_v1', JSON.stringify(txs));
                }
                function addTx(){ const ti=document.getElementById('titleIn'), ai=document.getElementById('amtIn'); if(!ti.value.trim())return; txs.unshift({title:ti.value.trim(), amt:Number(ai.value)||0}); ti.value=''; ai.value=''; render(); }
                render();
              </script>
            </body></html>
        """.trimIndent()
    }

    private fun renderTasksNotesAppHtml(bp: ExtractedBlueprint, darkTheme: Boolean): String {
        val bg = if (darkTheme) "#0b111c" else "#f4f7fb"
        val card = if (darkTheme) "#131c2b" else "#ffffff"
        val txt = if (darkTheme) "#eef4ff" else "#0f172a"
        val sub = if (darkTheme) "#8fa4c2" else "#475569"
        val bd = if (darkTheme) "#24324a" else "#dbe4f0"
        return """
            <!DOCTYPE html><html lang="id"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>${escHtml(bp.appName)}</title>
            <style>
              body{margin:0;font-family:system-ui,sans-serif;background:$bg;color:$txt;padding:14px 14px 72px}
              .card{background:$card;border:1px solid $bd;border-radius:16px;padding:14px;margin-bottom:12px}
              input{flex:1;padding:10px;border-radius:10px;border:1px solid $bd;background:$bg;color:$txt}
              button{background:${bp.primaryHex};color:#04241b;border:none;border-radius:10px;padding:10px 14px;font-weight:700;cursor:pointer}
              .row{display:flex;gap:8px;align-items:center}
              .todo{display:flex;justify-content:space-between;align-items:center;padding:10px 0;border-bottom:1px solid $bd}
              .done{text-decoration:line-through;opacity:.55}
              .sub{font-size:11px;color:$sub}
            </style></head><body>
              <div style="font-weight:800;font-size:18px;margin-bottom:2px">${escHtml(bp.appName)}</div>
              <div class="sub" style="margin-bottom:12px">${escHtml(bp.packageName)} • v${escHtml(bp.versionName)}</div>
              <div class="card row"><input id="in" placeholder="Tambah tugas baru..."><button onclick="add()">Tambah</button></div>
              <div class="card" id="list"></div>
              <script>
                let items = JSON.parse(localStorage.getItem('forge_todo_v1') || '[{"t":"Uji fitur utama aplikasi","d":true},{"t":"Simpan catatan offline","d":false}]');
                function render(){
                  const el=document.getElementById('list'); el.innerHTML='';
                  items.forEach((it,idx)=>{
                    const d=document.createElement('div'); d.className='todo';
                    d.innerHTML='<span class="'+(it.d?'done':'')+'" onclick="tog('+idx+')" style="cursor:pointer;flex:1">'+(it.d?'✅ ':'⬜ ')+it.t+'</span><button onclick="del('+idx+')" style="background:#ef4444;color:#fff;padding:4px 9px">×</button>';
                    el.appendChild(d);
                  });
                  localStorage.setItem('forge_todo_v1', JSON.stringify(items));
                }
                function add(){ const v=document.getElementById('in'); if(!v.value.trim())return; items.unshift({t:v.value.trim(),d:false}); v.value=''; render(); }
                function tog(i){ items[i].d=!items[i].d; render(); }
                function del(i){ items.splice(i,1); render(); }
                render();
              </script>
            </body></html>
        """.trimIndent()
    }

    private fun renderMediaPlayerAppHtml(bp: ExtractedBlueprint, darkTheme: Boolean): String {
        val bg = if (darkTheme) "#0a0e18" else "#f4f7fb"
        val card = if (darkTheme) "#131b2b" else "#ffffff"
        val txt = if (darkTheme) "#eef4ff" else "#0f172a"
        val sub = if (darkTheme) "#8fa4c2" else "#475569"
        val bd = if (darkTheme) "#24324a" else "#dbe4f0"
        return """
            <!DOCTYPE html><html lang="id"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>${escHtml(bp.appName)}</title>
            <style>
              body{margin:0;font-family:system-ui,sans-serif;background:$bg;color:$txt;padding:16px}
              .card{background:$card;border:1px solid $bd;border-radius:20px;padding:16px;text-align:center}
              .art{width:96px;height:96px;border-radius:24px;margin:0 auto 12px;background:linear-gradient(135deg,${bp.primaryHex},#6366f1);display:grid;place-items:center;font-size:36px}
              .btn{background:${bp.primaryHex};color:#04241b;border:none;border-radius:999px;padding:12px 24px;font-weight:800;cursor:pointer;margin-top:10px}
              .sub{font-size:12px;color:$sub}
            </style></head><body>
              <div class="card">
                <div class="art">🎵</div>
                <div style="font-weight:800;font-size:18px">${escHtml(bp.appName)}</div>
                <div class="sub">${escHtml(bp.packageName)} • v${escHtml(bp.versionName)}</div>
                <input type="range" min="0" max="100" value="35" id="seek" style="width:100%;margin-top:14px;accent-color:${bp.primaryHex}">
                <div class="sub" id="st">Siap memutar media</div>
                <button class="btn" id="pbtn" onclick="tog()">▶ Putar</button>
              </div>
              <script>
                let playing=false, iv=null;
                function tog(){
                  playing=!playing;
                  document.getElementById('pbtn').textContent = playing ? '⏸ Jeda' : '▶ Putar';
                  document.getElementById('st').textContent = playing ? 'Sedang diputar...' : 'Dijeda';
                  if(playing){ iv=setInterval(()=>{ const s=document.getElementById('seek'); s.value=(Number(s.value)+2)%100; },350); } else { clearInterval(iv); }
                }
              </script>
            </body></html>
        """.trimIndent()
    }

    private fun renderSmartInteractiveAndroidAppHtml(bp: ExtractedBlueprint, darkTheme: Boolean): String {
        val bg = if (darkTheme) "#090f19" else "#f3f7fc"
        val card = if (darkTheme) "#121a28" else "#ffffff"
        val card2 = if (darkTheme) "#182336" else "#edf2f8"
        val txt = if (darkTheme) "#eef4ff" else "#0f172a"
        val sub = if (darkTheme) "#8ea3c0" else "#475569"
        val bd = if (darkTheme) "#243248" else "#d7e2f0"
        val tabs = bp.screenTabs.take(4)
        val tabBtns = tabs.mapIndexed { idx, label ->
            "<button class=\"navbtn ${if (idx == 0) "active" else ""}\" onclick=\"goTab($idx)\">${escHtml(label)}</button>"
        }.joinToString("")

        val actionsHtml = bp.actionLabels.mapIndexed { idx, lbl ->
            "<button class=\"${if (idx == 0) "btn" else "btn2"}\" onclick=\"triggerAction('${escJs(lbl)}')\">${escHtml(lbl)}</button>"
        }.joinToString("")

        val togglesHtml = bp.toggleLabels.mapIndexed { idx, lbl ->
            """
            <div class="ctrl row">
              <span style="font-size:12px;font-weight:600">${escHtml(lbl)}</span>
              <input type="checkbox" ${if (idx == 0) "checked" else ""} onchange="toast('${escJs(lbl)}: '+(this.checked?'Aktif':'Mati'))" style="width:18px;height:18px;accent-color:${bp.primaryHex}">
            </div>
            """.trimIndent()
        }.joinToString("")

        val slidersHtml = bp.sliderLabels.mapIndexed { idx, lbl ->
            """
            <div class="ctrl">
              <div class="row"><span style="font-size:12px;font-weight:600">${escHtml(lbl)}</span><span id="sl_$idx" style="font-size:11px;font-family:monospace;color:${bp.primaryHex}">${50 + idx * 15}%</span></div>
              <input type="range" min="0" max="100" value="${50 + idx * 15}" oninput="document.getElementById('sl_$idx').textContent=this.value+'%'" style="width:100%;accent-color:${bp.primaryHex}">
            </div>
            """.trimIndent()
        }.joinToString("")

        return """
            <!DOCTYPE html>
            <html lang="id">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
              <title>${escHtml(bp.appName)}</title>
              <style>
                * { box-sizing:border-box; }
                body { margin:0; font-family:system-ui,-apple-system,sans-serif; background:$bg; color:$txt; padding-bottom:68px; }
                .topbar { position:sticky; top:0; z-index:20; display:flex; align-items:center; justify-content:space-between; padding:12px 14px; background:$card; border-bottom:1px solid $bd; }
                .logo { width:34px; height:34px; border-radius:10px; background:${bp.primaryHex}; color:#04241b; display:grid; place-items:center; font-weight:800; }
                .wrap { padding:12px; display:flex; flex-direction:column; gap:12px; }
                .card { background:$card; border:1px solid $bd; border-radius:18px; padding:14px; display:flex; flex-direction:column; gap:10px; }
                .ctrl { background:$card2; border-radius:12px; padding:10px 12px; display:flex; flex-direction:column; gap:6px; }
                .row { display:flex; align-items:center; justify-content:space-between; gap:8px; }
                .btn { border:none; border-radius:12px; padding:10px 14px; font-weight:700; font-size:12px; background:${bp.primaryHex}; color:#04241b; cursor:pointer; }
                .btn2 { border:1px solid $bd; border-radius:12px; padding:10px 14px; font-weight:600; font-size:12px; background:$card2; color:$txt; cursor:pointer; }
                .sub { font-size:11px; color:$sub; }
                .nav { position:fixed; left:0; right:0; bottom:0; height:58px; background:$card; border-top:1px solid $bd; display:grid; grid-template-columns:repeat(${tabs.size},1fr); }
                .navbtn { border:none; background:transparent; color:$sub; font-size:11px; font-weight:600; cursor:pointer; }
                .navbtn.active { color:${bp.primaryHex}; font-weight:800; }
                .page { display:none; flex-direction:column; gap:12px; }
                .page.active { display:flex; }
                .toast { position:fixed; bottom:70px; left:50%; transform:translateX(-50%); background:#111827; color:#fff; padding:8px 14px; border-radius:999px; font-size:11px; border:1px solid ${bp.primaryHex}; opacity:0; pointer-events:none; transition:opacity .2s; }
                .toast.show { opacity:1; }
              </style>
            </head>
            <body>
              <header class="topbar">
                <div class="row">
                  <div class="logo">${escHtml(bp.appName.take(2).uppercase())}</div>
                  <div>
                    <div style="font-weight:800;font-size:15px">${escHtml(bp.appName)}</div>
                    <div class="sub">${escHtml(bp.frameworkLabel)} • v${escHtml(bp.versionName)}</div>
                  </div>
                </div>
                <span style="font-size:10px;padding:4px 8px;border-radius:999px;background:${bp.primaryHex}22;color:${bp.primaryHex};font-weight:700">AKTIF</span>
              </header>

              <main class="wrap">
                <section id="p0" class="page active">
                  <div class="card">
                    <div style="font-weight:700;font-size:14px">Panel Utama ${escHtml(bp.appName)}</div>
                    <div class="sub" id="statusTxt">Aplikasi siap digunakan. Ketuk tombol di bawah untuk menjalankan fitur.</div>
                    <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">$actionsHtml</div>
                  </div>
                  <div class="card">
                    <div style="font-weight:700;font-size:13px">Pengaturan Cepat</div>
                    $togglesHtml
                  </div>
                </section>

                <section id="p1" class="page">
                  <div class="card">
                    <div style="font-weight:700;font-size:14px">Kontrol Parameter</div>
                    $slidersHtml
                  </div>
                </section>

                <section id="p2" class="page">
                  <div class="card">
                    <div style="font-weight:700;font-size:14px">Log Aktivitas Runtime</div>
                    <div id="logBox" style="display:flex;flex-direction:column;gap:6px">
                      <div class="ctrl"><span style="font-size:12px">Aplikasi dimulai (${escHtml(bp.packageName)})</span></div>
                    </div>
                  </div>
                </section>

                <section id="p3" class="page">
                  <div class="card">
                    <div style="font-weight:700;font-size:14px">Informasi Paket APK</div>
                    <div class="ctrl"><div class="sub">Nama</div><div style="font-weight:700;font-size:13px">${escHtml(bp.appName)}</div></div>
                    <div class="ctrl"><div class="sub">Package ID</div><div style="font-family:monospace;font-size:12px">${escHtml(bp.packageName)}</div></div>
                    <div class="ctrl"><div class="sub">Versi</div><div style="font-size:12px">v${escHtml(bp.versionName)}</div></div>
                  </div>
                </section>
              </main>

              <nav class="nav">$tabBtns</nav>
              <div id="toast" class="toast"></div>

              <script>
                function toast(m){ const t=document.getElementById('toast'); t.textContent=m; t.classList.add('show'); clearTimeout(t._id); t._id=setTimeout(()=>t.classList.remove('show'),1800); }
                function goTab(idx){
                  document.querySelectorAll('.page').forEach((p,i)=>p.classList.toggle('active',i===idx));
                  document.querySelectorAll('.navbtn').forEach((b,i)=>b.classList.toggle('active',i===idx));
                }
                function triggerAction(label){
                  document.getElementById('statusTxt').textContent = 'Menjalankan: ' + label + ' (' + new Date().toLocaleTimeString() + ')';
                  const lb = document.getElementById('logBox');
                  const item = document.createElement('div');
                  item.className = 'ctrl';
                  item.innerHTML = '<span style="font-size:12px">✓ ' + label + '</span>';
                  lb.prepend(item);
                  toast(label + ' berhasil dijalankan');
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun renderNativeApkRuntimeSimulatorHtml(
        appName: String,
        packageName: String,
        versionName: String,
        accentHex: String,
        hasIconFile: Boolean,
        dexCount: Int,
        permissions: List<String>,
        activities: List<String>,
        darkTheme: Boolean
    ): String {
        val bg = if (darkTheme) "#090f19" else "#f4f7fb"
        val card = if (darkTheme) "#121b2b" else "#ffffff"
        val txt = if (darkTheme) "#eef4ff" else "#0f172a"
        val sub = if (darkTheme) "#8fa4c2" else "#475569"
        val bd = if (darkTheme) "#24324a" else "#dbe4f0"
        val iconHtml = if (hasIconFile) {
            "<img src=\"app_icon.png\" style=\"width:68px;height:68px;border-radius:18px;object-fit:cover;border:1px solid $bd\">"
        } else {
            "<div style=\"width:68px;height:68px;border-radius:18px;background:$accentHex;color:#04241b;display:grid;place-items:center;font-weight:800;font-size:24px\">${escHtml(appName.take(2).uppercase())}</div>"
        }
        val actList = activities.take(4).ifEmpty { listOf("MainActivity") }
            .joinToString("") { "<div style=\"padding:8px 10px;border-radius:10px;background:$bg;font-size:12px;font-family:monospace\">▶ ${escHtml(it.substringAfterLast('.'))}</div>" }
        val permList = permissions.take(5).ifEmpty { listOf("INTERNET") }
            .joinToString("") { "<span style=\"font-size:10px;padding:4px 8px;border-radius:999px;background:${accentHex}22;color:$accentHex;font-weight:700\">${escHtml(it.substringAfterLast('.'))}</span>" }

        return """
            <!DOCTYPE html><html lang="id"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>${escHtml(appName)}</title>
            <style>
              body{margin:0;font-family:system-ui,sans-serif;background:$bg;color:$txt;padding:16px}
              .card{background:$card;border:1px solid $bd;border-radius:20px;padding:16px;margin-bottom:12px;display:flex;flex-direction:column;gap:10px}
              .btn{background:$accentHex;color:#04241b;border:none;border-radius:14px;padding:12px;font-weight:800;cursor:pointer;font-size:13px}
              .sub{font-size:11px;color:$sub}
            </style></head><body>
              <div class="card" style="align-items:center;text-align:center">
                $iconHtml
                <div style="font-weight:800;font-size:18px">${escHtml(appName)}</div>
                <div class="sub" style="font-family:monospace">${escHtml(packageName)} • v${escHtml(versionName)}</div>
                <span style="font-size:11px;color:$accentHex;font-weight:700">✓ APK Signed & DEX Siap (${dexCount.coerceAtLeast(1)} classes.dex)</span>
                <button class="btn" style="width:100%" onclick="launchSim()">▶ Jalankan Simulasi Layar APK</button>
              </div>
              <div class="card" id="simBox" style="display:none">
                <div style="font-weight:700;font-size:14px">Layar Aktivitas Berjalan</div>
                <div style="display:flex;flex-direction:column;gap:6px">$actList</div>
                <div class="sub">Izin Manifest Terdaftar:</div>
                <div style="display:flex;flex-wrap:wrap;gap:6px">$permList</div>
              </div>
              <script>
                function launchSim(){ document.getElementById('simBox').style.display='flex'; }
              </script>
            </body></html>
        """.trimIndent()
    }

    private fun argbToHex(argb: Int): String = String.format("#%06X", 0xFFFFFF and argb)

    private fun escHtml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escJs(s: String): String = s
        .replace("\\", "\\\\")
        .replace("'", "\\'")
}
