package com.droidstore.app.data

import org.json.JSONArray
import org.json.JSONObject

data class User(val id: String, val email: String, val name: String, val role: String, val avatarPath: String?)

data class Studio(
    val id: Int,
    val name: String,
    val description: String,
    val contactEmail: String,
    val website: String,
    val badges: List<String>,
    val bannerPath: String? = null,
) {
    companion object {
        fun from(o: JSONObject) = Studio(
            id = o.getInt("id"),
            name = o.getString("name"),
            description = o.optString("description"),
            contactEmail = o.optString("contact_email"),
            website = o.optString("website"),
            badges = o.optJSONArray("badges").strings(),
            bannerPath = o.optStringOrNull("banner_path"),
        )
    }
}

data class AppItem(
    val id: Int,
    val title: String,
    val packageName: String,
    val studioName: String?,
    val category: String,
    val shortDescription: String,
    val description: String,
    val status: String,
    val iconPath: String?,
    val bannerPath: String?,
    val screenshotPaths: List<String>,
    val versionName: String?,
    val downloads: Int,
    val ratingAverage: Double?,
    val ratingCount: Int,
    val badges: List<String>,
    val securityStatus: String?,
    val securityScore: Int?,
    val securityLimitations: List<String>,
    val supportEmail: String,
    val privacyPolicyUrl: String,
    val website: String,
    val isBeta: Boolean,
    val studioId: Int = 0,
    val studioBadges: List<String> = emptyList(),
    val restrictionReason: String = "",
) {
    companion object {
        fun from(o: JSONObject): AppItem {
            val sec = o.optJSONObject("security")
            return AppItem(
                id = o.getInt("id"),
                title = o.getString("title"),
                packageName = o.optString("package_name"),
                studioName = o.optStringOrNull("studio_name"),
                category = o.optString("category"),
                shortDescription = o.optString("short_description"),
                description = o.optString("description"),
                status = o.optString("status"),
                iconPath = o.optStringOrNull("icon_path"),
                bannerPath = o.optStringOrNull("banner_path"),
                screenshotPaths = o.optJSONArray("screenshot_paths").strings(),
                versionName = o.optStringOrNull("version_name"),
                downloads = o.optInt("downloads"),
                ratingAverage = o.optDoubleOrNull("rating_avg"),
                ratingCount = o.optInt("rating_count"),
                badges = o.optJSONArray("badges").strings(),
                securityStatus = sec?.optStringOrNull("status"),
                securityScore = sec?.optIntOrNull("score"),
                securityLimitations = sec?.optJSONArray("limitations").strings(),
                supportEmail = o.optString("support_email"),
                privacyPolicyUrl = o.optString("privacy_policy_url"),
                website = o.optString("website"),
                isBeta = o.optBoolean("is_beta", false),
                studioId = o.optInt("studio_id", 0),
                studioBadges = o.optJSONArray("studio_badges").strings(),
                restrictionReason = o.optString("restriction_reason", ""),
            )
        }
    }
}

data class RatingSummary(val average: Double?, val count: Int)

data class Review(val stars: Int, val comment: String, val userName: String) {
    companion object {
        fun from(o: JSONObject) = Review(o.getInt("stars"), o.optString("comment"), o.optString("user_name"))
    }
}

data class AppForm(
    val packageName: String,
    val title: String,
    val shortDescription: String,
    val description: String,
    val category: String,
    val website: String,
    val supportEmail: String,
    val privacyPolicyUrl: String,
    val isBeta: Boolean = false,
) {
    /** Для обновления package_name не отправляется: его нельзя менять после создания. */
    fun toJson(includePackage: Boolean): JSONObject = JSONObject().apply {
        if (includePackage) put("package_name", packageName)
        put("title", title)
        put("short_description", shortDescription)
        put("description", description)
        put("category", category)
        put("website", website)
        put("support_email", supportEmail)
        put("privacy_policy_url", privacyPolicyUrl)
        put("is_beta", isBeta)
    }
}

val CATEGORIES = listOf(
    "tools" to "Инструменты", "games" to "Игры", "productivity" to "Продуктивность",
    "education" to "Образование", "music" to "Музыка", "photo" to "Фото", "social" to "Общение",
    "finance" to "Финансы", "health" to "Здоровье", "other" to "Другое",
)

val STATUS_LABELS = mapOf(
    "draft" to "Черновик", "security_scan" to "Проверка кода", "pending_review" to "Ждёт проверки",
    "changes_requested" to "Нужны изменения", "approved" to "Одобрено", "published" to "Опубликовано",
    "rejected" to "Отклонено", "suspended" to "Приостановлено",
)

val BADGE_LABELS = mapOf(
    "verified_developer" to "Verified Developer", "verified_studio" to "Verified Studio",
    "official_app" to "Official App", "security_checked" to "Security Checked",
    "featured" to "Featured", "new_developer" to "New Developer",
    "scam" to "Скам", "beta" to "Бета",
)

val BADGE_HINTS = mapOf(
    "verified_developer" to "Личность разработчика подтверждена администрацией DroidStore.",
    "verified_studio" to "Студия подтверждена администрацией DroidStore.",
    "official_app" to "Официальное приложение, выпущенное разработчиком бренда.",
    "security_checked" to "Приложение прошло проверку безопасности. Это не гарантия отсутствия рисков.",
    "featured" to "Приложение выбрано редакцией DroidStore.",
    "new_developer" to "Разработчик недавно зарегистрирован в DroidStore.",
    "scam" to "Отмечено администрацией как мошенническое. Будьте осторожны: не вводите данные и не переводите деньги.",
    "beta" to "Бета-версия: функции могут меняться и работать не полностью.",
)

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null

internal fun JSONObject.optIntOrNull(key: String): Int? = if (has(key) && !isNull(key)) optInt(key) else null
internal fun JSONObject.optDoubleOrNull(key: String): Double? = if (has(key) && !isNull(key)) optDouble(key) else null

internal fun JSONArray?.strings(): List<String> =
    this?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
