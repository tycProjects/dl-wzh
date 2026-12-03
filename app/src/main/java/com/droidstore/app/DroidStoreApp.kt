package com.droidstore.app

import android.app.Application
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class DroidStoreApp : Application() {
    override fun onCreate() {
        super.onCreate()
        attach(this)
        // Сохраняем текст любой необработанной ошибки, чтобы показать её при следующем запуске
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                crashFile().writeText("Поток: ${thread.name}\n\n$sw")
            }
            // Отправляем отчёт в базу (в отдельном потоке и с ограничением по времени)
            runCatching {
                val text = "Поток: ${thread.name}\n\n" + StringWriter().also { throwable.printStackTrace(PrintWriter(it)) }.toString()
                val sender = Thread {
                    kotlinx.coroutines.runBlocking {
                        com.droidstore.app.data.Api.sendCrashReport(
                            version = com.droidstore.app.data.Config.APP_VERSION,
                            device = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL,
                            android = "Android " + android.os.Build.VERSION.RELEASE,
                            message = text,
                        )
                    }
                }
                sender.start()
                sender.join(4000)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        fun crashFile(): File = File(instanceFilesDir!!, "last_crash.txt")
        private var instanceFilesDir: java.io.File? = null
        internal fun attach(app: Application) { instanceFilesDir = app.filesDir }
    }
}
