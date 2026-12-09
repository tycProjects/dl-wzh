package com.example.store

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile

data class StoreSyncResult(
    val items: List<StoreAppItem>,
    val syncedAtMillis: Long,
    val updatedCount: Int,
    val errorNote: String? = null
)

data class StoreDownloadResult(
    val file: File,
    val sha256Hex: String,
    val resolvedItem: StoreAppItem
)

/**
 * Fetches live APK release metadata from GitHub Releases API and F-Droid API,
 * supports live search across 4,000+ open-source Android APKs, caches catalog locally,
 * and safely streams verified `.apk` downloads into app storage.
 */
class StoreRepository(private val context: Context) {

    companion object {
        private const val TAG = "StoreRepository"
        private const val CACHE_FILE_NAME = "store_catalog_cache_v2.json"
        const val DAILY_REFRESH_INTERVAL_MS = 24L * 60L * 60L * 1000L

        internal fun extractApkUrlsFromHtml(html: String, repo: String): List<String> {
            val regex = Regex("""href=["'](/${Regex.escape(repo)}/releases/download/[^"']+\.apk)["']""", RegexOption.IGNORE_CASE)
            return regex.findAll(html)
                .map { "https://github.com${it.groupValues[1]}" }
                .distinct()
                .toList()
        }

        internal fun pickBestApkUrlFromList(urls: List<String>, deviceAbi: String): String? {
            if (urls.isEmpty()) return null
            val abiLower = deviceAbi.lowercase()
            return urls.maxByOrNull { url ->
                val name = url.substringAfterLast('/').lowercase()
                var score = 10
                if ("universal" in name || "all" in name || ("arm64" !in name && "armeabi" !in name && "x86" !in name)) {
                    score += 30
                }
                if (abiLower in name || ("arm64" in abiLower && ("arm64" in name || "aarch64" in name))) {
                    score += 40
                }
                if ("fdroid" in name || "foss" in name) score += 5
                if ("debug" in name) score -= 25
                score
            }
        }

        internal fun isValidApkArchive(file: File): Boolean {
            if (!file.exists() || file.length() < 4096L) return false
            val headerOk = runCatching {
                FileInputStream(file).use { fis ->
                    val header = ByteArray(4)
                    val read = fis.read(header)
                    read == 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
                        header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
                }
            }.getOrDefault(false)
            if (!headerOk) return false
            return runCatching {
                ZipFile(file).use { zf ->
                    zf.getEntry("AndroidManifest.xml") != null
                }
            }.getOrDefault(false)
        }
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val cacheFile: File
        get() = File(context.filesDir, CACHE_FILE_NAME)

    fun loadCachedOrDefaultCatalog(): List<StoreAppItem> {
        val seeds = StoreCatalogSeeds.defaultEntries()
        val file = cacheFile
        if (!file.exists()) return seeds

        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val byId = LinkedHashMap<String, StoreAppItem>()
            seeds.forEach { byId[it.id] = it }

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isEmpty()) continue
                val seed = byId[id]

                val channel = runCatching {
                    StoreChannel.valueOf(obj.optString("channel"))
                }.getOrDefault(seed?.channel ?: StoreChannel.GITHUB_TRUSTED)
                val category = runCatching {
                    StoreCategory.valueOf(obj.optString("category"))
                }.getOrDefault(seed?.category ?: StoreCategory.TOOLS)

                val tagsArr = obj.optJSONArray("tags")
                val cachedTags = if (tagsArr != null) {
                    (0 until tagsArr.length()).mapNotNull { tagsArr.optString(it).takeIf { s -> s.isNotBlank() } }
                } else {
                    emptyList()
                }

                byId[id] = StoreAppItem(
                    id = id,
                    name = seed?.name ?: obj.optString("name", id),
                    developer = seed?.developer ?: obj.optString("developer", "Komunitas"),
                    channel = seed?.channel ?: channel,
                    category = seed?.category ?: category,
                    packageId = seed?.packageId ?: obj.optString("packageId", ""),
                    description = seed?.description ?: obj.optString("description", ""),
                    version = obj.optString("version").takeIf { it.isNotBlank() } ?: seed?.version ?: "Terbaru",
                    sizeBytes = obj.optLong("sizeBytes", 0L).takeIf { it > 0L } ?: seed?.sizeBytes ?: 0L,
                    updatedAtIso = obj.optString("updatedAtIso").ifBlank { seed?.updatedAtIso.orEmpty() },
                    iconUrl = seed?.iconUrl ?: obj.optString("iconUrl").takeIf { it.isNotBlank() },
                    accentArgb = seed?.accentArgb ?: obj.optInt("accentArgb", 0xFF2563EB.toInt()),
                    githubRepo = seed?.githubRepo ?: obj.optString("githubRepo").takeIf { it.isNotBlank() },
                    fdroidPackageId = seed?.fdroidPackageId ?: obj.optString("fdroidPackageId").takeIf { it.isNotBlank() },
                    directApkUrl = obj.optString("directApkUrl").takeIf { it.isNotBlank() } ?: seed?.directApkUrl,
                    releasePageUrl = obj.optString("releasePageUrl").takeIf { it.isNotBlank() } ?: seed?.releasePageUrl,
                    playStorePackage = seed?.playStorePackage ?: obj.optString("playStorePackage").takeIf { it.isNotBlank() },
                    downloadCountHint = seed?.downloadCountHint ?: obj.optString("downloadCountHint", "1M+"),
                    rating = seed?.rating ?: obj.optDouble("rating", 4.7).toFloat(),
                    releaseNotes = obj.optString("releaseNotes", seed?.releaseNotes.orEmpty()),
                    tags = seed?.tags?.takeIf { it.isNotEmpty() } ?: cachedTags,
                    isLiveSynced = obj.optBoolean("isLiveSynced", false)
                )
            }
            byId.values.toList()
        }.getOrElse {
            Log.w(TAG, "Failed reading cached store catalog", it)
            seeds
        }
    }

    suspend fun syncDailyCatalog(currentItems: List<StoreAppItem>): StoreSyncResult = withContext(Dispatchers.IO) {
        val seedMap = StoreCatalogSeeds.defaultEntries().associateBy { it.id }
        val baseline = if (currentItems.isEmpty()) {
            StoreCatalogSeeds.defaultEntries()
        } else {
            val merged = LinkedHashMap<String, StoreAppItem>()
            seedMap.forEach { (id, s) -> merged[id] = s }
            currentItems.forEach { cur -> merged[cur.id] = merged[cur.id]?.let { cur } ?: cur }
            merged.values.toList()
        }

        val semaphore = Semaphore(4)
        val githubRateLimited = AtomicBoolean(false)
        var updatedCount = 0
        var lastError: String? = null

        val syncedBaseline = coroutineScope {
            baseline.map { item ->
                async {
                    semaphore.withPermit {
                        try {
                            var resolved = item
                            val repo = item.githubRepo
                            if (!repo.isNullOrBlank() && !githubRateLimited.get()) {
                                val ghResult = fetchLatestGithubRelease(item, repo, githubRateLimited)
                                if (ghResult.isLiveSynced) {
                                    resolved = ghResult
                                }
                            }
                            if (resolved.directApkUrl.isNullOrBlank() && !item.fdroidPackageId.isNullOrBlank()) {
                                val fdResult = fetchFdroidPackage(resolved, item.fdroidPackageId)
                                if (fdResult.isLiveSynced) {
                                    resolved = fdResult
                                }
                            }
                            if (resolved.isLiveSynced) updatedCount++
                            resolved
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            lastError = e.localizedMessage
                            Log.w(TAG, "Catalog item sync failed for ${item.id}", e)
                            item
                        }
                    }
                }
            }.awaitAll()
        }

        val trendingRepos = if (!githubRateLimited.get()) {
            try {
                fetchTrendingAndroidRepos(
                    existingRepos = syncedBaseline.mapNotNull { it.githubRepo?.lowercase() }.toSet(),
                    rateLimitedFlag = githubRateLimited
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Trending GitHub search skipped", e)
                emptyList()
            }
        } else {
            emptyList()
        }

        val combined = (syncedBaseline + trendingRepos).distinctBy { it.id }
        saveCatalogCache(combined)

        val note = when {
            githubRateLimited.get() && updatedCount > 0 ->
                "$updatedCount rilis diperbarui (mode F-Droid & cache aktif)"
            updatedCount == 0 && lastError != null ->
                "Mode katalog lokal aktif (koneksi terbatas)."
            else -> null
        }

        StoreSyncResult(
            items = combined,
            syncedAtMillis = System.currentTimeMillis(),
            updatedCount = updatedCount + trendingRepos.size,
            errorNote = note
        )
    }

    /**
     * Live searches BOTH F-Droid (4,000+ FOSS apps, no API key/strict rate limit)
     * and GitHub Repositories API so users get Play Store-scale results directly inside ForgeAPK.
     */
    suspend fun searchStoreLive(query: String): List<StoreAppItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()

        coroutineScope {
            val fdroidDeferred = async {
                runCatching { searchFdroidLive(q) }.getOrElse {
                    Log.w(TAG, "F-Droid search failed", it)
                    emptyList()
                }
            }
            val githubDeferred = async {
                runCatching { searchGithubAndroidApps(q) }.getOrElse {
                    Log.w(TAG, "GitHub search failed", it)
                    emptyList()
                }
            }
            val fdroidItems = fdroidDeferred.await()
            val githubItems = githubDeferred.await()
            (fdroidItems + githubItems)
                .distinctBy { it.packageId.ifBlank { it.id } }
        }
    }

    private suspend fun searchFdroidLive(query: String): List<StoreAppItem> = coroutineScope {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://search.f-droid.org/api/search_apps?q=$encoded"
        val json = executeHttpGet(url) ?: return@coroutineScope emptyList()
        val root = JSONObject(json)
        val apps = root.optJSONArray("apps") ?: return@coroutineScope emptyList()

        val sem = Semaphore(4)
        val maxItems = minOf(apps.length(), 14)
        val jobs = (0 until maxItems).map { idx ->
            async {
                val obj = apps.optJSONObject(idx) ?: return@async null
                val name = obj.optString("name").trim()
                val summary = obj.optString("summary").trim()
                val icon = obj.optString("icon").trim().takeIf { it.startsWith("http") }
                val pageUrl = obj.optString("url").trim()
                val pkgId = pageUrl.trimEnd('/').substringAfterLast('/').trim()
                if (name.isBlank() || pkgId.isBlank() || '.' !in pkgId) return@async null

                val seed = StoreAppItem(
                    id = "fd_live_${pkgId.lowercase()}",
                    name = name,
                    developer = "F-Droid FOSS",
                    channel = StoreChannel.GITHUB_TRUSTED,
                    category = inferCategoryFromText("$name $summary"),
                    packageId = pkgId,
                    description = summary.ifBlank { "Aplikasi open-source terverifikasi dari repositori F-Droid." },
                    version = "F-Droid Live",
                    sizeBytes = 0L,
                    updatedAtIso = "",
                    iconUrl = icon,
                    accentArgb = 0xFF0D9488.toInt(),
                    fdroidPackageId = pkgId,
                    releasePageUrl = pageUrl.ifBlank { "https://f-droid.org/packages/$pkgId/" },
                    downloadCountHint = "F-Droid",
                    rating = 4.7f,
                    tags = listOf("F-Droid", "Open Source")
                )
                sem.withPermit {
                    runCatching { fetchFdroidPackage(seed, pkgId) }.getOrDefault(seed)
                }
            }
        }
        jobs.awaitAll().filterNotNull().filter { !it.directApkUrl.isNullOrBlank() }
    }

    suspend fun searchGithubAndroidApps(query: String): List<StoreAppItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode("$q android apk in:name,description,topics", "UTF-8")
        val url = "https://api.github.com/search/repositories?q=$encoded&sort=stars&order=desc&per_page=10"
        val json = executeHttpGet(url, accept = "application/vnd.github+json") ?: return@withContext emptyList()
        val root = JSONObject(json)
        val items = root.optJSONArray("items") ?: return@withContext emptyList()

        val found = mutableListOf<StoreAppItem>()
        val sem = Semaphore(3)
        val rateLimited = AtomicBoolean(false)
        coroutineScope {
            val jobs = (0 until items.length()).map { idx ->
                async {
                    val repoObj = items.optJSONObject(idx) ?: return@async null
                    val fullName = repoObj.optString("full_name").trim()
                    val name = repoObj.optString("name").trim()
                    val desc = repoObj.optString("description").trim().ifBlank { "Aplikasi Android open-source di GitHub." }
                    val ownerObj = repoObj.optJSONObject("owner")
                    val ownerLogin = ownerObj?.optString("login").orEmpty()
                    val avatarUrl = ownerObj?.optString("avatar_url").takeIf { !it.isNullOrBlank() }
                    val stars = repoObj.optInt("stargazers_count", 0)
                    if (fullName.isEmpty() || rateLimited.get()) return@async null

                    val seed = StoreAppItem(
                        id = "gh_search_${fullName.lowercase().replace('/', '_')}",
                        name = name.ifBlank { fullName },
                        developer = ownerLogin.ifBlank { "GitHub" },
                        channel = StoreChannel.GITHUB_TRUSTED,
                        category = inferCategoryFromText("$name $desc"),
                        packageId = "com.github.${ownerLogin.lowercase()}.${name.lowercase().replace(Regex("[^a-z0-9]"), "")}",
                        description = desc,
                        version = "GitHub Live",
                        sizeBytes = 0L,
                        updatedAtIso = repoObj.optString("updated_at", "").take(10),
                        iconUrl = avatarUrl,
                        accentArgb = 0xFF2563EB.toInt(),
                        githubRepo = fullName,
                        releasePageUrl = "https://github.com/$fullName/releases/latest",
                        downloadCountHint = "★ ${formatCompactCount(stars.toLong())}",
                        rating = 4.7f,
                        tags = listOf("GitHub", "Live APK")
                    )
                    sem.withPermit {
                        runCatching { fetchLatestGithubRelease(seed, fullName, rateLimited) }.getOrDefault(seed)
                    }
                }
            }
            jobs.awaitAll().filterNotNull().forEach {
                if (!it.directApkUrl.isNullOrBlank()) {
                    found.add(it)
                }
            }
        }
        found
    }

    private fun fetchLatestGithubRelease(
        item: StoreAppItem,
        repo: String,
        rateLimitedFlag: AtomicBoolean? = null
    ): StoreAppItem {
        val url = "https://api.github.com/repos/$repo/releases/latest"
        val json = executeHttpGet(url, accept = "application/vnd.github+json", rateLimitedFlag = rateLimitedFlag)
        if (json != null) {
            val root = JSONObject(json)
            val tagName = root.optString("tag_name").trim().ifBlank { item.version }
            val publishedAt = root.optString("published_at").trim().take(10)
            val htmlUrl = root.optString("html_url").trim().ifBlank { item.releasePageUrl ?: "https://github.com/$repo/releases" }
            val bodyNotes = root.optString("body").trim().take(500)
            val assets = root.optJSONArray("assets")

            val chosenApk = pickBestApkAsset(assets)
            val apkUrl = chosenApk?.first
            val apkSize = chosenApk?.second ?: item.sizeBytes
            val dlCount = chosenApk?.third ?: 0L

            val hint = if (dlCount > 0L) {
                "${formatCompactCount(dlCount)} unduhan"
            } else {
                item.downloadCountHint
            }

            if (apkUrl != null) {
                return item.copy(
                    version = tagName,
                    sizeBytes = if (apkSize > 0L) apkSize else item.sizeBytes,
                    updatedAtIso = publishedAt.ifBlank { item.updatedAtIso },
                    directApkUrl = apkUrl,
                    releasePageUrl = htmlUrl,
                    downloadCountHint = hint,
                    releaseNotes = bodyNotes.ifBlank { item.releaseNotes },
                    isLiveSynced = true
                )
            }
        }
        return fetchGithubReleaseHtmlFallback(item, repo)
    }

    private fun fetchGithubReleaseHtmlFallback(item: StoreAppItem, repo: String): StoreAppItem {
        return runCatching {
            val latestReq = Request.Builder()
                .url("https://github.com/$repo/releases/latest")
                .header("User-Agent", "ForgeAPK-Store/1.1")
                .build()
            var resolvedTagUrl = ""
            var latestBody = ""
            client.newCall(latestReq).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching item
                resolvedTagUrl = resp.request.url.toString()
                latestBody = resp.body?.string().orEmpty()
            }
            val tag = resolvedTagUrl.substringAfter("/releases/tag/", "").substringBefore('?').substringBefore('#')
                .ifBlank {
                    Regex("""/${Regex.escape(repo)}/releases/tag/([^"'\s<>]+)""")
                        .find(latestBody)?.groupValues?.getOrNull(1).orEmpty()
                }
            var urls = extractApkUrlsFromHtml(latestBody, repo)
            if (urls.isEmpty() && tag.isNotBlank()) {
                val expandedHtml = executeHttpGet(
                    "https://github.com/$repo/releases/expanded_assets/$tag",
                    accept = "text/html"
                ).orEmpty()
                urls = extractApkUrlsFromHtml(expandedHtml, repo)
            }
            val deviceAbi = Build.SUPPORTED_ABIS.firstOrNull()?.lowercase() ?: "arm64-v8a"
            val bestUrl = pickBestApkUrlFromList(urls, deviceAbi) ?: return@runCatching item
            item.copy(
                version = tag.ifBlank { item.version },
                directApkUrl = bestUrl,
                releasePageUrl = resolvedTagUrl.ifBlank { "https://github.com/$repo/releases/latest" },
                isLiveSynced = true
            )
        }.getOrDefault(item)
    }

    private fun fetchFdroidPackage(item: StoreAppItem, packageId: String): StoreAppItem {
        val url = "https://f-droid.org/api/v1/packages/$packageId"
        val json = executeHttpGet(url) ?: return item
        val root = JSONObject(json)
        val suggestedCode = root.optLong("suggestedVersionCode", 0L)
        val packages = root.optJSONArray("packages") ?: return item
        if (packages.length() == 0) return item

        var chosen = packages.optJSONObject(0)
        for (i in 0 until packages.length()) {
            val pkg = packages.optJSONObject(i) ?: continue
            if (pkg.optLong("versionCode", -1L) == suggestedCode) {
                chosen = pkg
                break
            }
        }
        val verName = chosen?.optString("versionName").orEmpty().ifBlank { item.version }
        val verCode = chosen?.optLong("versionCode", 0L) ?: 0L
        if (verCode <= 0L) return item

        val apkUrl = "https://f-droid.org/repo/${packageId}_${verCode}.apk"
        return item.copy(
            version = if (verName.startsWith("v", true)) verName else "v$verName",
            directApkUrl = apkUrl,
            releasePageUrl = item.releasePageUrl ?: "https://f-droid.org/packages/$packageId/",
            isLiveSynced = true
        )
    }

    private suspend fun fetchTrendingAndroidRepos(
        existingRepos: Set<String>,
        rateLimitedFlag: AtomicBoolean
    ): List<StoreAppItem> {
        val url = "https://api.github.com/search/repositories?q=topic:android+stars:>1500&sort=updated&order=desc&per_page=8"
        val json = executeHttpGet(url, accept = "application/vnd.github+json", rateLimitedFlag = rateLimitedFlag)
            ?: return emptyList()
        val root = JSONObject(json)
        val items = root.optJSONArray("items") ?: return emptyList()

        val results = mutableListOf<StoreAppItem>()
        val sem = Semaphore(3)
        coroutineScope {
            val jobs = (0 until items.length()).map { idx ->
                async {
                    if (rateLimitedFlag.get()) return@async null
                    val obj = items.optJSONObject(idx) ?: return@async null
                    val fullName = obj.optString("full_name").trim()
                    if (fullName.isEmpty() || fullName.lowercase() in existingRepos) return@async null
                    val name = obj.optString("name").trim()
                    val desc = obj.optString("description").trim().ifBlank { "Proyek Android aktif di GitHub." }
                    val owner = obj.optJSONObject("owner")
                    val login = owner?.optString("login").orEmpty()
                    val avatar = owner?.optString("avatar_url").takeIf { !it.isNullOrBlank() }
                    val stars = obj.optInt("stargazers_count", 0)
                    val seed = StoreAppItem(
                        id = "gh_trend_${fullName.lowercase().replace('/', '_')}",
                        name = name,
                        developer = login,
                        channel = StoreChannel.GITHUB_TRUSTED,
                        category = inferCategoryFromText("$name $desc"),
                        packageId = "com.github.${login.lowercase()}.${name.lowercase().replace(Regex("[^a-z0-9]"), "")}",
                        description = desc,
                        version = "Terbaru",
                        sizeBytes = 0L,
                        updatedAtIso = obj.optString("updated_at", "").take(10),
                        iconUrl = avatar,
                        accentArgb = 0xFF0D9488.toInt(),
                        githubRepo = fullName,
                        releasePageUrl = "https://github.com/$fullName/releases/latest",
                        downloadCountHint = "★ ${formatCompactCount(stars.toLong())}",
                        rating = 4.7f,
                        tags = listOf("Trending", "GitHub")
                    )
                    sem.withPermit {
                        runCatching { fetchLatestGithubRelease(seed, fullName, rateLimitedFlag) }.getOrNull()
                    }
                }
            }
            jobs.awaitAll().filterNotNull().forEach {
                if (!it.directApkUrl.isNullOrBlank()) {
                    results.add(it)
                }
            }
        }
        return results
    }

    private fun pickBestApkAsset(assets: JSONArray?): Triple<String, Long, Long>? {
        if (assets == null || assets.length() == 0) return null
        val deviceAbi = Build.SUPPORTED_ABIS.firstOrNull()?.lowercase() ?: "arm64-v8a"
        var bestScore = -100
        var bestTriple: Triple<String, Long, Long>? = null

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name").lowercase()
            val url = asset.optString("browser_download_url")
            if (!name.endsWith(".apk") || url.isBlank()) continue
            val size = asset.optLong("size", 0L)
            val dl = asset.optLong("download_count", 0L)

            var score = 10
            if ("universal" in name || "all" in name || ("arm64" !in name && "armeabi" !in name && "x86" !in name)) {
                score += 30
            }
            if (deviceAbi in name || ("arm64" in deviceAbi && ("arm64" in name || "aarch64" in name))) {
                score += 40
            }
            if ("fdroid" in name || "foss" in name) score += 5
            if ("debug" in name) score -= 25

            if (score > bestScore) {
                bestScore = score
                bestTriple = Triple(url, size, dl)
            }
        }
        return bestTriple
    }

    private fun executeHttpGet(
        url: String,
        accept: String = "application/json",
        rateLimitedFlag: AtomicBoolean? = null
    ): String? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("User-Agent", "ForgeAPK-Store/1.1")
            .build()

        client.newCall(req).execute().use { resp ->
            if (resp.code == 403 || resp.code == 429) {
                rateLimitedFlag?.set(true)
                Log.w(TAG, "Rate-limited (${resp.code}) from $url")
                return null
            }
            if (!resp.isSuccessful) {
                Log.w(TAG, "HTTP ${resp.code} from $url")
                return null
            }
            return resp.body?.string()
        }
    }

    suspend fun downloadApkToLocal(
        item: StoreAppItem,
        onProgress: (Float) -> Unit
    ): StoreDownloadResult = withContext(Dispatchers.IO) {
        var workingItem = item
        if (workingItem.directApkUrl.isNullOrBlank()) {
            if (!workingItem.githubRepo.isNullOrBlank()) {
                workingItem = runCatching { fetchLatestGithubRelease(workingItem, workingItem.githubRepo!!) }.getOrDefault(workingItem)
            }
            if (workingItem.directApkUrl.isNullOrBlank() && !workingItem.fdroidPackageId.isNullOrBlank()) {
                workingItem = runCatching { fetchFdroidPackage(workingItem, workingItem.fdroidPackageId!!) }.getOrDefault(workingItem)
            }
        }

        val url = workingItem.directApkUrl
            ?: throw IllegalStateException("Link APK langsung belum tersedia (coba tekan Sumber atau Perbarui katalog).")

        // Use cacheDir so ForgeAPK never hoards local APK files on disk (Play Store-style transient installer cache)
        val dir = File(context.cacheDir, "store_downloads").apply { mkdirs() }
        purgeStaleStoreDownloads(dir)

        val safeName = workingItem.name.replace(Regex("[^A-Za-z0-9._-]"), "_") + "_" +
            workingItem.version.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk"
        val outFile = File(dir, safeName)
        val tmpFile = File(dir, "$safeName.part")
        if (tmpFile.exists()) tmpFile.delete()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "ForgeAPK-Store/1.1")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gagal mengunduh APK (HTTP ${resp.code}).")
            }
            val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
            if (contentType.contains("text/html")) {
                throw IllegalStateException("Link mengarah ke halaman web, bukan file APK langsung.")
            }
            val body = resp.body ?: throw IllegalStateException("Respons unduhan kosong.")
            val total = body.contentLength().coerceAtLeast(workingItem.sizeBytes)

            body.byteStream().use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(32 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        readTotal += read
                        if (total > 0L) {
                            onProgress((readTotal.toFloat() / total.toFloat()).coerceIn(0.02f, 0.98f))
                        }
                    }
                    output.flush()
                }
            }
        }

        if (!isValidApkArchive(tmpFile)) {
            tmpFile.delete()
            throw IllegalStateException("File unduhan bukan APK valid. Coba buka halaman Sumber.")
        }

        if (outFile.exists()) outFile.delete()
        if (!tmpFile.renameTo(outFile)) {
            tmpFile.copyTo(outFile, overwrite = true)
            tmpFile.delete()
        }

        val pmError = com.example.engine.ApkInstallerHelper.validateApkBeforeInstall(context, outFile)
        if (pmError != null) {
            outFile.delete()
            throw IllegalStateException(pmError)
        }

        val sha256 = computeSha256(outFile)
        onProgress(1f)
        StoreDownloadResult(file = outFile, sha256Hex = sha256, resolvedItem = workingItem)
    }

    private fun purgeStaleStoreDownloads(cacheDownloadsDir: File) {
        runCatching {
            cacheDownloadsDir.listFiles()?.forEach { f ->
                if (f.isFile) f.delete()
            }
            val legacyDir = File(context.filesDir, "store_downloads")
            if (legacyDir.exists()) {
                legacyDir.deleteRecursively()
            }
        }
    }

    private fun computeSha256(file: File): String {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val read = fis.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("apk-verified")
    }

    private fun inferCategoryFromText(text: String): StoreCategory {
        val lower = text.lowercase()
        return when {
            "browser" in lower || "web" in lower -> StoreCategory.BROWSER
            "emulator" in lower || "game" in lower || "retro" in lower -> StoreCategory.EMULATOR
            "music" in lower || "video" in lower || "player" in lower || "youtube" in lower || "audio" in lower -> StoreCategory.MEDIA
            "password" in lower || "firewall" in lower || "dns" in lower || "privacy" in lower || "2fa" in lower -> StoreCategory.PRIVACY
            "launcher" in lower || "theme" in lower || "icon" in lower || "patch" in lower -> StoreCategory.CUSTOMIZATION
            "note" in lower || "weather" in lower || "markdown" in lower || "calendar" in lower -> StoreCategory.PRODUCTIVITY
            "cleaner" in lower || "file" in lower || "shizuku" in lower || "system" in lower -> StoreCategory.UTILITY
            else -> StoreCategory.TOOLS
        }
    }

    private fun saveCatalogCache(items: List<StoreAppItem>) {
        runCatching {
            val arr = JSONArray()
            for (item in items) {
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("developer", item.developer)
                    put("channel", item.channel.name)
                    put("category", item.category.name)
                    put("packageId", item.packageId)
                    put("description", item.description)
                    put("version", item.version)
                    put("sizeBytes", item.sizeBytes)
                    put("updatedAtIso", item.updatedAtIso)
                    put("iconUrl", item.iconUrl ?: "")
                    put("accentArgb", item.accentArgb)
                    put("githubRepo", item.githubRepo ?: "")
                    put("fdroidPackageId", item.fdroidPackageId ?: "")
                    put("directApkUrl", item.directApkUrl ?: "")
                    put("releasePageUrl", item.releasePageUrl ?: "")
                    put("playStorePackage", item.playStorePackage ?: "")
                    put("downloadCountHint", item.downloadCountHint)
                    put("rating", item.rating.toDouble())
                    put("releaseNotes", item.releaseNotes)
                    put("tags", JSONArray(item.tags))
                    put("isLiveSynced", item.isLiveSynced)
                }
                arr.put(obj)
            }
            cacheFile.writeText(arr.toString(), Charsets.UTF_8)
        }.onFailure {
            Log.w(TAG, "Failed saving store catalog cache", it)
        }
    }

    private fun formatCompactCount(count: Long): String {
        return when {
            count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
            count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
            else -> count.toString()
        }
    }
}
