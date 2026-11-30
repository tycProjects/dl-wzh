package com.emoncamera.app

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.view.Surface
import java.io.File

/**
 * Menyusun bingkai demi bingkai menjadi video MP4 (H.264) untuk Selang Waktu.
 * Tiap bingkai yang ditambahkan menjadi 1/[fps] detik di video, berapa pun jarak waktu pengambilannya.
 * Semua fungsi dipanggil dari SATU thread yang sama (bukan main thread).
 */
class TimelapseEncoder(
    private val file: File,
    val width: Int,
    val height: Int,
    private val fps: Int = 30
) {
    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var surface: Surface? = null
    private var track = -1
    private var muxStarted = false
    @Volatile private var frames = 0
    private val info = MediaCodec.BufferInfo()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = Rect(0, 0, width, height)

    val frameCount: Int get() = frames

    fun start() {
        val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(
                MediaFormat.KEY_BIT_RATE,
                (width.toLong() * height * 4L).coerceIn(3_000_000L, 24_000_000L).toInt()
            )
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        try {
            c.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            surface = c.createInputSurface()
            c.start()
        } catch (e: Exception) {
            try { c.release() } catch (x: Exception) { }
            throw e
        }
        codec = c
        muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    }

    /** Gambar [bmp] ke permukaan encoder (otomatis diskalakan ke ukuran video). */
    fun addFrame(bmp: Bitmap) {
        val s = surface ?: return
        val canvas = s.lockCanvas(null)
        try {
            canvas.drawBitmap(bmp, null, dst, paint)
        } finally {
            s.unlockCanvasAndPost(canvas)
        }
        drain(false)
    }

    /** Selesaikan video. true = file valid & berisi bingkai. */
    fun finish(): Boolean {
        val ok = try {
            drain(true)
            muxStarted && frames > 0
        } catch (e: Exception) { false }
        release()
        return ok
    }

    /** Batalkan dan hapus file. */
    fun abort() {
        release()
        file.delete()
    }

    private fun drain(end: Boolean) {
        val c = codec ?: return
        val m = muxer ?: return
        if (end) { try { c.signalEndOfInputStream() } catch (e: Exception) { } }
        var idle = 0
        while (true) {
            val idx = c.dequeueOutputBuffer(info, 10_000)
            if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!end) return
                if (++idle > 300) return   // maks ~3 dtk menunggu EOS
                continue
            }
            if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!muxStarted) {
                    track = m.addTrack(c.outputFormat)
                    m.start()
                    muxStarted = true
                }
                continue
            }
            if (idx < 0) continue
            val buf = c.getOutputBuffer(idx)
            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
            if (buf != null && info.size > 0 && muxStarted) {
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                // waktu diatur sendiri: tiap bingkai tepat 1/fps detik
                info.presentationTimeUs = frames * 1_000_000L / fps
                m.writeSampleData(track, buf, info)
                frames++
            }
            val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            c.releaseOutputBuffer(idx, false)
            if (eos) return
        }
    }

    private fun release() {
        try { codec?.stop() } catch (e: Exception) { }
        try { codec?.release() } catch (e: Exception) { }
        try { surface?.release() } catch (e: Exception) { }
        try { if (muxStarted) muxer?.stop() } catch (e: Exception) { }
        try { muxer?.release() } catch (e: Exception) { }
        codec = null
        surface = null
        muxer = null
        muxStarted = false
    }
}
