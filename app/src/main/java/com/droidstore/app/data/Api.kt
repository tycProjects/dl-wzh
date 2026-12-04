package com.droidstore.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

class ApiException(val status: Int, message: String) : Exception(message)

private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Клиент Supabase: авторизация, таблицы (PostgREST), файлы (Storage), функции. */
object Api {
    private const val JSON = "application/json"
    private val base: String get() = Config.SUPABASE_URL.trimEnd('/')

    @Volatile var accessToken: String? = null
    @Volatile var refreshToken: String? = null
    @Volatile var userId: String? = null
    @Volatile var userEmail: String? = null

    fun restore(access: String?, refresh: String?, uid: String?, email: String?) {
        accessToken = access
        refreshToken = refresh
        userId = uid
        userEmail = email
    }

    private fun rawRequest(
        method: String,
        url: String,
        body: ByteArray?,
        contentType: String?,
        extra: Map<String, String> = emptyMap(),
    ): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 120_000
            setRequestProperty("apikey", Config.SUPABASE_KEY)
            setRequestProperty("Authorization", "Bearer " + (accessToken ?: Config.SUPABASE_KEY))
            if (contentType != null) setRequestProperty("Content-Type", contentType)
            extra.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                outputStream.use { it.write(body) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        return code to stream?.bufferedReader()?.use { it.readText() }.orEmpty()
    }

    /** Обновляет access-токен по refresh-токену. Возвращает true, если получилось. */
    private fun refreshSession(): Boolean {
        val refresh = refreshToken ?: return false
        val body = JSONObject().put("refresh_token", refresh).toString().toByteArray()
        val (code, text) = rawRequest("POST", "$base/auth/v1/token?grant_type=refresh_token", body, JSON)
        if (code !in 200..299) return false
        applySession(JSONObject(text))
        return true
    }

    /**
     * Повтор чтения (GET) при сбое сети или временной недоступности сервера (502, 503, 504).
     * Записи (POST, PATCH, DELETE) не повторяются, чтобы не создать дубликаты.
     */
    private suspend fun retryRead(method: String, block: () -> Pair<Int, String>): Pair<Int, String> {
        val attempts = if (method == "GET") 3 else 1
        var last: Pair<Int, String>? = null
        var lastError: java.io.IOException? = null
        for (i in 0 until attempts) {
            try {
                val result = block()
                last = result
                if (result.first !in listOf(502, 503, 504) || i == attempts - 1) return result
            } catch (e: java.io.IOException) {
                lastError = e
                if (i == attempts - 1) throw e
            }
            delay(if (i == 0) 1000L else 3000L)
        }
        return last ?: throw (lastError ?: java.io.IOException("Нет ответа от сервера"))
    }

    private suspend fun send(
        method: String,
        url: String,
        body: ByteArray? = null,
        contentType: String? = null,
        extra: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        var (code, text) = retryRead(method) { rawRequest(method, url, body, contentType, extra) }
        if (code == 401 && refreshSession()) {
            val retry = rawRequest(method, url, body, contentType, extra)
            code = retry.first
            text = retry.second
        }
        if (code == 401) {
            // Сессия не обновилась: сбрасываем вход и просим войти снова
            expireSession()
            throw ApiException(401, "session_expired")
        }
        if (code !in 200..299) throw ApiException(code, errorCode(text, code))
        text
    }

    /** Вызывается, когда вход истёк и его нельзя обновить. Выполняется в главном потоке. */
    @Volatile var onSessionExpired: (() -> Unit)? = null

    private fun expireSession() {
        accessToken = null
        refreshToken = null
        userId = null
        android.os.Handler(android.os.Looper.getMainLooper()).post { onSessionExpired?.invoke() }
    }

    /** Код ошибки для экранов: error_code от Supabase, иначе текст сообщения. */
    private fun errorCode(text: String, code: Int): String {
        if (text.contains("Requested function was not found", true)) {
            return "Функция не найдена на сервере. Выполните ALL_IN_ONE.sql и задеплойте scan-apk."
        }
        return errorCodeRaw(text, code)
    }

    private fun errorCodeRaw(text: String, code: Int): String = runCatching {
        val o = JSONObject(text)
        o.optString("error_code").ifEmpty { null }
            ?: listOf("msg", "message", "error_description", "error").firstNotNullOfOrNull { k ->
                o.optString(k).ifEmpty { null }
            }
            ?: "HTTP $code"
    }.getOrElse { "HTTP $code" }

