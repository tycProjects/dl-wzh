package com.faris.island.ai

import android.content.Context

/**
 * App-skills: short, bundled guidance per Android package (assets/app_skills/<package>.md).
 * Loaded only when that app is in the foreground. The package name is validated before it is used
 * as a file name, so a crafted name cannot reach another asset.
 */
object AppSkills {
    private const val DIR = "app_skills"
    const val MAX_CHARS = 1_500
    private const val CACHE_SIZE = 1
    private val packagePattern = Regex("^[a-z][a-z0-9_]*(\\.[a-z0-9_]+)+\$")
    private const val MISS_CAP = 32
    private val misses = object : LinkedHashSet<String>() {
        override fun add(element: String): Boolean {
            if (size >= MISS_CAP) remove(iterator().next())
            return super.add(element)
        }
    }

    private val cache = object : LinkedHashMap<String, String>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > CACHE_SIZE
    }

    fun isValidPackage(pkg: String): Boolean = pkg.length <= 255 && packagePattern.matches(pkg)

    /** Buang cache catatan aplikasi; dibaca ulang dari aset saat dibutuhkan. */
    @Synchronized
    fun trimCache() {
        cache.clear()
        misses.clear()
    }

    @Synchronized
    fun forPackage(context: Context, pkg: String): String? {
        if (!isValidPackage(pkg)) return null
        cache[pkg]?.let { return it }
        if (pkg in misses) return null
        val text = runCatching {
            context.assets.open("$DIR/$pkg.md").bufferedReader().use { it.readText() }
        }.getOrNull()?.trim()?.take(MAX_CHARS)?.takeIf { it.isNotBlank() }
        if (text == null) {
            misses.add(pkg)
            return null
        }
        cache[pkg] = text
        return text
    }
}
