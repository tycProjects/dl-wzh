package com.mayaai.assistant.utils

/** Pure helpers for phone numbers (unit-testable, no Android dependencies). */
object PhoneNumberNormalizer {

    /** Digits only; used to de-duplicate contacts that store the same number in different formats. */
    fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }

    /**
     * Converts a stored number into the international digits-only form that wa.me links require.
     * [defaultCountryCode] is the digits of the user's country code (e.g. "91"), or blank if unknown.
     * If no country code can be determined the digits are returned as-is (WhatsApp may reject them).
     */
    fun toInternational(raw: String, defaultCountryCode: String): String {
        val cc = digitsOnly(defaultCountryCode)
        val trimmed = raw.trim()
        val digits = digitsOnly(trimmed)
        if (digits.isEmpty()) return ""
        return when {
            trimmed.startsWith("+") -> digits
            digits.startsWith("00") -> digits.removePrefix("00")
            cc.isEmpty() -> digits.removePrefix("0")
            digits.startsWith(cc) && digits.length > 10 -> digits
            digits.startsWith("0") -> cc + digits.removePrefix("0")
            else -> cc + digits
        }
    }
}
