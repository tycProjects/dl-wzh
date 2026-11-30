package com.mayaai.assistant.security

/** Display helpers for secrets. Secrets are never shown in full after saving. */
object Masking {
    private const val DOT = '•'

    /** "AIzaSyABCDEFGHIJKLMNOP1234" -> "AIza••••••••••••••••1234". Short keys are fully masked. */
    fun maskKey(key: String): String {
        val t = key.trim()
        if (t.isEmpty()) return ""
        if (t.length <= 8) return DOT.toString().repeat(t.length)
        val middle = minOf(t.length - 8, 16)
        return t.take(4) + DOT.toString().repeat(middle) + t.takeLast(4)
    }
}
