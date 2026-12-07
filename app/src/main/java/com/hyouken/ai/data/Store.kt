package com.hyouken.ai.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class Kind { TEXT, TOOL }

class ChatMsg(
    val role: String,
    text: String,
    val kind: Kind = Kind.TEXT,
    val title: String = "",
    val file: String? = null,
    val imageB64: String? = null,
) {
    var text by mutableStateOf(text)
}

data class Skill(
    val id: String,
    val name: String,
    val desc: String,
    val prompt: String,
    val builtin: Boolean,
    val enabled: Boolean = true,
)

object Store {
    private lateinit var app: Context
    private val sp get() = app.getSharedPreferences("hyouken", Context.MODE_PRIVATE)

    val context: Context get() = app
    val skills = mutableStateListOf<Skill>()

    fun init(c: Context) {
        app = c.applicationContext
        loadSkills()
    }

    var githubToken: String
        get() = sp.getString("gh", "") ?: ""
        set(v) { sp.edit().putString("gh", v.trim()).apply() }

    val workspace: File get() = File(app.filesDir, "workspace").also { it.mkdirs() }
    val imagesDir: File get() = File(app.filesDir, "images").also { it.mkdirs() }
    val buildsDir: File get() = File(app.filesDir, "builds").also { it.mkdirs() }

    fun pref(key: String): String? = sp.getString(key, null)
    fun setPref(key: String, v: String) = sp.edit().putString(key, v).apply()

    // ---- skill ----
    private fun loadSkills() {
        skills.clear()
        val on = sp.getStringSet("skills_on", null)
        val customs = JSONArray(sp.getString("skills_custom", "[]"))
        val list = ArrayList<Skill>(Skills.builtin)
        for (i in 0 until customs.length()) {
            val o = customs.getJSONObject(i)
            list.add(Skill(o.getString("id"), o.getString("name"), o.optString("desc"), o.getString("prompt"), false))
        }
        list.forEach { skills.add(it.copy(enabled = on?.contains(it.id) ?: true)) }
    }

    private fun saveSkills() {
        sp.edit().putStringSet("skills_on", skills.filter { it.enabled }.map { it.id }.toSet()).apply()
        val arr = JSONArray()
        skills.filter { !it.builtin }.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("desc", it.desc).put("prompt", it.prompt))
        }
        sp.edit().putString("skills_custom", arr.toString()).apply()
    }

    fun toggleSkill(id: String) {
        val i = skills.indexOfFirst { it.id == id }
        if (i >= 0) { skills[i] = skills[i].copy(enabled = !skills[i].enabled); saveSkills() }
    }

    fun addSkill(name: String, desc: String, prompt: String) {
        skills.add(Skill("custom_${System.currentTimeMillis()}", name, desc, prompt, false))
        saveSkills()
    }

    fun removeSkill(id: String) {
        skills.removeAll { it.id == id && !it.builtin }
        saveSkills()
    }

    // ---- riwayat chat ----
    fun saveChat(list: List<ChatMsg>) {
        val arr = JSONArray()
        list.takeLast(60).forEach {
            arr.put(
                JSONObject().put("r", it.role).put("t", it.text).put("k", it.kind.name)
                    .put("ti", it.title).put("f", it.file ?: JSONObject.NULL)
            )
        }
        sp.edit().putString("chat", arr.toString()).apply()
    }

    fun loadChat(): List<ChatMsg> = try {
        val arr = JSONArray(sp.getString("chat", "[]"))
        List(arr.length()) {
            val o = arr.getJSONObject(it)
            ChatMsg(
                o.getString("r"), o.getString("t"), Kind.valueOf(o.getString("k")),
                o.optString("ti"), if (o.isNull("f")) null else o.getString("f")
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}