    private fun applySession(o: JSONObject) {
        accessToken = o.getString("access_token")
        refreshToken = o.optString("refresh_token").ifEmpty { null }
        val u = o.getJSONObject("user")
        userId = u.getString("id")
        userEmail = u.optString("email")
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun JSONObject.bytes() = toString().toByteArray(Charsets.UTF_8)
    private fun JSONArray.bytes() = toString().toByteArray(Charsets.UTF_8)
    private fun <T> JSONArray.items(transform: (JSONObject) -> T): List<T> =
        (0 until length()).map { transform(getJSONObject(it)) }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun requireUser(): String = userId ?: throw ApiException(401, "not_logged_in")

    // ----- Вход и регистрация -----
    /** Есть ли активная сессия. */
    val isLoggedIn: Boolean get() = accessToken != null

    /**
     * Регистрация по имени пользователя. Почта необязательна: без неё используется служебный адрес
     * имя@droidstore.app. Подтверждение почты в Supabase должно быть отключено.
     */
    suspend fun register(username: String, password: String, email: String) {
        val name = username.trim()
        val taken = JSONArray(send("GET", "$base/rest/v1/profiles?select=id&name=eq.${enc(name)}&limit=1")).length() > 0
        if (taken) throw ApiException(409, "username_taken")
        val login = email.trim().ifBlank { "$name@droidstore.app" }
        val body = JSONObject().put("email", login).put("password", password)
            .put("data", JSONObject().put("name", name))
        val text = send("POST", "$base/auth/v1/signup", body.bytes(), JSON)
        val o = JSONObject(text)
        if (o.has("access_token")) applySession(o)
    }

    /** Вход по email или имени пользователя. Для имени используется служебный адрес. */
    suspend fun loginEmail(identifier: String, password: String) {
        val id = identifier.trim()
        val email = if (id.contains("@")) id else "$id@droidstore.app"
        val body = JSONObject().put("email", email).put("password", password)
        applySession(JSONObject(send("POST", "$base/auth/v1/token?grant_type=password", body.bytes(), JSON)))
    }

    suspend fun logout() {
        runCatching { send("POST", "$base/auth/v1/logout", null, null) }
        accessToken = null
        refreshToken = null
        userId = null
        userEmail = null
    }

    // ----- Профиль -----
    suspend fun me(): User {
        val uid = requireUser()
        val p = JSONArray(send("GET", "$base/rest/v1/profiles?id=eq.$uid&select=*")).getJSONObject(0)
        return User(
            id = uid,
            email = userEmail.orEmpty(),
            name = p.optString("name"),
            role = p.optString("role", "user"),
            avatarPath = p.optStringOrNull("avatar_path"),
        )
    }

    /** Загружает новую аватарку и привязывает её к профилю. */
    suspend fun setAvatar(bytes: ByteArray, mime: String) {
        val uid = requireUser()
        val path = uploadImage("avatar", bytes, mime)
        send(
            "PATCH", "$base/rest/v1/profiles?id=eq.$uid", JSONObject().put("avatar_path", path).bytes(), JSON,
            mapOf("Prefer" to "return=minimal"),
        )
    }

    // ----- Каталог и приложения -----
    suspend fun catalog(query: String, sort: String, category: String? = null): List<AppItem> {
        val order = when (sort) {
            "rating" -> "rating_avg.desc.nullslast"
            "new" -> "published_at.desc.nullslast"
            else -> "downloads.desc"
        }
        val search = if (query.isBlank()) "" else "&title=ilike.*${enc(query.trim())}*"
        val cat = if (category.isNullOrBlank()) "" else "&category=eq.${enc(category)}"
        val text = send("GET", "$base/rest/v1/app_catalog?select=*&status=in.(published,suspended)$search$cat&order=$order&limit=100")
        return JSONArray(text).items { AppItem.from(it) }
    }

    suspend fun appDetail(id: Int): AppItem {
        val catalog = JSONArray(send("GET", "$base/rest/v1/app_catalog?select=*&id=eq.$id"))
        if (catalog.length() > 0) return AppItem.from(catalog.getJSONObject(0))
        val own = JSONArray(send("GET", "$base/rest/v1/apps?select=*&id=eq.$id"))
        if (own.length() == 0) throw ApiException(404, "app_not_found")
        return AppItem.from(own.getJSONObject(0))
    }

    suspend fun ratings(id: Int): Pair<RatingSummary, List<Review>> {
        val list = JSONArray(send("GET", "$base/rest/v1/ratings_public?select=*&app_id=eq.$id&order=updated_at.desc"))
            .items { Review.from(it) }
        val avg = if (list.isEmpty()) null else Math.round(list.map { it.stars }.average() * 10) / 10.0
        return RatingSummary(avg, list.size) to list
    }

    /** Студия текущего пользователя владеет этим приложением? */
    suspend fun isOwnApp(studioId: Int): Boolean {
        val uid = requireUser()
        val arr = JSONArray(send("GET", "$base/rest/v1/studios?select=owner_id&id=eq.$studioId"))
        return arr.length() > 0 && arr.getJSONObject(0).optString("owner_id") == uid
    }

    suspend fun rate(id: Int, stars: Int, comment: String, studioId: Int = 0): RatingSummary {
        val uid = requireUser()
        if (studioId > 0 && isOwnApp(studioId)) throw ApiException(403, "own_app")
        val row = JSONObject().put("app_id", id).put("user_id", uid).put("stars", stars).put("comment", comment)
        send(
            "POST", "$base/rest/v1/ratings?on_conflict=app_id,user_id", JSONArray().put(row).bytes(), JSON,
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        )
        return ratings(id).first
    }

    suspend fun report(id: Int, reason: String, description: String) {
        val row = JSONObject().put("app_id", id).put("reason", reason).put("description", description)
        send("POST", "$base/rest/v1/reports", row.bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Ссылка на APK, действует 1 час. Файлы приватные: скачать можно только опубликованное приложение. */
    suspend fun downloadUrl(appId: Int): String {
        send("POST", "$base/rest/v1/rpc/increment_downloads", JSONObject().put("p_app_id", appId).bytes(), JSON)
        val ver = JSONArray(
            send("GET", "$base/rest/v1/app_versions?select=apk_path&app_id=eq.$appId&closed=eq.false&order=version_code.desc&limit=1"),
        )
        if (ver.length() == 0) throw ApiException(404, "version_not_found")
        val path = ver.getJSONObject(0).getString("apk_path")
        val signed = JSONObject(
            send("POST", "$base/storage/v1/object/sign/apk/$path", JSONObject().put("expiresIn", 3600).bytes(), JSON),
        ).getString("signedURL")
        return "$base/storage/v1$signed"
    }

    // ----- Студии -----
    suspend fun myStudios(): List<Studio> {
        val uid = requireUser()
        return JSONArray(send("GET", "$base/rest/v1/studios?select=*&owner_id=eq.$uid")).items { Studio.from(it) }
    }

    suspend fun createStudio(name: String, description: String, email: String, website: String): Studio {
        val body = JSONObject().put("name", name).put("description", description)
            .put("contact_email", email).put("website", website)
        val text = send("POST", "$base/rest/v1/studios?select=*", body.bytes(), JSON, mapOf("Prefer" to "return=representation"))
        return Studio.from(JSONArray(text).getJSONObject(0))
    }

    suspend fun studioApps(studioId: Int): List<AppItem> =
        JSONArray(send("GET", "$base/rest/v1/app_catalog?select=*&studio_id=eq.$studioId&order=id.desc"))
            .items { AppItem.from(it) }

    /** Повторный запуск проверки кода для приложения, застрявшего на «Проверка кода». */
    suspend fun rescan(appId: Int) {
        send("POST", "$base/functions/v1/scan-apk", JSONObject().put("app_id", appId).bytes(), JSON)
    }

    suspend fun createApp(studioId: Int, form: AppForm): AppItem {
        val body = form.toJson(includePackage = true).put("studio_id", studioId)
        val text = try {
            send("POST", "$base/rest/v1/apps?select=*", JSONArray().put(body).bytes(), JSON, mapOf("Prefer" to "return=representation"))
        } catch (e: ApiException) {
            val msg = e.message.orEmpty()
            if (msg.contains("apps_package_name_key", true) || msg.contains("duplicate key", true) || msg.contains("23505")) {
                throw IllegalStateException(
                    "Такой package name уже занят другим приложением. Укажите другой, например ${form.packageName}2 или com.ваша_студия.название.",
                )
            }
            throw e
        }
        return AppItem.from(JSONArray(text).getJSONObject(0))
    }

    suspend fun updateApp(appId: Int, form: AppForm, iconPath: String?, screenshotPaths: List<String>, bannerPath: String? = null): AppItem {
        val body = form.toJson(includePackage = false).put("screenshot_paths", JSONArray(screenshotPaths))
        if (iconPath != null) body.put("icon_path", iconPath)
        if (bannerPath != null) body.put("banner_path", bannerPath)
        val text = send(
            "PATCH", "$base/rest/v1/apps?id=eq.$appId&select=*", body.bytes(), JSON,
            mapOf("Prefer" to "return=representation"),
        )
        return AppItem.from(JSONArray(text).getJSONObject(0))
    }

    /**
     * Загружает APK в приватное хранилище и записывает версию.
     * onProgress получает долю от 0 до 1 (на главном потоке), чтобы показать реальный прогресс.
     */
    suspend fun uploadApk(
        appId: Int,
        bytes: ByteArray,
        versionCode: Int,
        versionName: String,
        notes: String,
        onProgress: (Float) -> Unit = {},
    ) {
        val uid = requireUser()
        // Метка времени в пути: повторная загрузка не конфликтует с файлом прошлой версии
        val path = "$uid/$appId/$versionCode-${System.currentTimeMillis()}.apk"
        try {
            withContext(Dispatchers.IO) {
                val conn = (URL("$base/storage/v1/object/apk/$path").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 120_000
                    setRequestProperty("apikey", Config.SUPABASE_KEY)
                    setRequestProperty("Authorization", "Bearer " + (accessToken ?: Config.SUPABASE_KEY))
                    setRequestProperty("Content-Type", "application/vnd.android.package-archive")
                    setRequestProperty("x-upsert", "false")
                    doOutput = true
                    setFixedLengthStreamingMode(bytes.size)
                }
                conn.outputStream.use { out ->
                    var sent = 0
                    val chunk = 64 * 1024
                    while (sent < bytes.size) {
                        val n = minOf(chunk, bytes.size - sent)
                        out.write(bytes, sent, n)
                        sent += n
                        val fraction = sent.toFloat() / bytes.size
                        withContext(Dispatchers.Main) { onProgress(fraction) }
                    }
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val text = (conn.errorStream ?: conn.inputStream).bufferedReader().use { it.readText() }
                    throw ApiException(code, errorCode(text, code))
                }
            }
            val row = JSONObject()
                .put("app_id", appId).put("version_code", versionCode).put("version_name", versionName)
                .put("release_notes", notes).put("apk_path", path)
                .put("size_bytes", bytes.size).put("sha256", sha256Hex(bytes))
            send("POST", "$base/rest/v1/app_versions", JSONArray().put(row).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
        } catch (e: ApiException) {
            val msg = e.message.orEmpty()
            if (msg.contains("already exists", true) || msg.contains("duplicate", true) || msg.contains("23505")) {
                throw IllegalStateException("Версия с номером $versionCode уже загружена. Укажите больший номер версии.")
            }
            throw e
        } catch (e: java.io.IOException) {
            throw IllegalStateException(
                "Соединение прервано при загрузке APK. Проверьте интернет. Если файл больше 50 МБ, " +
                    "увеличьте лимит в Supabase: Storage → Settings → File size limit.",
            )
        }
    }

    /** Загружает картинку (иконка, баннер, скриншот) и возвращает путь в хранилище. */
    suspend fun uploadImage(kind: String, bytes: ByteArray, mime: String): String {
        val uid = requireUser()
        if (mime.startsWith("video") && bytes.size > 100 * 1024 * 1024) {
            throw IllegalStateException("Видео больше 100 МБ. Выберите файл меньшего размера.")
        }
        val ext = when (mime) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            else -> "jpg"
        }
        val path = "$uid/$kind-${System.currentTimeMillis()}.$ext"
        send("POST", "$base/storage/v1/object/public-media/$path", bytes, mime, mapOf("x-upsert" to "false"))
        return path
    }

    /** Загружает баннер студии и сохраняет путь в студии. */
    suspend fun setStudioBanner(studioId: Int, bytes: ByteArray, mime: String) {
        val path = uploadImage("banner", bytes, mime)
        send("PATCH", "$base/rest/v1/studios?id=eq.$studioId", JSONObject().put("banner_path", path).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Публичный адрес картинки. Пустой путь даёт null. */
    fun imageUrl(path: String?): String? = path?.let { "$base/storage/v1/object/public/public-media/$it" }

    /** Отправка на модерацию: приложение само анализирует APK и ставит оценку 0–100. Возвращает код заявки. */
    suspend fun submit(appId: Int): String {
        val code = send("POST", "$base/rest/v1/rpc/submit_app", JSONObject().put("p_app_id", appId).bytes(), JSON)
        // Проверка кода идёт на сервере долго (скачивание и разбор APK), поэтому не ждём её здесь:
        // заявка уже отправлена, статус обновится сам.
        backgroundScope.launch {
            runCatching { send("POST", "$base/functions/v1/scan-apk", JSONObject().put("app_id", appId).bytes(), JSON) }
        }
        return code.trim().trim('"')
    }

    /** Удаление приложения владельцем (кроме опубликованного): сначала файлы APK, потом запись. */
    suspend fun deleteApp(appId: Int) {
        val vers = JSONArray(send("GET", "$base/rest/v1/app_versions?select=apk_path&app_id=eq.$appId"))
        for (i in 0 until vers.length()) {
            val path = vers.getJSONObject(i).getString("apk_path")
            runCatching {
                send("DELETE", "$base/storage/v1/object/apk", JSONObject().put("prefixes", JSONArray().put(path)).bytes(), JSON)
            }
        }
        send("DELETE", "$base/rest/v1/apps?id=eq.$appId", null, null)
    }

    // ----- Администрирование (модераторы и администраторы; права проверяются в базе) -----
    suspend fun allApps(): List<AppItem> =
        JSONArray(send("GET", "$base/rest/v1/apps?select=*&order=created_at.desc&limit=500")).items { AppItem.from(it) }

    suspend fun adminApps(status: String): List<AppItem> =
        JSONArray(send("GET", "$base/rest/v1/apps?select=*&status=eq.$status&order=created_at.desc")).items { AppItem.from(it) }

    suspend fun moderate(appId: Int, action: String, reason: String?) {
        val body = JSONObject().put("p_app_id", appId).put("p_action", action).put("p_reason", reason ?: JSONObject.NULL)
        send("POST", "$base/rest/v1/rpc/moderate_app", body.bytes(), JSON)
    }

    suspend fun reports(): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/reports?select=*&order=created_at.desc&limit=200")).items { it }

    suspend fun setReportStatus(id: Int, status: String) {
        send("POST", "$base/rest/v1/rpc/set_report_status", JSONObject().put("p_id", id).put("p_status", status).bytes(), JSON)
    }

    suspend fun members(): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/profiles?select=*&order=created_at.desc&limit=500")).items { it }

    suspend fun setMember(userId: String, role: String, blocked: Boolean) {
        val body = JSONObject().put("p_user", userId).put("p_role", role).put("p_blocked", blocked)
        send("POST", "$base/rest/v1/rpc/set_user_role", body.bytes(), JSON)
    }

    suspend fun setBadge(kind: String, id: Int, badge: String, on: Boolean) {
        val body = JSONObject().put("p_kind", kind).put("p_id", id).put("p_badge", badge).put("p_on", on)
        send("POST", "$base/rest/v1/rpc/set_badge", body.bytes(), JSON)
    }

    suspend fun auditLog(): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/audit_log?select=*&order=created_at.desc&limit=100")).items { it }

    // ----- Галочки и оценки (админ) -----
    suspend fun setPersonBadge(userId: String, badge: String, on: Boolean) {
        val body = JSONObject().put("p_user", userId).put("p_badge", badge).put("p_on", on)
        send("POST", "$base/rest/v1/rpc/set_person_badge", body.bytes(), JSON)
    }

    suspend fun setEntityRating(kind: String, target: String, stars: Int) {
        val body = JSONObject().put("p_kind", kind).put("p_target", target).put("p_stars", stars)
        send("POST", "$base/rest/v1/rpc/set_entity_rating", body.bytes(), JSON)
    }

    /** Средняя оценка студии или человека, null если оценок нет. */
    suspend fun entityRating(kind: String, target: String): Double? {
        val arr = JSONArray(send("GET", "$base/rest/v1/entity_ratings?select=stars&kind=eq.$kind&target=eq.${enc(target)}"))
        if (arr.length() == 0) return null
        return (0 until arr.length()).map { arr.getJSONObject(it).getInt("stars") }.average()
    }

    suspend fun allStudios(): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/studios?select=*&order=created_at.desc&limit=500")).items { it }

    /** Мягкое удаление приложения администратором. Причина необязательна. */
    suspend fun removeApp(appId: Int, reason: String?) {
        val body = JSONObject().put("p_app_id", appId).put("p_reason", reason ?: JSONObject.NULL)
        send("POST", "$base/rest/v1/rpc/remove_app", body.bytes(), JSON)
    }

    // ----- Переписка -----
    /** Все мои сообщения (входящие и исходящие), новые сверху. */
    suspend fun myMessages(): List<JSONObject> {
        val uid = requireUser()
        return JSONArray(send("GET", "$base/rest/v1/messages?select=*&or=(sender.eq.$uid,recipient.eq.$uid)&order=created_at.desc&limit=300"))
            .items { it }
    }

    /** Переписка с одним пользователем, по времени. */
    suspend fun thread(peerId: String): List<JSONObject> {
        val uid = requireUser()
        val filter = "or=(and(sender.eq.$uid,recipient.eq.$peerId),and(sender.eq.$peerId,recipient.eq.$uid))"
        return JSONArray(send("GET", "$base/rest/v1/messages?select=*&$filter&order=created_at.asc&limit=300")).items { it }
    }

    suspend fun sendMessage(recipient: String, body: String) {
        val row = JSONObject().put("recipient", recipient).put("body", body)
        send("POST", "$base/rest/v1/messages", JSONArray().put(row).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Имена пользователей по их id. */
    suspend fun profileNames(ids: List<String>): Map<String, String> {
        if (ids.isEmpty()) return emptyMap()
        val list = ids.distinct().joinToString(",")
        val arr = JSONArray(send("GET", "$base/rest/v1/profiles?select=id,name&id=in.($list)"))
        return (0 until arr.length()).associate { arr.getJSONObject(it).getString("id") to arr.getJSONObject(it).optString("name") }
    }

    /** Поиск пользователей по имени, чтобы начать переписку. */
    suspend fun searchProfiles(query: String): List<JSONObject> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return JSONArray(send("GET", "$base/rest/v1/profiles?select=id,name,badges&name=ilike.*${enc(q)}*&limit=20")).items { it }
    }

    /** Id аккаунта поддержки: владелец или администратор. */
    suspend fun supportUserId(): String? {
        val arr = JSONArray(send("GET", "$base/rest/v1/profiles?select=id&role=in.(owner,admin)&limit=1"))
        return if (arr.length() > 0) arr.getJSONObject(0).getString("id") else null
    }

    /** Скачивает APK в кэш приложения с реальным прогрессом. onProgress: доля от 0 до 1 (главный поток). */
    suspend fun downloadApk(appId: Int, cacheDir: java.io.File, onProgress: (Float) -> Unit): java.io.File {
        val url = downloadUrl(appId)
        val dir = java.io.File(cacheDir, "apk").apply { mkdirs() }
        val file = java.io.File(dir, "app-$appId.apk")
        withContext(Dispatchers.IO) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
            }
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val fraction = (done.toFloat() / total).coerceIn(0f, 1f)
                            withContext(Dispatchers.Main) { onProgress(fraction) }
                        }
                    }
                }
            }
        }
        return file
    }

