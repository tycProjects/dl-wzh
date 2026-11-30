package com.mayaai.assistant.youtube

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class YouTubeTarget { APP, BROWSER }

/** Opens YouTube SEARCH RESULTS. It does not auto-play a video; the user taps the result. */
@Singleton
class YouTubeLauncher @Inject constructor(@ApplicationContext private val context: Context) {

    fun search(query: String): Result<YouTubeTarget> {
        val appIntent = Intent(Intent.ACTION_SEARCH)
            .setPackage(YOUTUBE_PACKAGE)
            .putExtra("query", query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(appIntent)
            return Result.success(YouTubeTarget.APP)
        } catch (e: ActivityNotFoundException) {
            // fall through to the web fallback
        }
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(web)
            Result.success(YouTubeTarget.BROWSER)
        } catch (e: ActivityNotFoundException) {
            Result.failure(MayaException(MayaError.AppMissing("YouTube ya koi browser"), e))
        }
    }

    private companion object {
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    }
}
