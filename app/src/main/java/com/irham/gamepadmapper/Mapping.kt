package com.irham.gamepadmapper

import org.json.JSONArray
import org.json.JSONObject

data class Mapping(
    val keyCode: Int,
    val keyName: String,
    val action: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val x2: Float = 0.5f,
    val y2: Float = 0.5f,
    val duration: Long = 180L
) {
    fun toJson() = JSONObject().apply {
        put("keyCode", keyCode); put("keyName", keyName); put("action", action)
        put("x", x.toDouble()); put("y", y.toDouble()); put("x2", x2.toDouble()); put("y2", y2.toDouble()); put("duration", duration)
    }
    companion object {
        fun fromJson(o: JSONObject) = Mapping(
            o.optInt("keyCode"), o.optString("keyName", "Button"), o.optString("action", "TAP"),
            o.optDouble("x", .5).toFloat(), o.optDouble("y", .5).toFloat(),
            o.optDouble("x2", .5).toFloat(), o.optDouble("y2", .5).toFloat(), o.optLong("duration", 180)
        )
    }
}

object MappingStore {
    private const val PREF = "gamepad_mapper"
    private const val KEY = "profiles"
    fun all(context: android.content.Context): MutableMap<String, MutableList<Mapping>> {
        val raw = context.getSharedPreferences(PREF, 0).getString(KEY, "{}") ?: "{}"
        val result = mutableMapOf<String, MutableList<Mapping>>()
        return try {
            val root = JSONObject(raw)
            root.keys().forEach { pkg ->
                val arr = root.optJSONArray(pkg) ?: JSONArray()
                val mappings = mutableListOf<Mapping>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    mappings.add(Mapping.fromJson(item))
                }
                result[pkg] = mappings
            }
            result
        } catch (_: Exception) {
            result
        }
    }
    fun save(context: android.content.Context, profiles: Map<String, List<Mapping>>) {
        val root = JSONObject()
        profiles.forEach { (pkg, mappings) -> root.put(pkg, JSONArray().apply { mappings.forEach { put(it.toJson()) } }) }
        context.getSharedPreferences(PREF, 0).edit().putString(KEY, root.toString()).apply()
    }
    fun forPackage(context: android.content.Context, pkg: String?): List<Mapping> {
        val all = all(context)
        return all[pkg].orEmpty().ifEmpty { all["*"] .orEmpty() }
    }
}

object GamepadKeys {
    // Daftar awal untuk pemilihan manual. Tombol lain tetap dapat ditangkap secara dinamis.
    val known = listOf(
        android.view.KeyEvent.KEYCODE_BUTTON_A to "A", android.view.KeyEvent.KEYCODE_BUTTON_B to "B",
        android.view.KeyEvent.KEYCODE_BUTTON_X to "X", android.view.KeyEvent.KEYCODE_BUTTON_Y to "Y",
        android.view.KeyEvent.KEYCODE_BUTTON_L1 to "L1", android.view.KeyEvent.KEYCODE_BUTTON_R1 to "R1",
        android.view.KeyEvent.KEYCODE_BUTTON_L2 to "L2", android.view.KeyEvent.KEYCODE_BUTTON_R2 to "R2",
        android.view.KeyEvent.KEYCODE_BUTTON_SELECT to "SELECT", android.view.KeyEvent.KEYCODE_BUTTON_START to "START",
        android.view.KeyEvent.KEYCODE_BUTTON_THUMBL to "L3", android.view.KeyEvent.KEYCODE_BUTTON_THUMBR to "R3",
        android.view.KeyEvent.KEYCODE_DPAD_UP to "DPAD UP", android.view.KeyEvent.KEYCODE_DPAD_DOWN to "DPAD DOWN",
        android.view.KeyEvent.KEYCODE_DPAD_LEFT to "DPAD LEFT", android.view.KeyEvent.KEYCODE_DPAD_RIGHT to "DPAD RIGHT",
        android.view.KeyEvent.KEYCODE_VOLUME_UP to "VOLUME UP", android.view.KeyEvent.KEYCODE_VOLUME_DOWN to "VOLUME DOWN",
        android.view.KeyEvent.KEYCODE_VOLUME_MUTE to "VOLUME MUTE",
        android.view.KeyEvent.KEYCODE_ENTER to "ENTER", android.view.KeyEvent.KEYCODE_SPACE to "SPACE",
        android.view.KeyEvent.KEYCODE_ESCAPE to "ESC", android.view.KeyEvent.KEYCODE_TAB to "TAB",
        android.view.KeyEvent.KEYCODE_DEL to "BACKSPACE", android.view.KeyEvent.KEYCODE_FORWARD_DEL to "DELETE",
        android.view.KeyEvent.KEYCODE_HOME to "HOME KEY", android.view.KeyEvent.KEYCODE_BACK to "BACK KEY",
        android.view.KeyEvent.KEYCODE_MENU to "MENU", android.view.KeyEvent.KEYCODE_SEARCH to "SEARCH",
        android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "MEDIA PLAY/PAUSE",
        android.view.KeyEvent.KEYCODE_MEDIA_NEXT to "MEDIA NEXT", android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS to "MEDIA PREVIOUS",
        android.view.KeyEvent.KEYCODE_PAGE_UP to "PAGE UP", android.view.KeyEvent.KEYCODE_PAGE_DOWN to "PAGE DOWN",
        android.view.KeyEvent.KEYCODE_MOVE_HOME to "MOVE HOME", android.view.KeyEvent.KEYCODE_MOVE_END to "MOVE END",
        android.view.KeyEvent.KEYCODE_INSERT to "INSERT", android.view.KeyEvent.KEYCODE_CAPS_LOCK to "CAPS LOCK",
        android.view.KeyEvent.KEYCODE_NUM_LOCK to "NUM LOCK", android.view.KeyEvent.KEYCODE_SCROLL_LOCK to "SCROLL LOCK",
        android.view.KeyEvent.KEYCODE_F1 to "F1", android.view.KeyEvent.KEYCODE_F2 to "F2",
        android.view.KeyEvent.KEYCODE_F3 to "F3", android.view.KeyEvent.KEYCODE_F4 to "F4",
        android.view.KeyEvent.KEYCODE_F5 to "F5", android.view.KeyEvent.KEYCODE_F6 to "F6",
        android.view.KeyEvent.KEYCODE_F7 to "F7", android.view.KeyEvent.KEYCODE_F8 to "F8",
        android.view.KeyEvent.KEYCODE_F9 to "F9", android.view.KeyEvent.KEYCODE_F10 to "F10",
        android.view.KeyEvent.KEYCODE_F11 to "F11", android.view.KeyEvent.KEYCODE_F12 to "F12"
    ).distinctBy { it.first }

    fun name(code: Int): String = known.firstOrNull { it.first == code }?.second
        ?: android.view.KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").replace('_', ' ')
            .takeIf { it.isNotBlank() } ?: "KEY $code"
    fun withDetected(code: Int): List<Pair<Int, String>> = (known + (code to name(code))).distinctBy { it.first }
}