    /** Данные студии по id. */
    suspend fun studioInfo(studioId: Int): Studio =
        Studio.from(JSONArray(send("GET", "$base/rest/v1/studios?select=*&id=eq.$studioId")).getJSONObject(0))

    /** Опубликованные приложения студии (для страницы студии). */
    suspend fun studioPublicApps(studioId: Int): List<AppItem> =
        JSONArray(send("GET", "$base/rest/v1/app_catalog?select=*&studio_id=eq.$studioId&status=eq.published&order=published_at.desc"))
            .items { AppItem.from(it) }

    /** Заблокирован ли аккаунт администратором. */
    suspend fun isBlocked(): Boolean {
        val uid = requireUser()
        val arr = JSONArray(send("GET", "$base/rest/v1/profiles?select=blocked&id=eq.$uid"))
        return arr.length() > 0 && arr.getJSONObject(0).optBoolean("blocked", false)
    }

    /** Письмо для смены пароля на почту аккаунта. Работает только для аккаунтов с настоящей почтой. */
    suspend fun resetPassword(email: String) {
        send("POST", "$base/auth/v1/recover", JSONObject().put("email", email.trim()).bytes(), JSON)
    }

    /** Активные события (подборки), новые сверху. */
    suspend fun events(): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/events?select=*&active=eq.true&order=created_at.desc")).items { it }

