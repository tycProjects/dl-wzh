package com.modwanz.wanzify.data.remote

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.modwanz.wanzify.data.model.DownloadOption
import com.modwanz.wanzify.data.model.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Dynamically extracts real available Audio & Video stream formats, resolutions, bitrates,
 * and file sizes for a YouTube videoId (no dummy/static options).
 * Uses multi-client YouTube Innertube API (with proper client headers) + Invidious + Piped fallbacks.
 */
object YoutubeStreamExtractor {

    private data class CacheEntry(
        val options: List<DownloadOption>,
        val timestampMs: Long
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private const val CACHE_TTL_MS = 10 * 60 * 1000L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val INVIDIOUS_INSTANCES = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://yt.artemislena.eu",
        "https://invidious.perennialte.ch"
    )

    private val PIPED_INSTANCES = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://api.piped.private.coffee"
    )

    fun extractOptions(videoId: String, forceRefresh: Boolean = false): Result<List<DownloadOption>> {
        if (videoId.isBlank()) {
            return Result.failure(IllegalArgumentException("Video ID tidak valid"))
        }

        if (!forceRefresh) {
            val cached = cache[videoId]
            if (cached != null && System.currentTimeMillis() - cached.timestampMs < CACHE_TTL_MS && cached.options.isNotEmpty()) {
                return Result.success(cached.options)
            }
        }

        // 1. Innertube ANDROID_VR (Client 28) — direct stream URLs
        runCatching {
            fetchInnertube(
                videoId = videoId,
                clientHeaderId = "28",
                clientName = "ANDROID_VR",
                clientVersion = "1.60.19",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                extraClientFields = """"deviceMake":"Oculus","deviceModel":"Quest 3","osName":"Android","osVersion":"12L","androidSdkVersion":32"""
            )
        }.onSuccess { opts ->
            if (opts.isNotEmpty()) {
                cache[videoId] = CacheEntry(opts, System.currentTimeMillis())
                return Result.success(opts)
            }
        }

        // 2. Innertube IOS (Client 5)
        runCatching {
            fetchInnertube(
                videoId = videoId,
                clientHeaderId = "5",
                clientName = "IOS",
                clientVersion = "20.10.4",
                userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                extraClientFields = """"deviceMake":"Apple","deviceModel":"iPhone16,2","osName":"iPhone","osVersion":"18.3.2.22D82""""
            )
        }.onSuccess { opts ->
            if (opts.isNotEmpty()) {
                cache[videoId] = CacheEntry(opts, System.currentTimeMillis())
                return Result.success(opts)
            }
        }

        // 3. Innertube TVHTML5_SIMPLY_EMBEDDED_PLAYER (Client 85)
        runCatching {
            fetchInnertube(
                videoId = videoId,
                clientHeaderId = "85",
                clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                clientVersion = "2.0",
                userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
                extraClientFields = "",
                includeThirdParty = true
            )
        }.onSuccess { opts ->
            if (opts.isNotEmpty()) {
                cache[videoId] = CacheEntry(opts, System.currentTimeMillis())
                return Result.success(opts)
            }
        }

        // 4. Innertube ANDROID_TESTSUITE (Client 30)
        runCatching {
            fetchInnertube(
                videoId = videoId,
                clientHeaderId = "30",
                clientName = "ANDROID_TESTSUITE",
                clientVersion = "1.9",
                userAgent = "com.google.android.youtube/1.9 (Linux; U; Android 13) gzip",
                extraClientFields = """"androidSdkVersion":33"""
            )
        }.onSuccess { opts ->
            if (opts.isNotEmpty()) {
                cache[videoId] = CacheEntry(opts, System.currentTimeMillis())
                return Result.success(opts)
            }
        }

        // 5. Fallback: Invidious public API instances
        for (base in INVIDIOUS_INSTANCES) {
            runCatching { fetchFromInvidious(base, videoId) }
                .onSuccess { opts ->
                    if (opts.isNotEmpty()) {
                        cache[videoId] = CacheEntry(opts, System.currentTimeMillis())
                        return Result.success(opts)
                    }
                }
        }

        // 6. Fallback: Piped public API instances
        for (base in PIPED_INSTANCES) {
            runCatching { fetchFromPiped(base, videoId) }
                .onSuccess { opts ->
                    if (opts.isNotEmpty()) {
                        cache[videoId] = CacheEntry(opts, System.currentTimeMillis())
                        return Result.success(opts)
                    }
                }
        }

        return Result.failure(
            IllegalStateException("Stream untuk video ini sedang dibatasi server. Tekan Coba Lagi atau gunakan tab Audius MP3 & MP4.")
        )
    }

    private fun fetchInnertube(
        videoId: String,
        clientHeaderId: String,
        clientName: String,
        clientVersion: String,
        userAgent: String,
        extraClientFields: String,
        includeThirdParty: Boolean = false
    ): List<DownloadOption> {
        val extra = if (extraClientFields.isNotBlank()) ",$extraClientFields" else ""
        val thirdParty = if (includeThirdParty) ""","thirdParty":{"embedUrl":"https://www.youtube.com/watch?v=$videoId"}""" else ""
        val payload = """{"videoId":"$videoId","context":{"client":{"clientName":"$clientName","clientVersion":"$clientVersion","hl":"en","gl":"US"$extra}$thirdParty},"contentCheckOk":true,"racyCheckOk":true}"""

        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", userAgent)
            .header("Content-Type", "application/json")
            .header("X-YouTube-Client-Name", clientHeaderId)
            .header("X-YouTube-Client-Version", clientVersion)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/watch?v=$videoId")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val bodyStr = resp.body?.string().orEmpty()
            if (bodyStr.isBlank()) throw IllegalStateException("Empty body")

            val root = JsonParser.parseString(bodyStr).asJsonObject
            val streamingData = root.getAsJsonObject("streamingData")
                ?: throw IllegalStateException("No streamingData")

            val durationSec = root.getAsJsonObject("videoDetails")
                ?.get("lengthSeconds")?.asString?.toLongOrNull() ?: 0L

            val progressiveFormats = mutableListOf<JsonObject>()
            streamingData.getAsJsonArray("formats")?.forEach { el ->
                if (el.isJsonObject) progressiveFormats.add(el.asJsonObject)
            }

            val adaptiveFormats = mutableListOf<JsonObject>()
            streamingData.getAsJsonArray("adaptiveFormats")?.forEach { el ->
                if (el.isJsonObject) adaptiveFormats.add(el.asJsonObject)
            }

            return buildOptionsFromInnertube(progressiveFormats, adaptiveFormats, durationSec)
        }
    }

    private fun buildOptionsFromInnertube(
        progressive: List<JsonObject>,
        adaptive: List<JsonObject>,
        durationSec: Long
    ): List<DownloadOption> {
        val audioByKbps = linkedMapOf<Int, DownloadOption>()
        var bestM4aAudioUrl = ""
        var bestM4aAudioBytes = 0L
        var bestM4aBitrate = 0

        adaptive.forEach { obj ->
            val url = obj.get("url")?.asString.orEmpty()
            if (url.isBlank()) return@forEach
            val mime = obj.get("mimeType")?.asString.orEmpty().lowercase()
            if (!mime.startsWith("audio/")) return@forEach

            val bitrate = obj.get("averageBitrate")?.asInt
                ?: obj.get("bitrate")?.asInt ?: 0
            val kbps = (bitrate / 1000).coerceAtLeast(32)
            val bucketKbps = normalizeAudioKbps(kbps)
            val sizeBytes = resolveBytes(obj, bitrate, durationSec)
            val isM4a = mime.contains("mp4") || mime.contains("m4a")
            val formatLabel = if (isM4a) "M4A" else "WEBM"

            if (isM4a && bitrate >= bestM4aBitrate) {
                bestM4aBitrate = bitrate
                bestM4aAudioUrl = url
                bestM4aAudioBytes = sizeBytes
            }

            val existing = audioByKbps[bucketKbps]
            if (existing == null || (isM4a && existing.format != "M4A")) {
                audioByKbps[bucketKbps] = DownloadOption(
                    format = formatLabel,
                    quality = "${bucketKbps}kbps",
                    mediaType = MediaType.AUDIO,
                    downloadUrl = url,
                    estimatedBytes = sizeBytes
                )
            }
        }

        val videoByHeight = linkedMapOf<Int, DownloadOption>()
        progressive.forEach { obj ->
            val url = obj.get("url")?.asString.orEmpty()
            if (url.isBlank()) return@forEach
            val mime = obj.get("mimeType")?.asString.orEmpty().lowercase()
            if (!mime.contains("mp4")) return@forEach

            val height = obj.get("height")?.asInt ?: parseHeight(obj.get("qualityLabel")?.asString)
            if (height <= 0) return@forEach
            val bitrate = obj.get("bitrate")?.asInt ?: 0
            val sizeBytes = resolveBytes(obj, bitrate, durationSec)

            videoByHeight[height] = DownloadOption(
                format = "MP4",
                quality = "${height}p",
                mediaType = MediaType.VIDEO,
                downloadUrl = url,
                estimatedBytes = sizeBytes,
                pairedAudioUrl = ""
            )
        }

        if (bestM4aAudioUrl.isNotBlank()) {
            adaptive.forEach { obj ->
                val url = obj.get("url")?.asString.orEmpty()
                if (url.isBlank()) return@forEach
                val mime = obj.get("mimeType")?.asString.orEmpty().lowercase()
                if (!mime.startsWith("video/mp4")) return@forEach

                val height = obj.get("height")?.asInt ?: parseHeight(obj.get("qualityLabel")?.asString)
                if (height !in listOf(144, 240, 360, 480, 720, 1080, 1440, 2160)) return@forEach
                if (videoByHeight.containsKey(height)) return@forEach

                val bitrate = obj.get("averageBitrate")?.asInt ?: obj.get("bitrate")?.asInt ?: 0
                val videoBytes = resolveBytes(obj, bitrate, durationSec)
                val totalEstimated = if (videoBytes > 0L) videoBytes + bestM4aAudioBytes else 0L

                videoByHeight[height] = DownloadOption(
                    format = "MP4",
                    quality = "${height}p",
                    mediaType = MediaType.VIDEO,
                    downloadUrl = url,
                    estimatedBytes = totalEstimated,
                    pairedAudioUrl = bestM4aAudioUrl
                )
            }
        }

        val sortedAudio = audioByKbps.entries.sortedBy { it.key }.map { it.value }
        val sortedVideo = videoByHeight.entries.sortedBy { it.key }.map { it.value }
        return sortedAudio + sortedVideo
    }

    private fun fetchFromInvidious(baseUrl: String, videoId: String): List<DownloadOption> {
        val req = Request.Builder()
            .url("$baseUrl/api/v1/videos/$videoId")
            .header("Accept", "application/json")
            .header("User-Agent", "WANZIFY/2.1.1 (Android)")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val bodyStr = resp.body?.string().orEmpty()
            val root = JsonParser.parseString(bodyStr).asJsonObject
            val durationSec = root.get("lengthSeconds")?.asLong ?: 0L

            val audioByKbps = linkedMapOf<Int, DownloadOption>()
            var bestM4aUrl = ""
            var bestM4aBytes = 0L
            var bestM4aBitrate = 0

            val adaptive = root.getAsJsonArray("adaptiveFormats")
            adaptive?.forEach { el ->
                if (!el.isJsonObject) return@forEach
                val obj = el.asJsonObject
                val url = obj.get("url")?.asString.orEmpty()
                if (url.isBlank()) return@forEach
                val type = obj.get("type")?.asString.orEmpty().lowercase()
                if (!type.startsWith("audio/")) return@forEach

                val bitrate = obj.get("bitrate")?.asString?.toIntOrNull() ?: 0
                val kbps = normalizeAudioKbps((bitrate / 1000).coerceAtLeast(32))
                val cl = obj.get("clen")?.asString?.toLongOrNull() ?: 0L
                val bytes = if (cl > 0L) cl else estimateBytesFromBitrate(bitrate, durationSec)
                val isM4a = type.contains("mp4") || type.contains("m4a")

                if (isM4a && bitrate >= bestM4aBitrate) {
                    bestM4aBitrate = bitrate
                    bestM4aUrl = url
                    bestM4aBytes = bytes
                }

                val existing = audioByKbps[kbps]
                if (existing == null || (isM4a && existing.format != "M4A")) {
                    audioByKbps[kbps] = DownloadOption(
                        format = if (isM4a) "M4A" else "WEBM",
                        quality = "${kbps}kbps",
                        mediaType = MediaType.AUDIO,
                        downloadUrl = url,
                        estimatedBytes = bytes
                    )
                }
            }

            val videoByHeight = linkedMapOf<Int, DownloadOption>()
            root.getAsJsonArray("formatStreams")?.forEach { el ->
                if (!el.isJsonObject) return@forEach
                val obj = el.asJsonObject
                val url = obj.get("url")?.asString.orEmpty()
                if (url.isBlank()) return@forEach
                val type = obj.get("type")?.asString.orEmpty().lowercase()
                if (!type.contains("mp4")) return@forEach

                val height = parseHeight(obj.get("qualityLabel")?.asString)
                if (height <= 0) return@forEach
                val bitrate = obj.get("bitrate")?.asString?.toIntOrNull() ?: 0
                val bytes = estimateBytesFromBitrate(bitrate, durationSec)

                videoByHeight[height] = DownloadOption(
                    format = "MP4",
                    quality = "${height}p",
                    mediaType = MediaType.VIDEO,
                    downloadUrl = url,
                    estimatedBytes = bytes
                )
            }

            if (bestM4aUrl.isNotBlank()) {
                adaptive?.forEach { el ->
                    if (!el.isJsonObject) return@forEach
                    val obj = el.asJsonObject
                    val url = obj.get("url")?.asString.orEmpty()
                    if (url.isBlank()) return@forEach
                    val type = obj.get("type")?.asString.orEmpty().lowercase()
                    if (!type.startsWith("video/mp4")) return@forEach

                    val height = parseHeight(obj.get("qualityLabel")?.asString)
                    if (height !in listOf(144, 240, 360, 480, 720, 1080, 1440, 2160)) return@forEach
                    if (videoByHeight.containsKey(height)) return@forEach

                    val bitrate = obj.get("bitrate")?.asString?.toIntOrNull() ?: 0
                    val cl = obj.get("clen")?.asString?.toLongOrNull() ?: 0L
                    val vBytes = if (cl > 0L) cl else estimateBytesFromBitrate(bitrate, durationSec)
                    val total = if (vBytes > 0L) vBytes + bestM4aBytes else 0L

                    videoByHeight[height] = DownloadOption(
                        format = "MP4",
                        quality = "${height}p",
                        mediaType = MediaType.VIDEO,
                        downloadUrl = url,
                        estimatedBytes = total,
                        pairedAudioUrl = bestM4aUrl
                    )
                }
            }

            val sortedAudio = audioByKbps.entries.sortedBy { it.key }.map { it.value }
            val sortedVideo = videoByHeight.entries.sortedBy { it.key }.map { it.value }
            return sortedAudio + sortedVideo
        }
    }

    private fun fetchFromPiped(baseUrl: String, videoId: String): List<DownloadOption> {
        val req = Request.Builder()
            .url("$baseUrl/streams/$videoId")
            .header("Accept", "application/json")
            .header("User-Agent", "WANZIFY/2.1.1 (Android)")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val bodyStr = resp.body?.string().orEmpty()
            val root = JsonParser.parseString(bodyStr).asJsonObject
            val durationSec = root.get("duration")?.asLong ?: 0L

            val audioByKbps = linkedMapOf<Int, DownloadOption>()
            var bestM4aUrl = ""
            var bestM4aBytes = 0L
            var bestM4aBitrate = 0

            root.getAsJsonArray("audioStreams")?.forEach { el ->
                if (!el.isJsonObject) return@forEach
                val obj = el.asJsonObject
                val url = obj.get("url")?.asString.orEmpty()
                if (url.isBlank()) return@forEach
                val mime = obj.get("mimeType")?.asString.orEmpty().lowercase()
                val bitrate = obj.get("bitrate")?.asInt ?: 0
                val kbps = normalizeAudioKbps((bitrate / 1000).coerceAtLeast(32))
                val contentLength = obj.get("contentLength")?.asLong ?: -1L
                val bytes = if (contentLength > 0L) contentLength else estimateBytesFromBitrate(bitrate, durationSec)
                val isM4a = mime.contains("mp4") || mime.contains("m4a")

                if (isM4a && bitrate >= bestM4aBitrate) {
                    bestM4aBitrate = bitrate
                    bestM4aUrl = url
                    bestM4aBytes = bytes
                }

                val existing = audioByKbps[kbps]
                if (existing == null || (isM4a && existing.format != "M4A")) {
                    audioByKbps[kbps] = DownloadOption(
                        format = if (isM4a) "M4A" else "WEBM",
                        quality = "${kbps}kbps",
                        mediaType = MediaType.AUDIO,
                        downloadUrl = url,
                        estimatedBytes = bytes
                    )
                }
            }

            val videoByHeight = linkedMapOf<Int, DownloadOption>()
            root.getAsJsonArray("videoStreams")?.forEach { el ->
                if (!el.isJsonObject) return@forEach
                val obj = el.asJsonObject
                val url = obj.get("url")?.asString.orEmpty()
                if (url.isBlank()) return@forEach
                val mime = obj.get("mimeType")?.asString.orEmpty().lowercase()
                if (!mime.contains("mp4")) return@forEach

                val height = obj.get("height")?.asInt ?: parseHeight(obj.get("quality")?.asString)
                if (height !in listOf(144, 240, 360, 480, 720, 1080, 1440, 2160)) return@forEach

                val videoOnly = obj.get("videoOnly")?.asBoolean ?: true
                if (videoOnly && bestM4aUrl.isBlank()) return@forEach
                if (videoByHeight.containsKey(height) && videoOnly) return@forEach

                val bitrate = obj.get("bitrate")?.asInt ?: 0
                val contentLength = obj.get("contentLength")?.asLong ?: -1L
                val rawBytes = if (contentLength > 0L) contentLength else estimateBytesFromBitrate(bitrate, durationSec)
                val totalBytes = if (videoOnly && rawBytes > 0L) rawBytes + bestM4aBytes else rawBytes

                videoByHeight[height] = DownloadOption(
                    format = "MP4",
                    quality = "${height}p",
                    mediaType = MediaType.VIDEO,
                    downloadUrl = url,
                    estimatedBytes = totalBytes,
                    pairedAudioUrl = if (videoOnly) bestM4aUrl else ""
                )
            }

            val sortedAudio = audioByKbps.entries.sortedBy { it.key }.map { it.value }
            val sortedVideo = videoByHeight.entries.sortedBy { it.key }.map { it.value }
            return sortedAudio + sortedVideo
        }
    }

    private fun resolveBytes(obj: JsonObject, bitrate: Int, durationSec: Long): Long {
        val cl = obj.get("contentLength")?.asString?.toLongOrNull() ?: 0L
        if (cl > 0L) return cl
        val approxDurMs = obj.get("approxDurationMs")?.asString?.toLongOrNull() ?: 0L
        val durSec = if (approxDurMs > 0L) approxDurMs / 1000L else durationSec
        return estimateBytesFromBitrate(bitrate, durSec)
    }

    private fun estimateBytesFromBitrate(bitrateBps: Int, durationSec: Long): Long {
        if (bitrateBps <= 0 || durationSec <= 0L) return 0L
        return (bitrateBps.toLong() * durationSec) / 8L
    }

    private fun normalizeAudioKbps(rawKbps: Int): Int = when {
        rawKbps <= 56 -> 48
        rawKbps <= 80 -> 64
        rawKbps <= 148 -> 128
        rawKbps <= 208 -> 192
        rawKbps <= 280 -> 256
        else -> 320
    }

    private fun parseHeight(label: String?): Int {
        if (label.isNullOrBlank()) return 0
        val m = Regex("""(\d{3,4})p""").find(label) ?: return 0
        return m.groupValues[1].toIntOrNull() ?: 0
    }
}
