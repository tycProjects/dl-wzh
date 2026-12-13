package com.hoangsub.app.data

import android.content.Context
import android.net.Uri
import com.hoangsub.app.ai.AiClient
import com.hoangsub.app.media.DeviceTts
import com.hoangsub.app.media.MediaTools
import com.hoangsub.app.media.VideoEditor
import com.hoangsub.app.ocr.OcrEngine
import com.hoangsub.app.pipeline.PipelineController
import com.hoangsub.app.translation.LocalTranslator

class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val settings = SettingsRepository(appContext)
    val projects = ProjectStore(appContext)
    val backend = BackendRepository(settings)
    val media = MediaTools(appContext)
    val localTranslator = LocalTranslator(appContext)
    val videoEditor = VideoEditor(appContext)
    val deviceTts = DeviceTts(appContext)
    val ocr = OcrEngine(appContext)
    val ai = AiClient(settings)
    val pipeline = PipelineController(appContext, this)

    /** Uri nhận từ "Chia sẻ" của ứng dụng khác, được màn hình dịch video tiêu thụ. */
    var pendingSharedUri: Uri? = null
}
