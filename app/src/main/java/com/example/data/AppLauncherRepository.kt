package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import com.example.domain.model.AppShortcutItem
import com.example.domain.model.ShortcutIconType

interface AppLauncherRepository {
    fun getShortcuts(): List<AppShortcutItem>
    fun launchShortcut(shortcut: AppShortcutItem): Boolean
}

class AndroidAppLauncherRepository(
    private val context: Context,
) : AppLauncherRepository {

    override fun getShortcuts(): List<AppShortcutItem> {
        val candidates = listOf(
            Triple(
                "browser",
                "Browser",
                ShortcutIconType.BROWSER to Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
            ),
            Triple(
                "dialer",
                "Phone",
                ShortcutIconType.PHONE to Intent(Intent.ACTION_DIAL),
            ),
            Triple(
                "camera",
                "Camera",
                ShortcutIconType.CAMERA to Intent(MediaStore.ACTION_IMAGE_CAPTURE),
            ),
            Triple(
                "email",
                "Mail",
                ShortcutIconType.EMAIL to Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")),
            ),
            Triple(
                "android_settings",
                "Device OS",
                ShortcutIconType.SETTINGS to Intent(Settings.ACTION_SETTINGS),
            ),
        )

        val pm = context.packageManager
        return candidates.map { (id, label, iconAndIntent) ->
            val (iconType, intent) = iconAndIntent
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
            AppShortcutItem(
                id = id,
                label = label,
                iconType = iconType,
                intent = intent,
                isAvailable = resolved,
            )
        }
    }

    override fun launchShortcut(shortcut: AppShortcutItem): Boolean {
        return runCatching {
            val launchIntent = Intent(shortcut.intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }
}