    /** Приложения для подборки «топ» по колонке: downloads, rating_avg, published_at. */
    suspend fun topApps(order: String, limit: Int = 5): List<AppItem> =
        JSONArray(send("GET", "$base/rest/v1/app_catalog?select=*&status=eq.published&order=$order.desc.nullslast&limit=$limit"))
            .items { AppItem.from(it) }

    /** Приложения по списку id (для события с выбранными приложениями). */
    suspend fun appsByIds(ids: List<Int>): List<AppItem> {
        if (ids.isEmpty()) return emptyList()
        return JSONArray(send("GET", "$base/rest/v1/app_catalog?select=*&status=eq.published&id=in.(${ids.joinToString(",")})"))
            .items { AppItem.from(it) }
    }

    /** Создание события (только администратор). */
    suspend fun createEvent(title: String, body: String, kind: String, appIds: List<Int>, imagePath: String? = null, videoPath: String? = null, options: List<String> = emptyList()) {
        val row = JSONObject()
            .put("title", title.trim()).put("body", body.trim()).put("kind", kind)
            .put("app_ids", JSONArray(appIds))
            .put("options", JSONArray(options))
            .put("image_path", imagePath ?: JSONObject.NULL)
            .put("video_path", videoPath ?: JSONObject.NULL)
        send("POST", "$base/rest/v1/events", JSONArray().put(row).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Удаление события (только администратор). */
    suspend fun deleteEvent(id: Long) {
        send("DELETE", "$base/rest/v1/events?id=eq.$id", null, null)
    }

    /** Ссылка приложения для отправки: открывается в DroidStore. */
    fun appShareLink(appId: Int): String = "${Config.SHARE_PAGE_URL}?app=$appId"

    /** Сохраняет токен устройства для уведомлений текущего пользователя. */
    suspend fun saveToken(token: String) {
        val uid = requireUser()
        val row = JSONObject().put("token", token).put("user_id", uid)
        send("POST", "$base/rest/v1/push_tokens?on_conflict=token", JSONArray().put(row).bytes(), JSON,
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"))
    }

    /** Технические работы: включены ли и текст для пользователей. */
    suspend fun maintenance(): Pair<Boolean, String> {
        val arr = JSONArray(send("GET", "$base/rest/v1/app_settings?select=value&key=eq.maintenance"))
        if (arr.length() == 0) return false to ""
        val v = arr.getJSONObject(0).getJSONObject("value")
        return v.optBoolean("enabled", false) to v.optString("message", "")
    }

    /** Включить или выключить технические работы (только администратор). */
    suspend fun setMaintenance(enabled: Boolean, message: String) {
        val value = JSONObject().put("enabled", enabled).put("message", message)
        val row = JSONObject().put("key", "maintenance").put("value", value)
        send("POST", "$base/rest/v1/app_settings?on_conflict=key", JSONArray().put(row).bytes(), JSON,
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"))
    }

    /** Последняя версия приложения, которую задал администратор: (версия, ссылка на APK). */
    suspend fun latestUpdate(): Pair<String, String>? {
        val arr = JSONArray(send("GET", "$base/rest/v1/app_settings?select=value&key=eq.app_update"))
        if (arr.length() == 0) return null
        val v = arr.getJSONObject(0).getJSONObject("value")
        val version = v.optString("version", "")
        val url = v.optString("url", "")
        return if (version.isBlank() || url.isBlank()) null else version to url
    }

    /** Последняя опубликованная версия приложения: (код версии, название версии). */
    suspend fun latestVersion(appId: Int): Pair<Int, String>? {
        val arr = JSONArray(send("GET", "$base/rest/v1/app_versions?select=version_code,version_name&app_id=eq.$appId&closed=eq.false&order=version_code.desc&limit=1"))
        if (arr.length() == 0) return null
        val row = arr.getJSONObject(0)
        return row.getInt("version_code") to row.optString("version_name")
    }

    /** Текст правил и политики конфиденциальности (задаёт администратор). */
    suspend fun policyText(): String {
        val arr = JSONArray(send("GET", "$base/rest/v1/app_settings?select=value&key=eq.policy"))
        if (arr.length() == 0) return DEFAULT_POLICY
        return arr.getJSONObject(0).getJSONObject("value").optString("text", DEFAULT_POLICY)
    }

    suspend fun setPolicyText(text: String) {
        val row = JSONObject().put("key", "policy").put("value", JSONObject().put("text", text))
        send("POST", "$base/rest/v1/app_settings?on_conflict=key", JSONArray().put(row).bytes(), JSON,
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"))
    }

    val DEFAULT_POLICY = """Правила DroidStore: не публикуйте вредоносные приложения, не вводите пользователей в заблуждение и не нарушайте авторские права. Администрация может скрыть приложение или ограничить аккаунт. Платформа проверяет код автоматически и не отвечает за действия разработчика. Персональные данные используются только для работы аккаунта."""

    /** Число скачиваний по дням за последние [days] дней: пары (дата dd.MM, количество). */
    suspend fun downloadsByDay(days: Int = 14): List<Pair<String, Int>> {
        val since = java.time.LocalDate.now().minusDays((days - 1).toLong())
        val arr = JSONArray(send("GET", "$base/rest/v1/download_events?select=created_at&created_at=gte.${since}&limit=10000"))
        val counts = HashMap<String, Int>()
        for (i in 0 until arr.length()) {
            val day = arr.getJSONObject(i).optString("created_at").take(10)
            counts[day] = (counts[day] ?: 0) + 1
        }
        return (0 until days).map { offset ->
            val d = since.plusDays(offset.toLong())
            d.toString() to (counts[d.toString()] ?: 0)
        }.map { (iso, n) ->
            val parts = iso.split("-")
            "${parts[2]}.${parts[1]}" to n
        }
    }

    /** Блокировка или разблокировка с причиной (только администратор). */
    suspend fun setBlock(userId: String, blocked: Boolean, reason: String?) {
        val body = JSONObject().put("p_user", userId).put("p_blocked", blocked).put("p_reason", reason ?: JSONObject.NULL)
        send("POST", "$base/rest/v1/rpc/set_user_block", body.bytes(), JSON)
    }

    /** Состояние блокировки текущего пользователя: (заблокирован, причина). */
    suspend fun blockInfo(): Pair<Boolean, String> {
        val uid = requireUser()
        val arr = JSONArray(send("GET", "$base/rest/v1/profiles?select=blocked,ban_reason&id=eq.$uid"))
        if (arr.length() == 0) return false to ""
        val row = arr.getJSONObject(0)
        return row.optBoolean("blocked", false) to row.optString("ban_reason", "")
    }

    /** Приостановить приложение (скрыть из каталога) или вернуть его. Только администратор. */
    suspend fun setAppSuspended(appId: Int, suspend: Boolean, reason: String?) {
        val body = JSONObject().put("p_app_id", appId).put("p_suspend", suspend).put("p_reason", reason ?: JSONObject.NULL)
        send("POST", "$base/rest/v1/rpc/set_app_suspended", body.bytes(), JSON)
    }

    /** Уведомления текущего пользователя, новые сверху. */
    suspend fun myNotifications(): List<JSONObject> {
        val uid = requireUser()
        return JSONArray(send("GET", "$base/rest/v1/user_notifications?select=*&user_id=eq.$uid&order=created_at.desc&limit=100"))
            .items { it }
    }

    /** Тестовое уведомление в базе (для проверки доставки). */
    suspend fun sendTestNotification() {
        send("POST", "$base/rest/v1/rpc/send_test_notification", JSONObject().bytes(), JSON)
    }

    /** Отметить все уведомления прочитанными. */
    suspend fun markNotificationsRead() {
        val uid = requireUser()
        send("PATCH", "$base/rest/v1/user_notifications?user_id=eq.$uid&is_read=eq.false",
            JSONObject().put("is_read", true).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Кубки (награды) приложения или студии: список названий. */
    suspend fun trophies(kind: String, id: Int): List<String> {
        val arr = JSONArray(send("GET", "$base/rest/v1/trophies?select=title&target_kind=eq.$kind&target_id=eq.$id&order=created_at.desc"))
        return (0 until arr.length()).map { arr.getJSONObject(it).getString("title") }
    }

    /** Выдать кубок (только администратор). */
    suspend fun addTrophy(kind: String, id: Int, title: String) {
        val row = JSONObject().put("target_kind", kind).put("target_id", id).put("title", title.trim())
        send("POST", "$base/rest/v1/trophies", JSONArray().put(row).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Голос пользователя за вариант (можно поменять). */
    suspend fun castVote(eventId: Long, optionIndex: Int) {
        val uid = requireUser()
        val row = JSONObject().put("event_id", eventId).put("user_id", uid).put("option_index", optionIndex)
        send("POST", "$base/rest/v1/event_votes?on_conflict=event_id,user_id", JSONArray().put(row).bytes(), JSON,
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"))
    }

    /** Мой голос в событии или null. */
    suspend fun myVote(eventId: Long): Int? {
        val uid = requireUser()
        val arr = JSONArray(send("GET", "$base/rest/v1/event_votes?select=option_index&event_id=eq.$eventId&user_id=eq.$uid"))
        return if (arr.length() == 0) null else arr.getJSONObject(0).optInt("option_index")
    }

    /** Итоги: номер варианта -> число голосов. */
    suspend fun voteCounts(eventId: Long): Map<Int, Int> {
        val arr = JSONArray(send("POST", "$base/rest/v1/rpc/event_vote_counts", JSONObject().put("p_event_id", eventId).bytes(), JSON))
        val out = HashMap<Int, Int>()
        for (i in 0 until arr.length()) {
            val row = arr.getJSONObject(i)
            out[row.optInt("option_index")] = row.optLong("votes").toInt()
        }
        return out
    }

    /** Закрыть или открыть событие (только администратор). */
    suspend fun setEventActive(eventId: Long, active: Boolean) {
        send("PATCH", "$base/rest/v1/events?id=eq.$eventId", JSONObject().put("active", active).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Приложение в избранном у текущего пользователя? */
    suspend fun isFavorite(appId: Int): Boolean {
        val uid = requireUser()
        return JSONArray(send("GET", "$base/rest/v1/favorites?select=app_id&app_id=eq.$appId&user_id=eq.$uid")).length() > 0
    }

    /** Добавить в избранное или убрать. */
    suspend fun setFavorite(appId: Int, on: Boolean) {
        val uid = requireUser()
        if (on) {
            val row = JSONObject().put("app_id", appId).put("user_id", uid)
            send("POST", "$base/rest/v1/favorites", JSONArray().put(row).bytes(), JSON,
                mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"))
        } else {
            send("DELETE", "$base/rest/v1/favorites?app_id=eq.$appId&user_id=eq.$uid", null, null)
        }
    }

    /** Приложения из избранного. */
    suspend fun myFavoriteApps(): List<AppItem> {
        val uid = requireUser()
        val arr = JSONArray(send("GET", "$base/rest/v1/favorites?select=app_id&user_id=eq.$uid&order=created_at.desc"))
        val ids = (0 until arr.length()).map { arr.getJSONObject(it).getInt("app_id") }
        return appsByIds(ids)
    }

    /** Отправить заявку на галочку: для студии (studioId) или для себя (studioId = null). */
    suspend fun submitVerification(kind: String, targetId: String, message: String) {
        val uid = requireUser()
        val row = JSONObject().put("user_id", uid).put("kind", kind).put("target_id", targetId).put("message", message.trim())
        send("POST", "$base/rest/v1/verification_requests", JSONArray().put(row).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Заявки, ждущие решения (только администратор). */
    suspend fun pendingVerifications(): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/verification_requests?select=*&status=eq.pending&order=created_at.asc")).items { it }

    /** Одобрить или отклонить заявку (только администратор). */
    suspend fun decideVerification(id: Long, approve: Boolean) {
        val body = JSONObject().put("p_id", id).put("p_approve", approve)
        send("POST", "$base/rest/v1/rpc/decide_verification", body.bytes(), JSON)
    }

    /** Публичный профиль: имя, галочки, оценки, уровень. */
    suspend fun publicProfile(userId: String): JSONObject? {
        val arr = JSONArray(send("POST", "$base/rest/v1/rpc/user_public_profile", JSONObject().put("p_user", userId).bytes(), JSON))
        return if (arr.length() == 0) null else arr.getJSONObject(0)
    }

    /** Отправить письмо подтверждения почты ещё раз. */
    suspend fun resendConfirmation(email: String) {
        val body = JSONObject().put("type", "signup").put("email", email.trim())
        send("POST", "$base/auth/v1/resend", body.bytes(), JSON)
    }

    /** Новые (непрочитанные) уведомления для показа на телефоне. */
    suspend fun unreadNotifications(): List<JSONObject> {
        val uid = requireUser()
        return JSONArray(send("GET", "$base/rest/v1/user_notifications?select=id,title,body&user_id=eq.$uid&is_read=eq.false&order=created_at.asc&limit=20"))
            .items { it }
    }

    /** Кубки с номерами (для администратора: список и удаление). */
    suspend fun trophyRows(kind: String, id: Int): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/trophies?select=id,title&target_kind=eq.$kind&target_id=eq.$id&order=created_at.desc")).items { it }

    /** Удалить кубок (только администратор). */
    suspend fun deleteTrophy(id: Long) {
        send("DELETE", "$base/rest/v1/trophies?id=eq.$id", null, null)
    }

    /** Отправить отчёт об ошибке в базу (видит администратор). */
    suspend fun sendCrashReport(version: String, device: String, android: String, message: String) {
        val uid = userId
        val row = JSONObject()
            .put("app_version", version).put("device", device).put("android", android)
            .put("message", message.take(7800))
            .put("user_id", uid ?: JSONObject.NULL)
        send("POST", "$base/rest/v1/crash_reports", JSONArray().put(row).bytes(), JSON, mapOf("Prefer" to "return=minimal"))
    }

    /** Последние отчёты об ошибках (только администратор). */
    suspend fun crashReports(): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/crash_reports?select=*&order=created_at.desc&limit=20")).items { it }

    /** Отметить, что пользователь сейчас в приложении (для «был в сети»). */
    suspend fun touchLastSeen() {
        send("POST", "$base/rest/v1/rpc/touch_last_seen", JSONObject().bytes(), JSON)
    }

    /** Версии приложения для администратора (включая закрытые). */
    suspend fun appVersions(appId: Int): List<JSONObject> =
        JSONArray(send("GET", "$base/rest/v1/app_versions?select=id,version_code,version_name,closed,closed_reason&app_id=eq.$appId&order=version_code.desc")).items { it }

    /** Закрыть или открыть версию (только администратор). */
    suspend fun setVersionClosed(versionId: Long, closed: Boolean, reason: String?) {
        val body = JSONObject().put("p_version_id", versionId).put("p_closed", closed).put("p_reason", reason ?: JSONObject.NULL)
        send("POST", "$base/rest/v1/rpc/set_version_closed", body.bytes(), JSON)
    }

    /** Удалить аккаунт пользователя (только администратор). */
    suspend fun adminDeleteUser(userId: String) {
        send("POST", "$base/rest/v1/rpc/admin_delete_user", JSONObject().put("p_user", userId).bytes(), JSON)
    }
}
