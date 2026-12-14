package com.faris.island.ai

import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device text recognition (ML Kit, Latin script, bundled model) for screenshots.
 *
 * RAM: the recognizer (and its native engine) used to be created and closed on every
 * screenshot, which churns the heap and reloads the engine under rapid analysis loops.
 * One client is now created lazily on first use and released automatically after a
 * two seconds — idle cost is zero, back-to-back runs reuse a warm engine, and the
 * on-device feature itself is untouched.
 */
object ScreenOcr {
    /** Idle time after which the recognizer is closed; a later call rebuilds it. */
    private const val IDLE_RELEASE_MS = 2_000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val mutex = Mutex()
    private var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null

    private val releaseRunnable = Runnable {
        // Never close ML Kit while a recognition call is using its native engine.
        if (!mutex.tryLock()) {
            scheduleIdleRelease()
            return@Runnable
        }
        try {
            synchronized(this) {
                recognizer?.close()
                recognizer = null
            }
        } finally {
            mutex.unlock()
        }
    }

    private fun scheduleIdleRelease() {
        mainHandler.removeCallbacks(releaseRunnable)
        mainHandler.postDelayed(releaseRunnable, IDLE_RELEASE_MS)
    }

    /** Release the native OCR engine when Android reports memory pressure. */
    fun onTrimMemory() {
        mainHandler.removeCallbacks(releaseRunnable)
        releaseRunnable.run()
    }

    suspend fun recognizeJpeg(bytes: ByteArray): String = withContext(Dispatchers.Default) {
        if (bytes.isEmpty() || bytes.size > 12_000_000) return@withContext ""
        val bitmap = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext ""
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return@withContext ""
        } catch (_: OutOfMemoryError) {
            return@withContext ""
        }
        try {
            // One native OCR inference at a time prevents overlapping screenshot bitmaps/ML buffers.
            mutex.withLock {
                val activeRecognizer = synchronized(this@ScreenOcr) { recognizer }
                    ?: TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also {
                        synchronized(this@ScreenOcr) { recognizer = it }
                    }
                // ML Kit does not cancel an in-flight native inference when the caller goes away.
                // Keep the input bitmap alive until the task finishes, then let finally recycle it.
                val task = activeRecognizer.process(InputImage.fromBitmap(bitmap, 0))
                withContext(NonCancellable) { task.await() }.text.trim()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OutOfMemoryError) {
            ""
        } catch (_: Exception) {
            ""
        } finally {
            bitmap.recycle()
            scheduleIdleRelease()
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }
}
