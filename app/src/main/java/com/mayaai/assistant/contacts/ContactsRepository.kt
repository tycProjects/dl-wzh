package com.mayaai.assistant.contacts

import android.content.Context
import android.provider.ContactsContract
import com.mayaai.assistant.utils.PhoneNumberNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ContactMatch(val name: String, val number: String)

@Singleton
class ContactsRepository @Inject constructor(@ApplicationContext private val context: Context) {

    /**
     * Finds contacts whose display name contains [name] (or a common family alias of it). Requires READ_CONTACTS
     * (the caller checks). Duplicates (same number stored twice) are merged; if exactly one name matches exactly
     * it wins over partial matches.
     */
    suspend fun search(name: String): List<ContactMatch> = withContext(Dispatchers.IO) {
        val needle = name.trim()
        if (needle.isEmpty()) return@withContext emptyList()
        val terms = linkedSetOf<String>().apply { addAll(ContactAliases.variants(needle)) }

        val found = LinkedHashMap<String, ContactMatch>() // keyed by digits to drop duplicates
        // Aliases (not the spoken word) must match the whole saved name, so "ma" never matches "Sharma".
        for (term in terms) {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf(if (term.equals(needle, ignoreCase = true)) "%$term%" else term),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            ) ?: continue
            cursor.use { c ->
                val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (nameIdx < 0 || numIdx < 0) return@use
                while (c.moveToNext()) {
                    val n = c.getString(nameIdx).orEmpty()
                    val num = c.getString(numIdx).orEmpty()
                    val key = PhoneNumberNormalizer.digitsOnly(num).takeLast(10)
                    if (n.isNotBlank() && key.isNotEmpty() && key !in found) found[key] = ContactMatch(n, num)
                }
            }
        }
        val all = found.values.toList()
        val exact = all.filter { it.name.equals(needle, ignoreCase = true) }
        if (exact.isNotEmpty()) exact else all
    }
}
