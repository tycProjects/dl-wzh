package com.qtas.vpn

import android.app.Application
import android.os.Build
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.SetupOptions
import java.util.Locale

class QtApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Libbox.setLocale(Locale.getDefault().toLanguageTag())
        val base = filesDir.apply { mkdirs() }
        val work = (getExternalFilesDir(null) ?: filesDir).apply { mkdirs() }
        val temp = cacheDir.apply { mkdirs() }
        val options = SetupOptions().apply {
            basePath = base.absolutePath
            workingPath = work.absolutePath
            tempPath = temp.absolutePath
            debug = false
            logMaxLines = 1500
            appVersion = "50"
            appMarketingVersion = "5.0"
            platformMetadata = "{\"os\":\"Android ${Build.VERSION.RELEASE}\",\"sdk\":${Build.VERSION.SDK_INT},\"model\":\"${Build.MODEL}\"}"
        }
        Libbox.setup(options)
    }
}
