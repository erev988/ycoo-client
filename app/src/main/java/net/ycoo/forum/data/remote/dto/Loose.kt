package net.ycoo.forum.data.remote.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * wire 层的容错序列化器。Discuz 接口的值几乎全是字符串，偶尔是数字/null/数组/对象，
 * 一个怪字段不该拖垮整页——所以统一收敛而不是抛异常。
 * （等价于旧 data/Models.kt 里的同名实现，迁移期先复制，旧模型删除后自然只剩这一份。）
 */

object LooseString : KSerializer<String> {
    override val descriptor = PrimitiveSerialDescriptor("LooseString", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder): String {
        val d = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val e = d.decodeJsonElement()) {
            is JsonPrimitive -> e.contentOrNull ?: ""
            else -> ""
        }
    }
    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
}

typealias S = @kotlinx.serialization.Serializable(with = LooseString::class) String

/** 列表字段容错：不是数组就当空列表，单元素解析失败就跳过。 */
class LooseList<T>(private val elem: KSerializer<T>) : KSerializer<List<T>> {
    override val descriptor = kotlinx.serialization.builtins.ListSerializer(elem).descriptor
    override fun deserialize(decoder: Decoder): List<T> {
        val d = decoder as? JsonDecoder ?: return emptyList()
        val items = when (val e = d.decodeJsonElement()) {
            is JsonArray -> e
            is JsonObject -> e.values.toList()
            else -> return emptyList()
        }
        return items.mapNotNull { runCatching { d.json.decodeFromJsonElement(elem, it) }.getOrNull() }
    }
    override fun serialize(encoder: Encoder, value: List<T>) =
        kotlinx.serialization.builtins.ListSerializer(elem).serialize(encoder, value)
}

typealias L<T> = @kotlinx.serialization.Serializable(with = LooseList::class) List<T>

/** {id: 名称} 且值一律转字符串；不是对象时为空。 */
object LooseStringMap : KSerializer<Map<String, String>> {
    private val base = kotlinx.serialization.builtins.MapSerializer(String.serializer(), String.serializer())
    override val descriptor = base.descriptor
    override fun deserialize(decoder: Decoder): Map<String, String> {
        val d = decoder as? JsonDecoder ?: return emptyMap()
        val o = d.decodeJsonElement() as? JsonObject ?: return emptyMap()
        return o.mapValues { (it.value as? JsonPrimitive)?.contentOrNull.orEmpty() }
    }
    override fun serialize(encoder: Encoder, value: Map<String, String>) = base.serialize(encoder, value)
}
