package com.mayaai.assistant.camera

import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import com.mayaai.assistant.vision.ImageUtils
import com.mayaai.assistant.vision.PreparedImage
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Takes one picture and returns it as a prepared (rotated, downsized, JPEG-encoded) image. */
suspend fun ImageCapture.captureImage(executor: Executor): PreparedImage =
    suspendCancellableCoroutine { cont ->
        takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val prepared = ImageUtils.fromProxy(image)
                    if (cont.isActive) cont.resume(prepared)
                } catch (e: Exception) {
                    if (cont.isActive) {
                        cont.resumeWithException(
                            if (e is MayaException) e else MayaException(MayaError.Unknown("camera " + e.javaClass.simpleName), e)
                        )
                    }
                } finally {
                    image.close()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                if (cont.isActive) {
                    cont.resumeWithException(MayaException(MayaError.Unknown("capture failed, code ${exception.imageCaptureError}"), exception))
                }
            }
        })
    }
