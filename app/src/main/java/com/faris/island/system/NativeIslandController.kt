package com.faris.island.system

import android.app.KeyguardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.faris.island.util.IslandDiagnostics

/**
 * Menyembunyikan capsule bawaan ROM (Now Bar Samsung, live alert / Dynamic Island Oppo, island ROM lain)
 * dan memulihkannya. Ikon notifikasi TIDAK disentuh.
 *
 * Syarat hide (semua harus benar, lihat [shouldHide]):
 *  - Shizuku READY dan layar menyala (diurus pemanggil)
 *  - mode hanya musik aktif
 *  - "bersihkan ikon status bar" aktif (ini pemicu fitur)
 *  - musik sedang PLAYING
 *  - layar tidak terkunci
 * Di luar syarat itu, capsule dipulihkan.
 *
 * Memilih key (lihat [choose]):
 *  1. Key yang sudah dikenal (allowlist, mis. Samsung now_bar_enabled) selalu dipakai.
 *  2. Jika tidak ada, dipakai hanya bila tepat SATU key lolos filter token dan exclude.
 *  3. Selain itu tidak ada yang disentuh; semua kandidat dicatat ke diagnostik untuk ditinjau.
 * Key yang namanya memuat wallpaper, icon, sound, dan sejenisnya selalu dibuang.
 *
 * Nilai asli dicatat di SharedPreferences, sehingga pemulihan tetap bisa jalan walau aplikasi sempat berhenti.
 * Pemulihan hanya menulis bila nilai sekarang masih "0" buatan kita; jika pengguna mengubahnya sendiri, dibiarkan.
 */
object NativeIslandController {
    private const val PREFS = "island_native_capsule"
    private const val PREF_HIDDEN = "hidden" // satu baris per key: "namespace key nilaiAsli"

    /**
     * Key yang sudah dipastikan di perangkat. key_now_bar_servicebox_music adalah Now Bar khusus musik.
     * Master now_bar_enabled TIDAK dipakai: itu mematikan semua Now Bar, dan melanggar "tidak menyentuh yang lain".
     */
    private val KNOWN = setOf("system/key_now_bar_servicebox_music")

    // Dicocokkan setelah huruf kecil, garis bawah, dan titik dibuang. "live_alert", "live_allert" (ejaan lain), "now_bar", dan sufiks "_enabled" semua cocok.
    private val ISLAND_TOKENS = listOf("island", "capsule", "nowbar", "livealert", "liveallert")
    private val EXCLUDE_TOKENS = listOf(
        "icon", "blacklist", "wallpaper", "caption", "refresh", "brightness", "sound", "vibrat", "volume"
    )
    private val KEY_RE = Regex("[A-Za-z0-9_.]{1,128}") // key dipakai di perintah shell, jadi divalidasi ketat
    private val NAMESPACES = listOf("system", "secure", "global")

    /** Pola grep tetap. Harus memuat semua token di [ISLAND_TOKENS] dalam bentuk longgar; penyaringan pasti tetap di Kotlin. */
    private const val DISCOVER_PATTERN = "island|capsule|now.?bar|live.?al+ert"

    internal data class Entry(val ns: String, val key: String, val original: String)

    @Volatile private var lastHide: Boolean? = null

    internal fun shouldHide(musicOnly: Boolean, hideIcons: Boolean, mediaPlaying: Boolean, locked: Boolean): Boolean =
        musicOnly && hideIcons && mediaPlaying && !locked

    /**
     * Idempoten: nilai yang sama seperti sebelumnya tidak menulis apa pun. Mengembalikan true bila keadaan
     * sudah sesuai. Percobaan ulang ditangani pemanggil dengan batas jumlah, bukan dengan backoff tersembunyi.
     */
    @Synchronized
    fun apply(context: Context, requestedHide: Boolean): Boolean {
        // Pemeriksaan terakhir sebelum menulis, dibaca langsung dari sistem (bukan dari state yang bisa basi):
        // selama layar kunci tampil, Now Bar tidak boleh disembunyikan.
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val hide = requestedHide && keyguard?.isKeyguardLocked != true
        if (hide == lastHide) return true
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ok = if (hide) hideAll(prefs) else restoreAll(prefs)
        IslandDiagnostics.recordLazy("NATIVE_ISLAND_APPLY") { "requested=$requestedHide hide=$hide ok=$ok" }
        if (ok) lastHide = hide
        return ok
    }

    /** Gabung catatan lama dan baru tanpa duplikat per (namespace, key). Entri lama menang: nilai aslinya yang benar. */
    internal fun mergeEntries(existing: List<Entry>, added: List<Entry>): List<Entry> =
        (existing + added).distinctBy { it.ns to it.key }

    internal fun isIslandKey(key: String): Boolean {
        if (!KEY_RE.matches(key)) return false
        val norm = key.lowercase().replace("_", "").replace(".", "")
        return ISLAND_TOKENS.any { norm.contains(it) } && EXCLUDE_TOKENS.none { norm.contains(it) }
    }

