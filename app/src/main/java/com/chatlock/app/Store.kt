package com.chatlock.app

import android.content.Context
import java.security.MessageDigest

object Store {
    private fun p(c: Context) = c.getSharedPreferences("chatlock", Context.MODE_PRIVATE)

    fun chats(c: Context): List<String> =
        p(c).getStringSet("chats", emptySet())!!.sorted()

    fun addChat(c: Context, v: String) {
        val s = p(c).getStringSet("chats", emptySet())!!.toMutableSet()
        s.add(v.trim()); p(c).edit().putStringSet("chats", s).apply()
    }

    fun removeChat(c: Context, v: String) {
        val s = p(c).getStringSet("chats", emptySet())!!.toMutableSet()
        s.remove(v); p(c).edit().putStringSet("chats", s).apply()
    }

    private fun hash(s: String) =
        MessageDigest.getInstance("SHA-256").digest(("chatlock:$s").toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun hasPassword(c: Context) = p(c).contains("pw")
    fun setPassword(c: Context, pw: String) = p(c).edit().putString("pw", hash(pw)).apply()
    fun checkPassword(c: Context, pw: String) = p(c).getString("pw", null) == hash(pw)

    fun setDebug(c: Context, v: String) = p(c).edit().putString("dbg", v).apply()
    fun getDebug(c: Context) = p(c).getString("dbg", "") ?: ""

    private fun digits(s: String) = s.filter { it.isDigit() }

    /** Header text (naam ya number) saved entry se match karta hai? */
    fun matches(saved: String, header: String): Boolean {
        val a = digits(saved); val b = digits(header)
        if (a.length >= 7 && b.length >= 7) return a.takeLast(9) == b.takeLast(9)
        if (a.length >= 7 && saved.none { it.isLetter() }) return false
        return saved.trim().equals(header.trim(), ignoreCase = true)
    }
}
