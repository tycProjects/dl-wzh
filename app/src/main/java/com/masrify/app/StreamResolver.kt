package com.masrify.app

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo

/**
 * ytmusicapi hanya menyediakan metadata (tidak ada URL audio), jadi URL stream
 * diambil lewat NewPipeExtractor. Dipanggil di thread loading ExoPlayer (bukan UI thread).
 */
object StreamResolver {
    data class Resolved(val url: String, val format: String, val bitrate: Int)

    private val client = OkHttpClient()

    fun init() {
        NewPipe.init(object : Downloader() {
            override fun execute(r: Request): Response {
                val b = okhttp3.Request.Builder().url(r.url())
                r.headers().forEach { (k, v) -> v.forEach { b.addHeader(k, it) } }
                b.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0")
                val data = r.dataToSend()
                b.method(r.httpMethod(), data?.toRequestBody())
                client.newCall(b.build()).execute().use { res ->
                    return Response(res.code, res.message, res.headers.toMultimap(),
                        res.body?.string(), res.request.url.toString())
                }
            }
        }, Localization("id", "ID"))
    }

    fun resolve(videoId: String): Resolved {
        val info = StreamInfo.getInfo("https://music.youtube.com/watch?v=$videoId")
        val best = info.audioStreams
            .filter { it.isUrl && it.content.isNotBlank() }
            .maxByOrNull { it.averageBitrate + if (it.format?.name?.contains("WEBMA", true) == true) 1 else 0 }
            ?: error("Stream audio tidak ditemukan")
        val fmt = if (best.format?.name?.contains("WEBMA", true) == true) "OPUS" else "AAC"
        return Resolved(best.content, fmt, best.averageBitrate)
    }
}
