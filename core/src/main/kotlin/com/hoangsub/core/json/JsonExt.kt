package com.hoangsub.core.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Đọc JSON "chịu lỗi" cho backend: tên trường có thể khác nhau giữa các phiên bản,
 * hoặc kết quả nằm trong data/result/job. Có unit test cho các dạng phổ biến.
 */
object JsonExt {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    fun parse(text: String): JsonElement? = runCatching { json.parseToJsonElement(text) }.getOrNull()

    fun JsonElement.asObjectOrNull(): JsonObject? = this as? JsonObject

    fun JsonObject.direct(name: String): JsonElement? =
        entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    fun JsonElement.findField(vararg names: String): JsonElement? {
        for (name in names) {
            val direct = when (this) {
                is JsonObject -> direct(name)
                else -> null
            }
            if (direct != null && direct !is kotlinx.serialization.json.JsonNull) return direct
        }
        val queue = ArrayDeque<Pair<JsonElement, Int>>()
        queue.add(this to 0)
        var visited = 0
        while (queue.isNotEmpty() && visited < 500) {
            val (element, depth) = queue.removeFirst()
            visited++
            if (depth > 5) continue
            when (element) {
                is JsonObject -> {
                    for (name in names) {
                        val found = element.direct(name)
                        if (found != null && found !is kotlinx.serialization.json.JsonNull) return found
                    }
                    element.values.forEach { queue.add(it to depth + 1) }
                }
                is JsonArray -> element.forEach { queue.add(it to depth + 1) }
                else -> Unit
            }
        }
        return null
    }

    fun JsonElement.stringAny(vararg names: String): String? {
        val value = findField(*names) ?: return null
        return when (value) {
            is JsonPrimitive -> if (value.isString) value.content else value.content
            is JsonObject -> value.direct("text")?.let { (it as? JsonPrimitive)?.content }
            else -> null
        }?.takeIf { it.isNotBlank() && it != "null" }
    }

    fun JsonElement.longAny(vararg names: String): Long? {
        val value = findField(*names) ?: return null
        val primitive = value as? JsonPrimitive ?: return null
        return primitive.content.toLongOrNull()
            ?: primitive.content.replace(',', '.').toDoubleOrNull()?.toLong()
    }

    fun JsonElement.doubleAny(vararg names: String): Double? {
        val value = findField(*names) ?: return null
        val primitive = value as? JsonPrimitive ?: return null
        return primitive.content.replace(',', '.').toDoubleOrNull()
    }

    fun JsonElement.boolAny(vararg names: String): Boolean? {
        val value = findField(*names) ?: return null
        val primitive = value as? JsonPrimitive ?: return null
        return primitive.content.lowercase().let {
            when (it) {
                "true", "1", "yes" -> true
                "false", "0", "no" -> false
                else -> null
            }
        }
    }

    fun JsonElement.arrayAny(vararg names: String): JsonArray? {
        if (this is JsonArray && names.isEmpty()) return this
        val value = findField(*names) ?: return null
        return value as? JsonArray
    }

    fun JsonElement.objectsInArray(vararg names: String): List<JsonObject> {
        val array = arrayAny(*names) ?: return emptyList()
        return array.mapNotNull { it as? JsonObject }
    }

    fun JsonElement.rawOrNull(): JsonObject? = this as? JsonObject
}
