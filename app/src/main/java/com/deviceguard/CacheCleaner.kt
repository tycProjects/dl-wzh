package com.deviceguard

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.Proxy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CacheCleaner {
    private const val PREF = "dg_cache"
    private const val LOGS = "logs"

    fun hasPermission(c: Context): Boolean =
        c.checkCallingOrSelfPermission("android.permission.DELETE_CACHE_FILES") ==
            PackageManager.PERMISSION_GRANTED

    fun getLogs(c: Context): String =
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(LOGS, "[]") ?: "[]"

    private fun log(c: Context, packageName: String, success: Boolean, detail: String) {
        val prefs = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val arr = try { JSONArray(prefs.getString(LOGS, "[]")) } catch (_: Exception) { JSONArray() }
        val label = try {
            c.packageManager.getApplicationLabel(
                c.packageManager.getApplicationInfo(packageName, 0)
            ).toString()
        } catch (_: Exception) { packageName }
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        arr.put(JSONObject().put("app", label).put("package", packageName)
            .put("time", time).put("success", success).put("detail", detail))
        while (arr.length() > 200) arr.remove(0)
        prefs.edit().putString(LOGS, arr.toString()).apply()
    }

    fun clearOne(c: Context, packageName: String) {
        if (!hasPermission(c)) {
            log(c, packageName, false, "Thiếu quyền DELETE_CACHE_FILES")
            return
        }
        try {
            val observerClass = Class.forName("android.content.pm.IPackageDataObserver")
            val observer = Proxy.newProxyInstance(observerClass.classLoader, arrayOf(observerClass)) {
                _, method, args ->
                if (method.name == "onRemoveCompleted") {
                    val ok = args?.getOrNull(1) as? Boolean ?: false
                    log(c, packageName, ok, if (ok) "System callback: cache cleared" else "System callback: failed")
                }
                null
            }
            val method = PackageManager::class.java.getMethod(
                "deleteApplicationCacheFiles", String::class.java, observerClass
            )
            method.invoke(c.packageManager, packageName, observer)
        } catch (e: Exception) {
            log(c, packageName, false, "API unavailable/blocked: ${e.javaClass.simpleName}")
        }
    }

    fun scanAndClear(c: Context) {
        if (!hasPermission(c)) return
        val apps = try {
            c.packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        } catch (_: Exception) { emptyList() }
        for (app in apps) {
            if (app.packageName != c.packageName) clearOne(c, app.packageName)
        }
    }
}