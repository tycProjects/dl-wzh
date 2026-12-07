package com.latikey.keyboard.data

import android.content.Context
import java.io.IOException

/**
 * Diccionario local en español (assets/words_es.txt, ordenado de más a menos común).
 * Las sugerencias se calculan en el dispositivo; no se guarda ni se envía lo que escribes.
 */
class WordDictionary(context: Context) {

    private val words: List<String>
    private val normalized: List<String>

    init {
        words = try {
            context.assets.open("words_es.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
            }
        } catch (e: IOException) {
            emptyList()
        }
        normalized = words.map(::normalize)
    }

    /** Palabras que empiezan con [prefix], sin distinguir mayúsculas ni tildes (la ñ sí cuenta). */
    fun suggest(prefix: String, limit: Int = 3): List<String> {
        val p = normalize(prefix)
        if (p.isEmpty()) return emptyList()
        val lowerPrefix = prefix.lowercase()
        val result = ArrayList<String>(limit)
        for (i in words.indices) {
            if (normalized[i].startsWith(p) && words[i] != lowerPrefix) {
                result.add(words[i])
                if (result.size == limit) break
            }
        }
        return result
    }

    private fun normalize(s: String): String = buildString(s.length) {
        for (c in s.lowercase()) {
            append(
                when (c) {
                    'á' -> 'a'
                    'é' -> 'e'
                    'í' -> 'i'
                    'ó' -> 'o'
                    'ú', 'ü' -> 'u'
                    else -> c
                },
            )
        }
    }
}
