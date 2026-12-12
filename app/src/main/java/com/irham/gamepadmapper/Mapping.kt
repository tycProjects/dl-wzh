package com.irham.gamepadmapper

import android.content.Context
import android.view.KeyEvent
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** All actions exposed by the editor and handled by the accessibility service. */
object MappingActions {
    val all = listOf(
        "TAP", "DOUBLE_TAP", "LONG_PRESS",
        "SWIPE_UP", "SWIPE_DOWN", "SWIPE_LEFT", "SWIPE_RIGHT",
        "SCROLL_UP", "SCROLL_DOWN",
        "BACK", "HOME", "RECENTS", "NOTIFICATIONS", "QUICK_SETTINGS",
        "POWER_MENU", "SCREENSHOT", "LOCK_SCREEN", "SPLIT_SCREEN",
        "VOLUME_UP", "VOLUME_DOWN", "VOLUME_MUTE",
        "MEDIA_PLAY_PAUSE", "MEDIA_NEXT", "MEDIA_PREVIOUS",
        "OPEN_SETTINGS", "OPEN_APP"
    )
    private val supported = all.toSet()

    fun isSupported(action: String): Boolean = action.trim().uppercase(Locale.ROOT) in supported
}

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
    fun normalized(): Mapping = copy(
        keyName = keyName.trim().ifBlank { GamepadKeys.name(keyCode) },
        action = action.trim().uppercase(Locale.ROOT),
        x = x.safeUnit(),
        y = y.safeUnit(),
        x2 = x2.safeUnit(),
        y2 = y2.safeUnit(),
        duration = duration.coerceIn(40L, 2500L)
    )

    fun toJson() = JSONObject().apply {
        val clean = normalized()
        put("coordinateVersion", 2)
        put("keyCode", clean.keyCode)
        put("keyName", clean.keyName)
        put("action", clean.action)
        put("x", clean.x.toDouble())
        put("y", clean.y.toDouble())
        put("x2", clean.x2.toDouble())
        put("y2", clean.y2.toDouble())
        put("duration", clean.duration)
    }

    companion object {
        fun fromJson(json: JSONObject): Mapping? {
            val keyCode = json.optInt("keyCode", -1)
            val action = json.optString("action", "TAP").trim().uppercase(Locale.ROOT)
            if (keyCode < 0 || !MappingActions.isSupported(action)) return null

            val x = json.optDouble("x", 0.5).toFloat()
            val y = json.optDouble("y", 0.5).toFloat()
            val legacyCoordinates = json.optInt("coordinateVersion", 1) < 2
            val isDirectionalSwipe = action in setOf("SWIPE_UP", "SWIPE_DOWN", "SWIPE_LEFT", "SWIPE_RIGHT")
            val mapping = Mapping(
                keyCode = keyCode,
                keyName = json.optString("keyName", GamepadKeys.name(keyCode)),
                action = action,
                x = x,
                y = y,
                // Earlier versions stored X2/Y2 as defaults but did not expose them in the UI.
                // Reset those fields to the start point so the service uses the original directional offset.
                x2 = if (legacyCoordinates && isDirectionalSwipe) x else json.optDouble("x2", 0.5).toFloat(),
                y2 = if (legacyCoordinates && isDirectionalSwipe) y else json.optDouble("y2", 0.5).toFloat(),
                duration = json.optLong("duration", 180L)
            ).normalized()

            return mapping
        }
    }
}

private fun Float.safeUnit(): Float = if (isFinite()) coerceIn(0f, 1f) else 0.5f

object MappingStore {
    // Keep the original preference namespace so existing Gamepad Mapper profiles survive the rename.
    private const val PREFERENCES = "gamepad_mapper"
    private const val PROFILES_KEY = "profiles"

    fun all(context: Context): MutableMap<String, MutableList<Mapping>> {
        val raw = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(PROFILES_KEY, "{}") ?: "{}"
        val root = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return mutableMapOf()
        }

        val profiles = mutableMapOf<String, MutableList<Mapping>>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val packageName = keys.next().trim()
            if (packageName.isBlank()) continue
            val array = root.optJSONArray(packageName) ?: JSONArray()
            val mappings = mutableListOf<Mapping>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val mapping = Mapping.fromJson(item) ?: continue
                // A profile has one mapping per key code. Last stored entry wins on damaged/old data.
                mappings.removeAll { it.keyCode == mapping.keyCode }
                mappings.add(mapping)
            }
            profiles[packageName] = mappings
        }
        return profiles
    }

    fun save(context: Context, profiles: Map<String, List<Mapping>>) {
        val root = JSONObject()
        profiles.forEach { (rawPackageName, rawMappings) ->
            val packageName = rawPackageName.trim().ifBlank { return@forEach }
            val byKey = linkedMapOf<Int, Mapping>()
            rawMappings.forEach { raw ->
                val mapping = raw.normalized()
                if (mapping.keyCode >= 0 && MappingActions.isSupported(mapping.action)) {
                    byKey[mapping.keyCode] = mapping
                }
            }
            root.put(packageName, JSONArray().apply { byKey.values.forEach { put(it.toJson()) } })
        }
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(PROFILES_KEY, root.toString())
            .apply()
    }

    /** App-specific mappings override matching global keys and inherit all other global mappings. */
    fun forPackage(context: Context, packageName: String?): List<Mapping> {
        val profiles = all(context)
        val merged = linkedMapOf<Int, Mapping>()
        profiles["*"].orEmpty().forEach { merged[it.keyCode] = it }
        if (!packageName.isNullOrBlank() && packageName != "*") {
            profiles[packageName].orEmpty().forEach { merged[it.keyCode] = it }
        }
        return merged.values.toList()
    }
}

