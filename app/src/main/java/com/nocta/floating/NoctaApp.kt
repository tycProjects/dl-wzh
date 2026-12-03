package com.nocta.floating

import android.app.Application
import android.content.Context
import android.util.Log

/** Mencatat crash terakhir ke penyimpanan supaya bisa dilihat di Beranda dan dikirim untuk diperiksa. */
object CrashLog {
    private const val KEY = "lastCrash"

    private fun prefs() = Fx.app.getSharedPreferences("nocta", Context.MODE_PRIVATE)

    fun record(e: Throwable) {
        try {
            val text = java.util.Date().toString() + "\n" + Log.getStackTraceString(e).take(3000)
            prefs().edit().putString(KEY, text).commit()
        } catch (_: Throwable) {}
    }

    fun last(): String = try { prefs().getString(KEY, "") ?: "" } catch (_: Throwable) { "" }
    fun clear() { try { prefs().edit().remove(KEY).apply() } catch (_: Throwable) {} }

    fun install() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            record(e)
            prev?.uncaughtException(t, e)
        }
    }
}

class NoctaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Fx.init(this)
        CrashLog.install()
    }
}
