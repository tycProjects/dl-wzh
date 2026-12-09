package com.faris.island.island

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Launcher icon of the app that posted a notification, used as the card background when a card has
 * no avatar. A tiny LRU keeps at most [MAX_ICONS] bitmaps, so a burst of apps never piles up memory.
 *
 * Threading: the lock guards only map operations. The PackageManager call and the drawing run outside
 * it, so a background load can never block the main thread that calls [cachedAppIcon].
 */
private const val MAX_ICONS = 2
private val iconLock = Any()
private val iconCache = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
        if (size <= MAX_ICONS || eldest == null) return false
        retireIcon(eldest.value)
        return true
    }
}

/** A cached icon may still be painted after eviction; BitmapRelease checks the draw lease. */
private fun retireIcon(bitmap: Bitmap) {
    com.faris.island.util.BitmapRelease.retire(bitmap, "app_icon") {
        val cached = synchronized(iconLock) { iconCache.values.any { it === bitmap } }
        cached || com.faris.island.core.IslandBus.isAvatarReferenced(bitmap)
    }
}

/** Non-blocking read for the main thread: the cached icon, or null when it still has to be loaded. */
fun cachedAppIcon(pkg: String, sizePx: Int = 128): Bitmap? = synchronized(iconLock) {
    iconCache["$pkg@$sizePx"]?.takeIf { !it.isRecycled }
}

/** Loads the icon when it is not cached. Blocking (PackageManager IPC): call it on Dispatchers.IO. */
fun appIconBitmap(context: Context, pkg: String, sizePx: Int = 128): Bitmap {
    cachedAppIcon(pkg, sizePx)?.let { return it }
    val bmp = renderAppIcon(context, pkg, sizePx)
    val key = "$pkg@$sizePx"
    val result = synchronized(iconLock) {
        iconCache[key]?.takeIf { !it.isRecycled } ?: bmp.also { iconCache[key] = it }
    }
    if (result !== bmp) retireIcon(bmp) // another decoder won the cache race
    return result
}

private fun renderAppIcon(context: Context, pkg: String, sizePx: Int): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val drawn = pkg.isNotBlank() && runCatching {
        val drawable = context.packageManager.getApplicationIcon(pkg)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        true
    }.getOrDefault(false)
    if (!drawn) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentForPackage(pkg).toArgb() }
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
    }
    return bmp
}

/** Keeps icons only for packages that still have a queued card; the rest are released. */
fun keepAppIconsFor(packages: Set<String>) {
    val retired = synchronized(iconLock) {
        val iterator = iconCache.entries.iterator()
        val removed = ArrayList<Bitmap>()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (packages.none { entry.key.startsWith("$it@") }) {
                removed += entry.value
                iterator.remove()
            }
        }
        removed
    }
    retired.forEach(::retireIcon)
}

/** Drops cached icons (called when the overlay is idle); active painters retain a draw lease. */
fun clearAppIconCache() {
    val retired = synchronized(iconLock) {
        iconCache.values.toList().also { iconCache.clear() }
    }
    retired.forEach(::retireIcon)
}

/** WhatsApp keeps its brand green; every other app gets a stable hue derived from its package name. */
fun accentForPackage(pkg: String): Color {
    if (pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b" || pkg.isBlank()) return Color(0xFF25D366)
    val hue = ((pkg.hashCode() and 0x7fffffff) % 360).toFloat()
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.62f, 0.95f)))
}
