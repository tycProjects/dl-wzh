package com.example.core

import java.net.URI

data class GuardrailResult(
    val sanitizedText: String,
    val redactedCount: Int,
    val redactionCategories: List<String>
)

object GuardrailsEngine {
    private val emailRegex = Regex("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}")
    private val phoneRegex = Regex("(?<!\\d)(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(?\\d{3}\\)?[\\s.-]?)\\d{3}[\\s.-]?\\d{4}(?!\\d)")
    private val secretKeyRegex = Regex("\\b(?:sk-[a-zA-Z0-9_\\-]{16,}|AIza[0-9A-Za-z_\\-]{20,}|ghp_[0-9A-Za-z]{20,}|xox[baprs]-[0-9A-Za-z\\-]{12,})\\b")
    private val cardLikeRegex = Regex("\\b(?:\\d{4}[\\s-]?){3}\\d{4}\\b")

    fun scrubPii(input: String, enabled: Boolean): GuardrailResult {
        if (!enabled || input.isBlank()) {
            return GuardrailResult(input, 0, emptyList())
        }
        var current = input
        var count = 0
        val categories = mutableListOf<String>()

        fun applyRule(regex: Regex, replacement: String, label: String) {
            val matches = regex.findAll(current).count()
            if (matches > 0) {
                count += matches
                categories.add(label)
                current = regex.replace(current, replacement)
            }
        }

        applyRule(secretKeyRegex, "[REDACTED_API_KEY]", "API Key")
        applyRule(emailRegex, "[REDACTED_EMAIL]", "Email")
        applyRule(cardLikeRegex, "[REDACTED_CARD]", "Card Number")
        applyRule(phoneRegex, "[REDACTED_PHONE]", "Phone")

        return GuardrailResult(
            sanitizedText = current,
            redactedCount = count,
            redactionCategories = categories
        )
    }

    /**
     * Validates a user-configured secondary AI endpoint URL to enforce HTTPS
     * and block SSRF targets such as loopback, link-local metadata, or private ranges.
     */
    fun validateExternalEndpointUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Endpoint URL cannot be empty."))
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Malformed endpoint URL."))
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return Result.failure(IllegalArgumentException("Endpoint URL must use HTTPS for secure API key transmission."))
        }
        val host = uri.host?.lowercase()
            ?: return Result.failure(IllegalArgumentException("Endpoint URL must include a valid host."))

        val blockedHost = host == "localhost" ||
            host == "127.0.0.1" ||
            host == "::1" ||
            host == "0.0.0.0" ||
            host == "169.254.169.254" ||
            host.startsWith("10.") ||
            host.startsWith("192.168.") ||
            host.startsWith("169.254.") ||
            host.matches(Regex("^172\\.(1[6-9]|2\\d|3[0-1])\\..*")) ||
            host.endsWith(".local") ||
            host.endsWith(".internal")

        if (blockedHost) {
            return Result.failure(
                IllegalArgumentException("Private, loopback, or metadata hosts are blocked for security.")
            )
        }
        return Result.success(trimmed)
    }
}
