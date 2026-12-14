// Kotlin, Android (minSdk 26) - feature list loaded from assets/features.json
package dev.tater.ffmenu

import android.content.Context
import org.json.JSONObject

data class Feature(val id: String, val label: String, val bound: Boolean)

data class Tab(val name: String, val features: List<Feature>)

class FeatureConfig(val tabs: List<Tab>) {
    companion object {
        fun load(ctx: Context): FeatureConfig {
            val text = ctx.assets.open("features.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val tabs_json = root.getJSONArray("tabs")
            val tabs = ArrayList<Tab>()
            for (i in 0 until tabs_json.length()) {
                val t = tabs_json.getJSONObject(i)
                val feats_json = t.getJSONArray("features")
                val feats = ArrayList<Feature>()
                for (j in 0 until feats_json.length()) {
                    val f = feats_json.getJSONObject(j)
                    feats.add(Feature(f.getString("id"), f.getString("label"), f.optBoolean("bound", false)))
                }
                tabs.add(Tab(t.getString("name"), feats))
            }
            return FeatureConfig(tabs)
        }
    }
}
