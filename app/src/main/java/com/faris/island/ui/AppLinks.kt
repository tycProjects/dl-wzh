package com.faris.island.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Tautan resmi pengembang. Satu tempat, supaya layar selamat datang dan info pengembang memakai sumber yang sama.
 *
 * Setiap tautan punya dua bentuk: tautan web (https) dan skema aplikasi (deep link). Pembukaan
 * selalu dicoba lewat aplikasi tujuan dulu (paket dipaksa), lalu fallback ke browser bila aplikasinya
 * tidak terpasang. Dengan begitu tautan tidak "diam-diam" terbuka di aplikasi lain.
 */
object AppLinks {
    const val WHATSAPP_PACKAGE = "com.whatsapp"
    const val WHATSAPP_CHANNEL = "https://whatsapp.com/channel/0029VbEXihWBFLgZGq6u1k38"

    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val INSTAGRAM = "https://instagram.com/audahfaris23"
    const val INSTAGRAM_APP = "instagram://user?username=audahfaris23"

    /** Membuka tautan web biasa. Mengembalikan false bila tidak ada aplikasi yang bisa membukanya. */
    fun open(context: Context, url: String): Boolean =
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    /**
     * Membuka tautan di aplikasi tujuan ([packageName]). Urutannya:
     * 1. deep link aplikasi ([appUrl]) dengan paket dipaksa,
     * 2. tautan web dengan paket dipaksa (aplikasi menangani https),
     * 3. tautan web di browser, bila aplikasi tujuan tidak terpasang.
     * Mengembalikan false hanya bila tidak ada satu pun yang bisa dibuka.
     */
    fun openInApp(context: Context, packageName: String, appUrl: String?, webUrl: String): Boolean {
        if (appUrl != null &&
            start(context, Intent(Intent.ACTION_VIEW, Uri.parse(appUrl)).setPackage(packageName))
        ) return true
        if (start(context, Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).setPackage(packageName))) return true
        return start(context, Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
