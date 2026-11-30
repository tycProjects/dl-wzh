package com.mayaai.assistant.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Launches an installed app by (spoken) name using only the public launcher-intent API. */
@Singleton
class AppLauncher @Inject constructor(@ApplicationContext private val context: Context) {

    sealed interface Result {
        data class Launched(val label: String) : Result
        data object NotFound : Result
    }

    private val aliases = mapOf(
        "insta" to "instagram", "fb" to "facebook", "yt" to "youtube", "krom" to "chrome", "whatsap" to "whatsapp",
        "gallery" to "photos", "message" to "messages", "msg" to "messages", "mail" to "gmail", "map" to "maps",
    )

    fun open(spokenName: String): Result {
        val spoken = spokenName.trim()
        val wanted = aliases[spoken.lowercase()] ?: spoken
        if (wanted.isEmpty()) return Result.NotFound
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL).mapNotNull { ri ->
            val label = ri.loadLabel(pm)?.toString() ?: return@mapNotNull null
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) null else AppInfo(label, pkg)
        }
        val best = AppNameMatcher.bestMatch(wanted, apps) ?: return Result.NotFound
        val intent = pm.getLaunchIntentForPackage(best.packageName) ?: return Result.NotFound
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            Result.Launched(best.label)
        } catch (e: ActivityNotFoundException) {
            Result.NotFound
        }
    }
}
