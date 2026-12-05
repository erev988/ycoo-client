package net.ycoo.forum.data.remote.discuz

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.serializer

/**
 * `{Variables, Message}` 信封。变量体保持原样（JsonObject），
 * 由调用方按需 `decode`/`list`。列表字段 Discuz 有时给数组有时给对象，这里兼容。
 */
class Envelope(
    @PublishedApi internal val json: Json,
    @PublishedApi internal val vars: JsonObject,
    val messageVal: String?,
) {
    fun str(key: String): String? = (vars[key] as? JsonPrimitive)?.contentOrNull

    inline fun <reified T> decode(key: String): T? {
        val el: JsonElement = vars[key] ?: return null
        return runCatching { json.decodeFromJsonElement(serializer<T>(), el) }.getOrNull()
    }

    inline fun <reified T> list(key: String): List<T> {
        val el: JsonElement = vars[key] ?: return emptyList()
        val items = when (el) {
            is JsonArray -> el
            is JsonObject -> el.values.toList()
            else -> return emptyList()
        }
        return items.mapNotNull { runCatching { json.decodeFromJsonElement(serializer<T>(), it) }.getOrNull() }
    }
}
