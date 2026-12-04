package com.droidstore.app.data

/**
 * Подключение к Supabase. Здесь только публичный (publishable) ключ — он безопасен в приложении.
 * Секретный service_role ключ в приложение НЕ кладётся никогда.
 */
object Config {
    const val SUPABASE_URL = "https://jgcrvnwoxlupzreonhzd.supabase.co"
    const val SUPABASE_KEY = "sb_publishable_4aYO2O0RXTND5dN-1VoZ-Q_FKmjur5I"

    /** Версия сборки. Поднимайте при каждой новой сборке, чтобы видеть, какая установлена. */
    const val APP_VERSION = "0.21.0 (сборка 21)"
    /** Страница перехода для ссылок «Поделиться»: Supabase Edge Function open (см. supabase/functions/open). */
    const val SHARE_PAGE_URL = "$SUPABASE_URL/functions/v1/open"
}
