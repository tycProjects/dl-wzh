package com.xyya.mouse

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("xyya_profiles", Context.MODE_PRIVATE)

    fun load(): MutableList<MappingProfile> {
        val raw = prefs.getString("profiles", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val result = mutableListOf<MappingProfile>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val bindingsJson = o.optJSONObject("bindings") ?: JSONObject()
            val bindings = mutableMapOf<String, String>()
            bindingsJson.keys().forEach { key -> bindings[key] = bindingsJson.optString(key) }
            result += MappingProfile(o.optLong("id"), o.optString("name"), o.optString("package"), bindings)
        }
        return result
    }

    fun save(profiles: List<MappingProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            val bindings = JSONObject()
            p.bindings.forEach { (k, v) -> bindings.put(k, v) }
            arr.put(JSONObject().put("id", p.id).put("name", p.name)
                .put("package", p.packageName).put("bindings", bindings))
        }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }
}
