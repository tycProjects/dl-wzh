package com.faris.island.system

import android.content.ComponentName
import android.util.Log
import com.faris.island.util.IslandDiagnostics
import rikka.shizuku.Shizuku

/**
 * Hard restart through Shizuku: force-stop this app, then re-grant the accessibility permission that
 * the force-stop revokes, then reopen the app.
 *
 * Force-stop kills our own process, so nothing running inside it can do the re-grant. The whole
 * sequence is therefore one shell script started through Shizuku and detached from our process; the
 * Shizuku server (shell/root uid) keeps running it after we are gone.
 *
 * Callers must only use this when accessibility was already enabled before the restart.
 */
object ShizukuRestart {
    private const val TAG = "AndroidIslandRestart"

    private val restartLock = Any()
    private var restartInProgress = false

    /** Claims the single restart slot for this process. False when another restart already claimed it. */
    fun beginRestart(): Boolean = synchronized(restartLock) {
        if (restartInProgress) false else { restartInProgress = true; true }
    }

    /** Releases the slot after a restart that did not start. A started restart ends the process, so it is not released. */
    fun endRestart() = synchronized(restartLock) { restartInProgress = false }

    // Shizuku API 13 made newProcess private (UserService is the "official" route); reflection is the
    // widely used way to run a one-off shell command. Kept by a rule in proguard-rules.pro.
    private val newProcess by lazy(LazyThreadSafetyMode.NONE) {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
    }

    /** Blocking binder call: run off the main thread. Returns true if the script was started. */
    fun forceStopRestoreAccessibilityAndRelaunch(
        packageName: String,
        userId: Int,
        accessibility: ComponentName,
        launcher: ComponentName?
    ): Boolean {
        if (!ShizukuShell.available()) return false
        val script = buildScript(
            packageName, userId,
            accessibility.flattenToString(), accessibility.flattenToShortString(),
            launcher?.flattenToShortString()
        )
        // Script goes in as $0 so it needs no shell quoting. It runs in its own session when setsid
        // exists, and in the background either way, so it outlives the short-lived outer shell (the
        // Shizuku server destroys that when our process dies).
        val outer = "if command -v setsid >/dev/null 2>&1; then " +
            "setsid sh -c \"\$0\" </dev/null >/dev/null 2>&1 & " +
            "else sh -c \"\$0\" </dev/null >/dev/null 2>&1 & fi"
        return runCatching {
            (newProcess.invoke(null, arrayOf("sh", "-c", outer, script), null, null) as? Process)?.let { ShizukuShell.drain(it) }
            IslandDiagnostics.recordLazy("SHIZUKU_RESTART_STARTED") { "user=$userId" }
            true
        }.getOrElse { error ->
            IslandDiagnostics.recordLazy("SHIZUKU_RESTART_FAILED") { "${error.javaClass.simpleName}: ${error.message}" }
            if (com.faris.island.util.IslandDiagnostics.isEnabled()) Log.w(TAG, "Unable to start Shizuku restart", error)
            false
        }
    }

    /**
     * Adds the accessibility service to the enabled list through Shizuku, and turns the master switch on.
     * Blocking: call it off the main thread. Returns false when Shizuku is not ready or the shell fails.
     */
    fun grantAccessibility(svcFull: String, userId: Int): Boolean {
        if (!ShizukuShell.available()) return false
        val get = "settings --user $userId get secure enabled_accessibility_services"
        val put = "settings --user $userId put secure"
        val script = listOf(
            "cur=\$($get)",
            "case \":\$cur:\" in",
            "  *\":$svcFull:\"*) ;;",
            "  *) if [ -z \"\$cur\" ] || [ \"\$cur\" = null ]; then new=\"$svcFull\"; else new=\"\$cur:$svcFull\"; fi",
            "     $put enabled_accessibility_services \"\$new\";;",
            "esac",
            "$put accessibility_enabled 1"
        ).joinToString("\n")
        return ShizukuShell.exec(script)
    }

    private fun buildScript(pkg: String, user: Int, svcFull: String, svcShort: String, launcher: String?): String {
        val get = "settings --user $user get secure enabled_accessibility_services"
        val put = "settings --user $user put secure"
        val steps = mutableListOf(
            "sleep 0.4",
            "am force-stop --user $user $pkg",
            // Android removes the service from the enabled list asynchronously after a force-stop.
            // Wait (max ~6 s) for that, so we do not write the list just before it gets overwritten.
            "i=0",
            "while [ \$i -lt 24 ]; do",
            "  cur=\$($get)",
            "  case \":\$cur:\" in *\":$svcFull:\"*|*\":$svcShort:\"*) sleep 0.25; i=\$((i+1));; *) break;; esac",
            "done",
            "cur=\$($get)",
            "[ \"\$cur\" = null ] && cur=",
            "case \":\$cur:\" in",
            // Still listed (not removed): toggle the master switch so the system rebinds it.
            "  *\":$svcFull:\"*|*\":$svcShort:\"*) $put accessibility_enabled 0; sleep 0.3;;",
            "  *) if [ -z \"\$cur\" ]; then new=\"$svcFull\"; else new=\"\$cur:$svcFull\"; fi",
            "     $put enabled_accessibility_services \"\$new\";;",
            "esac",
            "$put accessibility_enabled 1",
            // Cache trim on every hard restart (requested): runs after the accessibility re-grant, before relaunch.
            "pm trim-caches 999G"
        )
        // No launcher means no relaunch: the app stays closed after the force-stop.
        if (launcher != null) steps.add("am start --user $user -n $launcher")
        return steps.joinToString("\n")
    }
}
