package com.example.overlay

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max

private const val TAG = "ScreenCaptureManager"
private const val MAX_CAPTURE_DIMENSION = 1280

class ScreenCaptureManager(
    private val context: Context,
    private val onProjectionRevoked: () -> Unit
) {
    private val projectionManager =
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var handlerThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    @Volatile
    private var pendingCapture: CompletableDeferred<Bitmap>? = null

    private var captureWidth: Int = 720
    private var captureHeight: Int = 1280
    private var captureDensityDpi: Int = DisplayMetrics.DENSITY_DEFAULT

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.w(TAG, "MediaProjection stopped by system or user")
            releaseResources(notifyRevoked = true)
        }
    }

    fun hasActiveProjection(): Boolean = mediaProjection != null && virtualDisplay != null

    fun startProjection(resultCode: Int, data: Intent): Boolean {
        releaseResources(notifyRevoked = false)

        return try {
            val thread = HandlerThread("LayarAICaptureThread").apply { start() }
            val handler = Handler(thread.looper)
            handlerThread = thread
            captureHandler = handler

            val projection = projectionManager.getMediaProjection(resultCode, data)
                ?: return false
            mediaProjection = projection
            projection.registerCallback(projectionCallback, handler)

            computeCaptureDimensions()

            val reader = ImageReader.newInstance(
                captureWidth,
                captureHeight,
                PixelFormat.RGBA_8888,
                2
            )
            imageReader = reader

            reader.setOnImageAvailableListener({ r ->
                val image = try {
                    r.acquireLatestImage()
                } catch (e: Exception) {
                    Log.e(TAG, "acquireLatestImage failed", e)
                    null
                } ?: return@setOnImageAvailableListener

                val deferred = pendingCapture
                if (deferred != null && !deferred.isCompleted) {
                    try {
                        val bitmap = imageToBitmap(image)
                        pendingCapture = null
                        deferred.complete(bitmap)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed converting captured image to bitmap", e)
                        pendingCapture = null
                        deferred.completeExceptionally(e)
                    } finally {
                        image.close()
                    }
                } else {
                    image.close()
                }
            }, handler)

            virtualDisplay = projection.createVirtualDisplay(
                "LayarAIScreenCapture",
                captureWidth,
                captureHeight,
                captureDensityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaProjection", e)
            releaseResources(notifyRevoked = false)
            false
        }
    }

    suspend fun captureScreen(): Bitmap? {
        if (!hasActiveProjection()) return null
        val reader = imageReader ?: return null

        val deferred = CompletableDeferred<Bitmap>()
        pendingCapture = deferred

        val firstAttempt = withTimeoutOrNull(450L) {
            deferred.await()
        }
        if (firstAttempt != null) {
            return firstAttempt
        }

        // If no new compositor frame arrived immediately after hiding the overlay,
        // re-bind the surface briefly to prompt a fresh frame from SurfaceFlinger.
        try {
            virtualDisplay?.setSurface(null)
            delay(40L)
            virtualDisplay?.setSurface(reader.surface)
        } catch (e: Exception) {
            Log.w(TAG, "Failed nudging virtual display surface", e)
        }

        val retryAttempt = withTimeoutOrNull(650L) {
            deferred.await()
        }
        if (retryAttempt == null) {
            pendingCapture = null
        }
        return retryAttempt
    }

    fun release() {
        releaseResources(notifyRevoked = false)
    }

    private fun releaseResources(notifyRevoked: Boolean) {
        pendingCapture?.cancel()
        pendingCapture = null

        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        try {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        mediaProjection = null

        try {
            handlerThread?.quitSafely()
        } catch (_: Exception) {
        }
        handlerThread = null
        captureHandler = null

        if (notifyRevoked) {
            onProjectionRevoked()
        }
    }

    private fun computeCaptureDimensions() {
        val rawWidth: Int
        val rawHeight: Int
        val density: Int

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            rawWidth = bounds.width().coerceAtLeast(1)
            rawHeight = bounds.height().coerceAtLeast(1)
            density = context.resources.displayMetrics.densityDpi
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            rawWidth = metrics.widthPixels.coerceAtLeast(1)
            rawHeight = metrics.heightPixels.coerceAtLeast(1)
            density = metrics.densityDpi
        }

        val maxSide = max(rawWidth, rawHeight)
        val scale = if (maxSide > MAX_CAPTURE_DIMENSION) {
            MAX_CAPTURE_DIMENSION.toFloat() / maxSide.toFloat()
        } else {
            1f
        }

        captureWidth = (rawWidth * scale).toInt().coerceAtLeast(1)
        captureHeight = (rawHeight * scale).toInt().coerceAtLeast(1)
        captureDensityDpi = density
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width

        val paddedWidth = image.width + rowPadding / pixelStride
        val rawBitmap = Bitmap.createBitmap(
            paddedWidth,
            image.height,
            Bitmap.Config.ARGB_8888
        )
        rawBitmap.copyPixelsFromBuffer(buffer)

        if (paddedWidth == image.width) {
            return rawBitmap
        }
        val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, image.width, image.height)
        rawBitmap.recycle()
        return cropped
    }
}
