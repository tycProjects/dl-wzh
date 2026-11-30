package com.example.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.data.MediaStorageHelper
import com.example.model.VideoProject
import com.example.viewmodel.ExportState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class ExportManager(
    private val context: Context,
    private val mediaHelper: MediaStorageHelper,
    private val scope: CoroutineScope,
    private val onStateChanged: (ExportState) -> Unit,
    private val onExportCompleted: (outputPath: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var pollingRunnable: Runnable? = null

    fun startExport(project: VideoProject) {
        if (project.clips.isEmpty()) {
            onStateChanged(ExportState.Error("এক্সপোর্ট করতে অন্তত একটি ভিডিও বা ছবি যোগ করুন"))
            return
        }
        onStateChanged(ExportState.Exporting(0))

        scope.launch {
            val composition = withContext(Dispatchers.IO) {
                runCatching {
                    CompositionBuilder.buildComposition(context, project, forExport = true)
                }.getOrNull()
            }
            if (composition == null) {
                onStateChanged(ExportState.Error("কম্পোজিশন তৈরি করা যায়নি"))
                return@launch
            }

            val outputFile = mediaHelper.createExportFile(project.title)
            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setEnableFallback(true)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(project.exportBitrate.bitrateBps)
                        .build()
                )
                .build()

            val transformer = Transformer.Builder(context)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopProgressPolling()
                        activeTransformer = null
                        scope.launch {
                            val galleryUri = mediaHelper.saveExportToGallery(outputFile, project.title)
                            val size = outputFile.length()
                            onExportCompleted(outputFile.absolutePath)
                            onStateChanged(
                                ExportState.Success(
                                    outputPath = outputFile.absolutePath,
                                    galleryUriString = galleryUri?.toString(),
                                    fileSizeBytes = size
                                )
                            )
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exception: ExportException
                    ) {
                        stopProgressPolling()
                        activeTransformer = null
                        onStateChanged(
                            ExportState.Error(
                                exception.localizedMessage ?: "ভিডিও এক্সপোর্ট ব্যর্থ হয়েছে"
                            )
                        )
                    }
                })
                .build()

            activeTransformer = transformer
            try {
                transformer.start(composition, outputFile.absolutePath)
                startProgressPolling(transformer)
            } catch (e: Throwable) {
                activeTransformer = null
                onStateChanged(ExportState.Error(e.localizedMessage ?: "এক্সপোর্ট শুরু করা যায়নি"))
            }
        }
    }

    fun cancelExport() {
        stopProgressPolling()
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        onStateChanged(ExportState.Idle)
    }

    private fun startProgressPolling(transformer: Transformer) {
        stopProgressPolling()
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = runCatching { transformer.getProgress(holder) }
                    .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onStateChanged(ExportState.Exporting(holder.progress))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 200L)
                }
            }
        }
        pollingRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopProgressPolling() {
        pollingRunnable?.let { mainHandler.removeCallbacks(it) }
        pollingRunnable = null
    }
}
