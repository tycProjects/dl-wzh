package com.hoangsub.core.model

data class LanguageOption(
    val tag: String,
    val label: String,
)

object Languages {
    val common: List<LanguageOption> = listOf(
        LanguageOption("vi", "Tiếng Việt"),
        LanguageOption("en", "Tiếng Anh"),
        LanguageOption("zh", "Tiếng Trung"),
        LanguageOption("ja", "Tiếng Nhật"),
        LanguageOption("ko", "Tiếng Hàn"),
        LanguageOption("th", "Tiếng Thái"),
        LanguageOption("id", "Tiếng Indonesia"),
        LanguageOption("fr", "Tiếng Pháp"),
        LanguageOption("es", "Tiếng Tây Ban Nha"),
        LanguageOption("de", "Tiếng Đức"),
        LanguageOption("pt", "Tiếng Bồ Đào Nha"),
        LanguageOption("ru", "Tiếng Nga"),
        LanguageOption("ar", "Tiếng Ả Rập"),
        LanguageOption("hi", "Tiếng Hindi"),
    )

    val source: List<LanguageOption> = listOf(LanguageOption("auto", "Tự động nhận diện")) + common

    fun label(tag: String): String {
        if (tag.equals("auto", ignoreCase = true)) return "Tự động"
        return common.firstOrNull { it.tag.equals(tag, ignoreCase = true) }?.label ?: tag
    }

    fun isSupported(tag: String): Boolean =
        tag.equals("auto", true) || common.any { it.tag.equals(tag, true) }
}