object GamepadKeys {
    private val baseKeys = listOf(
        KeyEvent.KEYCODE_BUTTON_A to "A",
        KeyEvent.KEYCODE_BUTTON_B to "B",
        KeyEvent.KEYCODE_BUTTON_X to "X",
        KeyEvent.KEYCODE_BUTTON_Y to "Y",
        KeyEvent.KEYCODE_BUTTON_L1 to "L1",
        KeyEvent.KEYCODE_BUTTON_R1 to "R1",
        KeyEvent.KEYCODE_BUTTON_L2 to "L2",
        KeyEvent.KEYCODE_BUTTON_R2 to "R2",
        KeyEvent.KEYCODE_BUTTON_THUMBL to "L3",
        KeyEvent.KEYCODE_BUTTON_THUMBR to "R3",
        KeyEvent.KEYCODE_BUTTON_START to "START",
        KeyEvent.KEYCODE_BUTTON_SELECT to "SELECT",
        KeyEvent.KEYCODE_BUTTON_MODE to "MODE",
        KeyEvent.KEYCODE_DPAD_UP to "DPAD UP",
        KeyEvent.KEYCODE_DPAD_DOWN to "DPAD DOWN",
        KeyEvent.KEYCODE_DPAD_LEFT to "DPAD LEFT",
        KeyEvent.KEYCODE_DPAD_RIGHT to "DPAD RIGHT",
        KeyEvent.KEYCODE_DPAD_CENTER to "DPAD CENTER",
        KeyEvent.KEYCODE_VOLUME_UP to "VOLUME UP",
        KeyEvent.KEYCODE_VOLUME_DOWN to "VOLUME DOWN",
        KeyEvent.KEYCODE_VOLUME_MUTE to "VOLUME MUTE",
        KeyEvent.KEYCODE_MUTE to "MUTE",
        KeyEvent.KEYCODE_ENTER to "ENTER",
        KeyEvent.KEYCODE_SPACE to "SPACE",
        KeyEvent.KEYCODE_ESCAPE to "ESC",
        KeyEvent.KEYCODE_TAB to "TAB",
        KeyEvent.KEYCODE_DEL to "BACKSPACE",
        KeyEvent.KEYCODE_FORWARD_DEL to "DELETE",
        KeyEvent.KEYCODE_HOME to "HOME KEY",
        KeyEvent.KEYCODE_BACK to "BACK KEY",
        KeyEvent.KEYCODE_MENU to "MENU",
        KeyEvent.KEYCODE_SEARCH to "SEARCH",
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "MEDIA PLAY/PAUSE",
        KeyEvent.KEYCODE_MEDIA_NEXT to "MEDIA NEXT",
        KeyEvent.KEYCODE_MEDIA_PREVIOUS to "MEDIA PREVIOUS",
        KeyEvent.KEYCODE_MEDIA_STOP to "MEDIA STOP",
        KeyEvent.KEYCODE_HEADSETHOOK to "HEADSET HOOK",
        KeyEvent.KEYCODE_PAGE_UP to "PAGE UP",
        KeyEvent.KEYCODE_PAGE_DOWN to "PAGE DOWN",
        KeyEvent.KEYCODE_MOVE_HOME to "MOVE HOME",
        KeyEvent.KEYCODE_MOVE_END to "MOVE END",
        KeyEvent.KEYCODE_INSERT to "INSERT",
        KeyEvent.KEYCODE_CAPS_LOCK to "CAPS LOCK",
        KeyEvent.KEYCODE_NUM_LOCK to "NUM LOCK",
        KeyEvent.KEYCODE_SCROLL_LOCK to "SCROLL LOCK",
        KeyEvent.KEYCODE_ALT_LEFT to "ALT LEFT",
        KeyEvent.KEYCODE_ALT_RIGHT to "ALT RIGHT",
        KeyEvent.KEYCODE_SHIFT_LEFT to "SHIFT LEFT",
        KeyEvent.KEYCODE_SHIFT_RIGHT to "SHIFT RIGHT",
        KeyEvent.KEYCODE_CTRL_LEFT to "CTRL LEFT",
        KeyEvent.KEYCODE_CTRL_RIGHT to "CTRL RIGHT",
        KeyEvent.KEYCODE_META_LEFT to "META LEFT",
        KeyEvent.KEYCODE_META_RIGHT to "META RIGHT"
    )

    val known: List<Pair<Int, String>> = buildList {
        addAll(baseKeys)
        (0..9).forEach { digit -> add((KeyEvent.KEYCODE_0 + digit) to digit.toString()) }
        ('A'..'Z').forEach { letter -> add((KeyEvent.KEYCODE_A + (letter - 'A')) to letter.toString()) }
        (KeyEvent.KEYCODE_BUTTON_1..KeyEvent.KEYCODE_BUTTON_16).forEach { code ->
            add(code to "BUTTON ${code - KeyEvent.KEYCODE_BUTTON_1 + 1}")
        }
        (KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12).forEach { code ->
            add(code to "F${code - KeyEvent.KEYCODE_F1 + 1}")
        }
    }.distinctBy { it.first }.sortedBy { it.first }

    fun name(code: Int): String = known.firstOrNull { it.first == code }?.second
        ?: KeyEvent.keyCodeToString(code)
            .removePrefix("KEYCODE_")
            .replace('_', ' ')
            .takeIf { it.isNotBlank() }
        ?: "KEY $code"

    fun withDetected(code: Int): List<Pair<Int, String>> =
        (known + (code to name(code))).distinctBy { it.first }.sortedBy { it.first }
}
