package com.faris.island.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.faris.island.core.Lang
import com.faris.island.system.ShizukuShell
import com.faris.island.system.ShizukuState
import com.faris.island.system.ShizukuStatus
import com.faris.island.ui.theme.Tile

/** Satu izin runtime yang bisa diminta dari kartu ini. */
private class RuntimePerm(
    val permission: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val color: Color,
)

/** Daftar izin runtime yang dipakai aplikasi (sesuai AndroidManifest). */
private fun runtimePerms(): List<RuntimePerm> = buildList {
    add(RuntimePerm(Manifest.permission.READ_PHONE_STATE, Lang.tr("Telepon", "Phone"),
        Lang.tr("Melihat panggilan masuk dan keluar", "See incoming and outgoing calls"), Icons.Rounded.Call, Tile.Green))
    add(RuntimePerm(Manifest.permission.READ_CALL_LOG, Lang.tr("Riwayat panggilan", "Call history"),
        Lang.tr("Nama penelepon dari riwayat", "Caller names from history"), Icons.Rounded.History, Tile.Blue))
    add(RuntimePerm(Manifest.permission.READ_CONTACTS, Lang.tr("Kontak", "Contacts"),
        Lang.tr("Nama kontak di banner panggilan", "Contact names in the call banner"), Icons.Rounded.Contacts, Tile.Teal))
    add(RuntimePerm(Manifest.permission.ANSWER_PHONE_CALLS, Lang.tr("Jawab panggilan", "Answer calls"),
        Lang.tr("Menjawab atau menolak dari banner", "Answer or decline from the banner"), Icons.Rounded.Security, Tile.Orange))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(RuntimePerm(Manifest.permission.POST_NOTIFICATIONS, Lang.tr("Notifikasi", "Notifications"),
            Lang.tr("Menampilkan notifikasi aplikasi", "Show app notifications"), Icons.Rounded.Notifications, Tile.Purple))
    }
}

/**
 * Kartu izin telepon dan notifikasi. Setiap baris menampilkan status, dan ketuk untuk meminta izin.
 * Izin yang sudah ditolak permanen membuka halaman Pengaturan aplikasi, karena sistem tidak lagi
 * menampilkan dialog. Tombol "Izinkan semua" memakai Shizuku bila sudah siap, jika tidak memakai dialog sistem.
 */
@Composable
fun RuntimePermissionsCard() {
    val context = LocalContext.current
    val activity = context as? Activity
    val perms = runtimePerms()
    val shizuku by ShizukuState.status.collectAsState()
    // Dinaikkan setiap hasil dialog izin, supaya status baris dibaca ulang.
    var refresh by remember { mutableIntStateOf(0) }
    // Izin yang ditolak permanen (sistem tidak akan menampilkan dialog lagi).
    val permanentlyDenied = remember { mutableStateListOf<String>() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        results.forEach { (perm, granted) ->
            if (!granted && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)) {
                if (perm !in permanentlyDenied) permanentlyDenied.add(perm)
            }
        }
        refresh++
    }

    fun isGranted(perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    // Dibaca ulang saat refresh berubah, supaya status ikut diperbarui setelah dialog ditutup.
    val missing = remember(refresh) { perms.filter { !isGranted(it.permission) }.map { it.permission } }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun askOne(p: RuntimePerm) {
        if (isGranted(p.permission)) {
            Toast.makeText(context, Lang.tr("Sudah diizinkan", "Already allowed"), Toast.LENGTH_SHORT).show()
            return
        }
        if (p.permission in permanentlyDenied) openAppSettings()
        else launcher.launch(arrayOf(p.permission))
    }

    fun grantAllWithShizuku() {
        val main = Handler(Looper.getMainLooper())
        Thread {
            // pm grant memberi izin runtime tanpa dialog, lewat Shizuku (shell).
            missing.forEach { perm ->
                ShizukuShell.exec("pm grant ${context.packageName} $perm")
            }
            ShizukuState.refresh()
            // Status baris dibaca ulang di thread UI, setelah semua perintah selesai.
            main.post { refresh++ }
        }.apply { isDaemon = true; name = "shizuku-grant" }.start()
    }

    GroupCard {
        if (missing.isNotEmpty()) {
            if (shizuku == ShizukuStatus.READY) {
                SettingsRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.Done,
                    iconColor = Tile.Teal,
                    title = Lang.tr("Izinkan semua lewat Shizuku", "Allow all via Shizuku"),
                    subtitle = Lang.tr("Langsung, tanpa dialog. ${missing.size} izin belum diberikan", "Instant, no dialog. ${missing.size} permissions not granted yet"),
                    onClick = { grantAllWithShizuku() },
                )
            } else {
                SettingsRow(
                    pos = RowPos.First,
                    icon = Icons.Rounded.Done,
                    iconColor = Tile.Teal,
                    title = Lang.tr("Izinkan semua", "Allow all"),
                    subtitle = Lang.tr("${missing.size} izin belum diberikan · dialog sistem akan muncul", "${missing.size} permissions not granted · system dialog will appear"),
                    onClick = { launcher.launch(missing.toTypedArray()) },
                )
            }
        }
        perms.forEachIndexed { index, p ->
            val granted = isGranted(p.permission)
            val denied = p.permission in permanentlyDenied
            val pos = when {
                perms.size == 1 -> RowPos.Single
                index == 0 && missing.isEmpty() -> RowPos.First
                index == perms.lastIndex -> RowPos.Last
                else -> RowPos.Middle
            }
            SettingsRow(
                pos = pos,
                icon = p.icon,
                iconColor = p.color,
                title = p.title,
                subtitle = when {
                    granted -> p.subtitle
                    denied -> Lang.tr("Ditolak · ketuk untuk membuka Pengaturan", "Denied · tap to open Settings")
                    else -> Lang.tr("Belum diizinkan · ketuk untuk mengizinkan", "Not granted · tap to allow")
                },
                onClick = { askOne(p) },
                trailing = { StatusPill(granted, if (granted) "ON" else "OFF") },
            )
        }
    }
}
