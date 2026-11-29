package com.faris.island.system

import android.content.Context
import android.os.Binder
import android.os.IBinder
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import com.faris.island.util.IslandDiagnostics
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/** Shizuku status-bar control aligned with Expressive Cutout 0.3.1-beta. */
object StatusBarIconController {
    private const val TAG = "AndroidIslandStatusBar"
    // IStatusBarService.DISABLE_NOTIFICATION_ICONS (framework bitmask).
    // Do not use 1 shl 1: that is NOT the notification-icons flag.
    private const val DISABLE_NONE = 0x00000000
    private const val DISABLE_NOTIFICATION_ICONS = 0x00020000

    private val token = Binder()
    @Volatile private var service: Any? = null
    @Volatile private var lastApplied: Boolean? = null

    @Synchronized
    fun onShizukuUnavailable() {
        service = null
        lastApplied = null
    }

    @Synchronized
    fun apply(enabled: Boolean, packageName: String): Boolean {
        if (ShizukuState.status.value != ShizukuStatus.READY) {
            service = null
            lastApplied = null
            IslandDiagnostics.recordLazy("SHIZUKU_ICON_SKIPPED") { "enabled=$enabled status=${ShizukuState.status.value}" }
            return false
        }
        if (lastApplied == enabled && service != null) return true
        return runCatching {
            HiddenApiBypass.addHiddenApiExemptions("")
            val statusBar = service ?: buildService().also { service = it }
            val flags = if (enabled) DISABLE_NOTIFICATION_ICONS else DISABLE_NONE
            // UserHandle.getUserId(int) is hidden from the public SDK on some compile SDKs.
            // Android allocates app UIDs in per-user ranges of 100,000.
            val userId = android.os.Process.myUid() / 100_000
            statusBar.disableForCurrentUser(flags, packageName, userId)
            lastApplied = enabled
            IslandDiagnostics.recordLazy("SHIZUKU_ICON_APPLIED") { "notificationIcons=$enabled flag=$flags systemInfoPreserved=true clockPreserved=true user=$userId protectedCaptureIndicators=system-controlled" }
            true
        }.getOrElse { error ->
            IslandDiagnostics.recordLazy("SHIZUKU_ICON_FAILED") { "${error.javaClass.simpleName}: ${error.message}" }
            if (com.faris.island.util.IslandDiagnostics.isEnabled()) Log.w(TAG, "Unable to update notification icon visibility", error)
            service = null
            lastApplied = null
            false
        }
    }

    private fun buildService(): Any {
        val binder = ShizukuBinderWrapper(SystemServiceHelper.getSystemService("statusbar"))
        return Class.forName("com.android.internal.statusbar.IStatusBarService\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder) ?: error("IStatusBarService.asInterface returned null")
    }

    private fun Any.disableForCurrentUser(flags: Int, packageName: String, userId: Int) {
        // Prefer the explicit per-user API. On older framework builds only disable() exists;
        // that API targets the active user, so retain it as a compatibility fallback.
        val perUser = runCatching {
            javaClass.getMethod(
                "disableForUser", Int::class.javaPrimitiveType,
                IBinder::class.java, String::class.java, Int::class.javaPrimitiveType
            )
        }.getOrNull()
        if (perUser != null) {
            val applied = runCatching { perUser.invoke(this, flags, token, packageName, userId) }.isSuccess
            if (applied) {
                IslandDiagnostics.recordLazy("SHIZUKU_API") { "used disableForUser user=$userId" }
                return
            }
            IslandDiagnostics.recordLazy("SHIZUKU_API") { "disableForUser failed; trying legacy disable" }
        }
        javaClass.getMethod(
            "disable", Int::class.javaPrimitiveType,
            IBinder::class.java, String::class.java
        ).invoke(this, flags, token, packageName)
        IslandDiagnostics.recordLazy("SHIZUKU_API") { "used disable fallback currentUser=$userId" }
    }
}
