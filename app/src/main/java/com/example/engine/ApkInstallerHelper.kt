package com.example.engine

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipFile

sealed interface ApkInstallEvent {
    data class PendingUserAction(
        val sessionId: Int,
        val confirmIntent: Intent,
        val filePath: String,
        val displayName: String
    ) : ApkInstallEvent

    data class InstallSuccess(
        val filePath: String,
        val displayName: String
    ) : ApkInstallEvent

    data class InstallFailure(
        val message: String,
        val filePath: String,
        val displayName: String,
        val allowFileProviderFallback: Boolean
    ) : ApkInstallEvent
}

class ApkInstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val filePath = intent.getStringExtra(ApkInstallerHelper.EXTRA_APK_FILE_PATH).orEmpty()
        val displayName = intent.getStringExtra(ApkInstallerHelper.EXTRA_APK_DISPLAY_NAME).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    ApkInstallerHelper.emitEvent(
                        ApkInstallEvent.PendingUserAction(
                            sessionId = sessionId,
                            confirmIntent = confirmIntent,
                            filePath = filePath,
                            displayName = displayName
                        )
                    )
                } else {
                    ApkInstallerHelper.emitEvent(
                        ApkInstallEvent.InstallFailure(
                            message = "Membuka installer sistem langsung...",
                            filePath = filePath,
                            displayName = displayName,
                            allowFileProviderFallback = true
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                ApkInstallerHelper.cleanupTempStoreApkIfApplicable(context, filePath)
                ApkInstallerHelper.emitEvent(
                    ApkInstallEvent.InstallSuccess(
                        filePath = filePath,
                        displayName = displayName
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                ApkInstallerHelper.emitEvent(
                    ApkInstallEvent.InstallFailure(
                        message = "Pemasangan $displayName dibatalkan.",
                        filePath = filePath,
                        displayName = displayName,
                        allowFileProviderFallback = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                ApkInstallerHelper.emitEvent(
                    ApkInstallEvent.InstallFailure(
                        message = "Konflik tanda tangan APK dengan versi yang sudah terpasang. Hapus versi lama terlebih dahulu.",
                        filePath = filePath,
                        displayName = displayName,
                        allowFileProviderFallback = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                ApkInstallerHelper.emitEvent(
                    ApkInstallEvent.InstallFailure(
                        message = "APK tidak kompatibel dengan CPU atau versi Android perangkat ini.",
                        filePath = filePath,
                        displayName = displayName,
                        allowFileProviderFallback = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                ApkInstallerHelper.emitEvent(
                    ApkInstallEvent.InstallFailure(
                        message = "Ruang penyimpanan tidak mencukupi untuk memasang APK.",
                        filePath = filePath,
                        displayName = displayName,
                        allowFileProviderFallback = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                ApkInstallerHelper.emitEvent(
                    ApkInstallEvent.InstallFailure(
                        message = "Paket APK rusak atau tidak valid${if (rawMessage.isNotBlank()) " ($rawMessage)" else ""}.",
                        filePath = filePath,
                        displayName = displayName,
                        allowFileProviderFallback = false
                    )
                )
            }

            else -> {
                ApkInstallerHelper.emitEvent(
                    ApkInstallEvent.InstallFailure(
                        message = if (rawMessage.isNotBlank()) "Installer sesi gagal ($rawMessage), mencoba installer sistem..." else "Membuka installer paket sistem...",
                        filePath = filePath,
                        displayName = displayName,
                        allowFileProviderFallback = true
                    )
                )
            }
        }
    }
}

object ApkInstallerHelper {
    private const val TAG = "ApkInstallerHelper"
    const val EXTRA_APK_FILE_PATH = "extra_apk_file_path"
    const val EXTRA_APK_DISPLAY_NAME = "extra_apk_display_name"

    private val _events = MutableSharedFlow<ApkInstallEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<ApkInstallEvent> = _events.asSharedFlow()

    internal fun emitEvent(event: ApkInstallEvent) {
        _events.tryEmit(event)
    }

    internal fun cleanupTempStoreApkIfApplicable(context: Context, filePath: String) {
        if (filePath.isBlank()) return
        runCatching {
            val file = File(filePath).canonicalFile
            val storeCacheDir = File(context.cacheDir, "store_downloads").canonicalFile
            if (file.path.startsWith(storeCacheDir.path + File.separator) && file.exists()) {
                file.delete()
            }
        }
    }

    /**
     * Validates APK structure & Android PackageManager parseability before invoking OS installer,
     * preventing silent installer crashes or corrupt package dialogs.
     * Returns null when valid, or a user-friendly Indonesian error string otherwise.
     */
    fun validateApkBeforeInstall(context: Context, file: File): String? {
        if (!file.exists() || !file.isFile || file.length() < 4096L) {
            return "File APK tidak ditemukan atau ukurannya kosong."
        }
        val validHeader = runCatching {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                val read = fis.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
        if (!validHeader) {
            return "Format file bukan arsip APK yang valid."
        }

        val hasManifest = runCatching {
            ZipFile(file).use { zf ->
                zf.getEntry("AndroidManifest.xml") != null
            }
        }.getOrDefault(false)
        if (!hasManifest) {
            return "APK tidak memiliki AndroidManifest.xml yang valid."
        }

        val pkgInfo = runCatching {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            }
        }.getOrNull()

        if (pkgInfo == null) {
            return "Paket APK gagal diurai oleh sistem Android (kemungkinan unduhan belum lengkap atau korup)."
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val minSdk = pkgInfo.applicationInfo?.minSdkVersion ?: 0
            if (minSdk > Build.VERSION.SDK_INT) {
                return "APK memerlukan Android API $minSdk, sedangkan perangkat ini API ${Build.VERSION.SDK_INT}."
            }
        }
        return null
    }

    suspend fun installWithPackageInstallerSession(
        context: Context,
        file: File,
        displayName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                }
                setSize(file.length())
                runCatching {
                    @Suppress("DEPRECATION")
                    val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
                    info?.packageName?.takeIf { it.isNotBlank() }?.let { setAppPackageName(it) }
                }
            }

            val sessionId = packageInstaller.createSession(params)
            var committed = false
            val session = packageInstaller.openSession(sessionId)
            try {
                session.openWrite("base.apk", 0, file.length()).use { out ->
                    FileInputStream(file).use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                        }
                    }
                    session.fsync(out)
                }

                val callbackIntent = Intent(context, ApkInstallStatusReceiver::class.java).apply {
                    putExtra(EXTRA_APK_FILE_PATH, file.absolutePath)
                    putExtra(EXTRA_APK_DISPLAY_NAME, displayName)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val statusPendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    flags
                )
                session.commit(statusPendingIntent.intentSender)
                committed = true
            } finally {
                if (!committed) {
                    runCatching { session.abandon() }
                }
                runCatching { session.close() }
            }
        }.onFailure { err ->
            Log.w(TAG, "PackageInstaller session failed, will fallback to FileProvider VIEW", err)
        }
    }

    fun launchFileProviderInstaller(
        context: Context,
        file: File,
        displayName: String
    ): Result<Unit> {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val primaryIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri(displayName, uri)
                addCategory(Intent.CATEGORY_DEFAULT)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            @Suppress("DEPRECATION")
            val fallbackInstallIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = uri
                clipData = ClipData.newRawUri(displayName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val pm = context.packageManager
            val chosenIntent = when {
                primaryIntent.resolveActivity(pm) != null -> primaryIntent
                fallbackInstallIntent.resolveActivity(pm) != null -> fallbackInstallIntent
                else -> Intent.createChooser(primaryIntent, "Pasang $displayName").apply {
                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chosenIntent)
        }
    }
}
