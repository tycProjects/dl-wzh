package com.universal.app.data

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** Fichiers reçus d'une autre application : « Ouvrir avec UNIVERSAL » ou « Partager vers UNIVERSAL ». */
object SharedFiles {
    fun urisFrom(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val found = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return emptyList()
        }
        if (found.isNotEmpty()) return found.distinct()
        val clip = intent.clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }.distinct()
    }
}
