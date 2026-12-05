package com.phantomx.perf

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.phantomx.adb.AdbState
import com.phantomx.adb.DevOptions
import com.phantomx.adb.ShellHub
import com.phantomx.adb.ShizukuHelper
import org.json.JSONObject
import kotlin.concurrent.thread

/** Jembatan halaman web <-> Android. Terpasang sebagai window.PhantomX. */
class PhantomBridge(private val ctx: Context) {
    companion object {
        /** true bila pengguna mematikan animasi sistem ("Hapus animasi" / skala animasi 0x). */
        fun isMotionReduced(ctx: Context): Boolean = try {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (e: Exception) { false }
    }

    @JavascriptInterface fun reduceMotion(): Boolean = isMotionReduced(ctx)

    private val ui = Handler(Looper.getMainLooper())
    private fun toast(s: String) = ui.post { Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show() }

    @JavascriptInterface fun adbStatus(): String = if (AdbState.ok) "ok" else "limited"
    @JavascriptInterface fun playMinutes(pkgs: String): Int = PlayTime.minutes(ctx, pkgs.split(",").map { it.trim() })
    @JavascriptInterface fun gameInfo(pkgs: String): String = GameInfo.json(ctx, pkgs.split(",").map { it.trim() })
    @JavascriptInterface fun stats(): String = Stats.json(ctx)
    @JavascriptInterface fun shizukuActive(): Boolean = ShizukuHelper.granted()

    @JavascriptInterface
    fun apply(id: String, json: String) {
        val j = runCatching { JSONObject(json) }.getOrDefault(JSONObject())
        when (id) {
            "rg" -> monitor(j)
            "adb_open" -> { DevOptions.open(ctx); toast("Pairing ADB belum aktif di APK sementara") }
            "usage_perm" -> ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "game_launch" -> {
                val li = ctx.packageManager.getLaunchIntentForPackage(j.optString("pkg"))
                if (li != null) ctx.startActivity(li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) else toast("Game belum terpasang")
            }
            "orient" -> ui.post {
                // Game Space = landscape; setelah ditutup kembali mengikuti rotasi/ukuran layar perangkat (tidak dikunci portrait)
                (ctx as? Activity)?.requestedOrientation = if (j.optBoolean("land")) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                                           else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                // Game Space terbuka = immersive fullscreen; ditutup = status bar & navigation bar dipulihkan
                (ctx as? com.phantomx.MainActivity)?.setImmersive(j.optBoolean("land"))
            }
            "shz_open" -> ui.post { if (!ShizukuHelper.onTap(ctx)) toast("Tidak bisa membuka Shizuku, Play Store, atau browser") }
            "dpi", "dpi_reset" -> shell(j.optString("cmd"))
        }
    }

    // Hanya perintah DPI yang diizinkan dari halaman web
    private fun shell(cmd: String) {
        if (!Regex("^wm density (\\d{3,4}|reset)\$").matches(cmd)) return
        thread {
            val out = ShellHub.run(cmd)
            toast(if (out == null) "Akses belum Penuh (aktifkan Shizuku dulu)" else if (cmd.endsWith("reset")) "DPI direset" else "DPI dipasang")
        }
    }

    private fun monitor(j: JSONObject) {
        if (!j.optBoolean("on")) {
            ctx.startService(Intent(ctx, PerfMonitorService::class.java).setAction(PerfMonitorService.ACTION_STOP)); return
        }
        if (!Settings.canDrawOverlays(ctx)) {
            toast("Izinkan \"Tampil di atas aplikasi lain\" lalu nyalakan lagi")
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
        }
        ContextCompat.startForegroundService(ctx, Intent(ctx, PerfMonitorService::class.java)
            .setAction(PerfMonitorService.ACTION_START).putExtra(PerfMonitorService.EXTRA_JSON, j.toString()))
    }
}
