package com.emoncamera.app

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max

/**
 * Memotong klip MP4 tanpa re-encode (remux): dipakai untuk mengambil bagian "sebelum + sesudah" jepret
 * dari rekaman bergulir (pra-rekam) sehingga hasilnya seperti Live Photo iPhone.
 */
object ClipTrimmer {
    /**
     * Salin [src] ke [dst] mulai dari keyframe terdekat sebelum [startUs].
     * @return waktu awal sebenarnya (us) pada timeline [src], atau -1 bila gagal.
     */
    fun trim(src: File, dst: File, startUs: Long): Long {
        val ex = MediaExtractor()
        var mux: MediaMuxer? = null
        var started = false
        try {
            ex.setDataSource(src.absolutePath)
            val map = IntArray(ex.trackCount) { -1 }
            var videoIdx = -1
            var maxIn = 1 shl 20

            mux = MediaMuxer(dst.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    map[i] = mux.addTrack(f)
                    ex.selectTrack(i)
                    if (mime.startsWith("video/") && videoIdx < 0) videoIdx = i
                    if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxIn = max(maxIn, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }
            if (videoIdx < 0) return -1L
            mux.setOrientationHint(rotationOf(src))

            ex.seekTo(max(0L, startUs), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            mux.start()
            started = true

            val buf = ByteBuffer.allocate(maxIn)
            val info = MediaCodec.BufferInfo()
            var base = -1L
            var written = 0
            while (true) {
                buf.clear()
                val size = ex.readSampleData(buf, 0)
                if (size < 0) break
                val t = ex.sampleTime
                val ti = ex.sampleTrackIndex
                if (ti < 0 || map[ti] < 0) { ex.advance(); continue }
                if (base < 0) {
                    // awal klip ditentukan oleh keyframe video pertama
                    if (ti != videoIdx) { ex.advance(); continue }
                    base = t
                }
                if (t < base) { ex.advance(); continue }
                info.set(0, size, t - base, ex.sampleFlags)
                mux.writeSampleData(map[ti], buf, info)
                written++
                ex.advance()
            }
            if (written == 0) return -1L
            mux.stop()
            started = false
            return max(0L, base)
        } catch (e: Exception) {
            dst.delete()
            return -1L
        } finally {
            try { if (started) mux?.stop() } catch (e: Exception) { }
            try { mux?.release() } catch (e: Exception) { }
            try { ex.release() } catch (e: Exception) { }
        }
    }

    private fun rotationOf(f: File): Int {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.absolutePath)
            val deg = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (deg == 90 || deg == 180 || deg == 270) deg else 0
        } catch (e: Exception) { 0 } finally {
            try { r.release() } catch (e: Exception) { }
        }
    }
}