    /** Memilih key yang akan diubah dari kandidat. Murni, sehingga bisa diuji tanpa perangkat. */
    internal fun choose(candidates: List<Entry>): List<Entry> {
        val known = candidates.filter { "${it.ns}/${it.key}" in KNOWN }
        if (known.isNotEmpty()) return known
        // Fallback hanya untuk key yang bukan master Now Bar, bukan toggle per-aplikasi (key_now_bar_*), dan bukan AOD.
        // Kalau tidak, satu kandidat "aman" bisa ternyata Now Bar aplikasi lain.
        val fallback = candidates.filterNot {
            val k = it.key.lowercase()
            k == "now_bar_enabled" || k.startsWith("key_now_bar_") || k.contains("aod")
        }
        return if (fallback.size == 1) fallback else emptyList()
    }

    private fun hideAll(prefs: SharedPreferences): Boolean {
        val candidates = discover() ?: return false
        val chosen = choose(candidates)
        IslandDiagnostics.recordLazy("NATIVE_ISLAND_CANDIDATES") {
            "rom=${Build.MANUFACTURER}/${Build.BRAND}/${Build.MODEL} android=${Build.VERSION.RELEASE} " +
                "candidates=${candidates.joinToString { "${it.ns}.${it.key}" }} chosen=${chosen.size}"
        }
        if (chosen.isEmpty()) return true // tidak ada yang aman disentuh; bukan kegagalan
        val hidden = chosen.filter { put(it.ns, it.key, "0") }
        // Key yang gagal tetap bernilai "1", jadi discover berikutnya menemukannya lagi (retry alami).
        save(prefs, mergeEntries(load(prefs), hidden))
        return hidden.size == chosen.size
    }

    private fun restoreAll(prefs: SharedPreferences): Boolean {
        val saved = load(prefs)
        if (saved.isEmpty()) return true
        // Entry yang belum bisa dibaca tetap disimpan untuk dicoba lagi.
        val remaining = saved.filterNot { restoreOne(it) }
        save(prefs, remaining)
        IslandDiagnostics.recordLazy("NATIVE_ISLAND_RESTORE") { "remaining=${remaining.size} of ${saved.size}" }
        return remaining.isEmpty()
    }

    /** True bila entry selesai (dipulihkan, atau sudah diubah pengguna sehingga tidak disentuh). */
    private fun restoreOne(e: Entry): Boolean {
        val current = read(e.ns, e.key) ?: return false
        if (current != "0") return true
        return put(e.ns, e.key, e.original)
    }

    /** Null berarti shell gagal, bukan berarti tidak ada key. Hanya key bernilai "1" yang dianggap kandidat. */
    private fun discover(): List<Entry>? {
        val found = ArrayList<Entry>()
        for (ns in NAMESPACES) {
            // Filter di shell dengan pola konstan (tanpa input), agar hanya baris relevan yang dikirim balik.
            // "|| true": grep exit 1 saat tidak ada yang cocok, itu bukan kegagalan.
            val result = ShizukuShell.captureResult("settings list $ns | grep -iE '$DISCOVER_PATTERN' || true", maxChars = 40_000)
            // Output terpotong berarti daftar tidak lengkap; keputusan berdasarkan daftar itu tidak aman.
            if (!result.succeeded || result.truncated) return null
            for (line in result.stdout.lineSequence()) {
                val eq = line.indexOf('=')
                if (eq <= 0) continue
                val key = line.substring(0, eq)
                if (line.substring(eq + 1) == "1" && isIslandKey(key)) found += Entry(ns, key, "1")
            }
        }
        return found
    }

    private fun read(ns: String, key: String): String? {
        if (!KEY_RE.matches(key) || ns !in NAMESPACES) return null
        val result = ShizukuShell.captureResult("settings get $ns $key", maxChars = 200)
        return if (result.succeeded) result.stdout.trim() else null
    }

    /** Hanya perintah yang lolos validasi yang dikirim ke shell. Nilai selalu "0" atau "1". */
    internal fun isValidSetting(ns: String, key: String, value: String): Boolean =
        ns in NAMESPACES && KEY_RE.matches(key) && (value == "0" || value == "1")

    private fun put(ns: String, key: String, value: String): Boolean {
        if (!isValidSetting(ns, key, value)) return false
        return ShizukuShell.captureResult("settings put $ns $key $value", maxChars = 200).succeeded
    }

    private fun load(prefs: SharedPreferences): List<Entry> =
        prefs.getString(PREF_HIDDEN, null).orEmpty().lineSequence().mapNotNull { line ->
            val parts = line.split(' ')
            if (parts.size == 3) Entry(parts[0], parts[1], parts[2]) else null
        }.toList()

    private fun save(prefs: SharedPreferences, entries: List<Entry>) {
        prefs.edit().putString(PREF_HIDDEN, entries.joinToString("\n") { "${it.ns} ${it.key} ${it.original}" })
            .apply()
    }
}
