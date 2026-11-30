package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.util.UUID

class VoiceOverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(): Boolean {
        stopAndDiscard()
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val file = File(mediaDir, "voice_${UUID.randomUUID()}.m4a")
        return try {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            outputFile = file
            true
        } catch (_: Exception) {
            runCatching { file.delete() }
            recorder = null
            outputFile = null
            false
        }
    }

    fun stopRecording(): File? {
        val file = outputFile
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            outputFile = null
            if (file != null && file.exists() && file.length() > 0) file else null
        } catch (_: Exception) {
            runCatching { recorder?.release() }
            runCatching { file?.delete() }
            recorder = null
            outputFile = null
            null
        }
    }

    fun stopAndDiscard() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        runCatching { outputFile?.delete() }
        recorder = null
        outputFile = null
    }
}
