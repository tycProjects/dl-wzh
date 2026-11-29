package dev.ryu.corner

import android.app.ActivityManager
import android.content.Context
import android.net.TrafficStats
import android.os.Environment
import android.os.StatFs
import java.io.File

/** Membaca RAM, penyimpanan, CPU (frekuensi) dan kecepatan jaringan perangkat. */
object Sys {
    private var lastBytes = 0L
    private var lastTime = 0L

    fun ram(c: Context): Int {
        val m = ActivityManager.MemoryInfo()
        (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(m)
        return (((m.totalMem - m.availMem) * 100) / m.totalMem).toInt()
    }

    fun storage(): Int {
        val s = StatFs(Environment.getDataDirectory().path)
        return (((s.blockCountLong - s.availableBlocksLong) * 100) / s.blockCountLong).toInt()
    }

    /** Persen frekuensi CPU saat ini terhadap maksimum. -1 jika perangkat tidak mengizinkan. */
    fun cpu(): Int = try {
        val b = "/sys/devices/system/cpu/cpu0/cpufreq/"
        val cur = File(b + "scaling_cur_freq").readText().trim().toLong()
        val max = File(b + "cpuinfo_max_freq").readText().trim().toLong()
        (cur * 100 / max).toInt()
    } catch (e: Exception) { -1 }

    /** Kecepatan unduh+unggah dalam KB/s sejak pemanggilan terakhir. */
    fun netKBs(): Long {
        val now = System.currentTimeMillis()
        val b = TrafficStats.getTotalRxBytes() + TrafficStats.getTotalTxBytes()
        val r = if (lastTime == 0L || now == lastTime) 0 else (b - lastBytes) * 1000 / (now - lastTime) / 1024
        lastBytes = b; lastTime = now
        return maxOf(0, r)
    }

    fun json(c: Context): String =
        """{"ram":${ram(c)},"st":${storage()},"cpu":${cpu()},"net":${netKBs()},"cores":${Runtime.getRuntime().availableProcessors()}}"""
}
