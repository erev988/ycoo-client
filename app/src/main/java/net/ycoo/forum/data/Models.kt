package net.ycoo.forum.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 接口里的值几乎全是字符串，偶尔是数字、null、数组或对象（API.md §1.3）。
 * 统一按“宽松字符串”解析：基本类型取内容，null/数组/对象变成空串，不让一个怪字段拖垮整页。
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

typealias S = @Serializable(with = LooseString::class) String

/** 列表字段容错：不是数组就当空列表，单个元素解析失败就跳过。 */
class LooseList<T>(private val elem: KSerializer<T>) : KSerializer<List<T>> {
    override val descriptor = kotlinx.serialization.builtins.ListSerializer(elem).descriptor
    override fun deserialize(decoder: Decoder): List<T> {
        val d = decoder as? JsonDecoder ?: return emptyList()
        val e = d.decodeJsonElement()
        val items = when (e) {
            is JsonArray -> e
            is JsonObject -> e.values.toList() // 有的接口把列表给成 {key: item}
            else -> return emptyList()
        }
        return items.mapNotNull { runCatching { d.json.decodeFromJsonElement(elem, it) }.getOrNull() }
    }
    override fun serialize(encoder: Encoder, value: List<T>) =
        kotlinx.serialization.builtins.ListSerializer(elem).serialize(encoder, value)
}

typealias L<T> = @Serializable(with = LooseList::class) List<T>

fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
fun JsonElement?.asArr(): JsonArray? = this as? JsonArray
fun JsonElement?.isNullish() = this == null || this is JsonNull

fun String.toIntSafe(def: Int = 0) = toIntOrNull() ?: def
fun String.toLongSafe(def: Long = 0) = toLongOrNull() ?: def

/** 每个移动接口都带的公共字段 */
@Serializable
data class Common(
    val member_uid: S = "0",
    val member_username: S = "",
    val member_avatar: S = "",
    val groupid: S = "",
    val formhash: S = "",
    val notice: Notice? = null,
)

@Serializable
data class Notice(val newpush: S = "0", val newpm: S = "0", val newprompt: S = "0", val newmypost: S = "0")

@Serializable
data class Forum(
    val fid: S = "",
    val name: S = "",
    val threads: S = "0",
    val posts: S = "0",
    val todayposts: S = "0",
    val icon: S = "",
    val description: S = "",
    val rules: S = "",
    val fup: S = "",
    val type: S = "",
)

@Serializable
data class Category(val fid: S = "", val name: S = "", val forums: L<S> = emptyList())

@Serializable
data class ReplyPreview(val pid: S = "", val author: S = "", val message: S = "")

@Serializable
data class ImagePreview(val aid: S = "", val attachment: S = "", val width: S = "", val height: S = "")

@Serializable
data class ThreadItem(
    val tid: S = "",
    val fid: S = "",
    val typeid: S = "0",
    val subject: S = "",
    val message: S = "",
    val author: S = "",
    val authorid: S = "",
    val dbdateline: S = "",
    val dateline: S = "",
    val dblastpost: S = "",
    val lastpost: S = "",
    val lastposter: S = "",
    val views: S = "0",
    val replies: S = "0",
    val recommend_add: S = "0",
    val displayorder: S = "0",
    val digest: S = "0",
    val special: S = "0",
    val price: S = "0",
    val readperm: S = "0",
    val attachment: S = "0",
    val closed: S = "0",
    val reply: L<ReplyPreview> = emptyList(),
    val attachmentImagePreviewList: L<ImagePreview> = emptyList(),
) {
    val isTop get() = displayorder.toIntSafe() > 0
    val isDigest get() = digest.toIntSafe() > 0
    /** 发帖时间（秒）。forumdisplay 用 dbdateline；toplist 的 dateline 本身就是时间戳 */
    val postTime: Long get() = dbdateline.toLongOrNull() ?: dateline.toLongOrNull() ?: 0
    val lastTime: Long get() = dblastpost.toLongOrNull() ?: lastpost.toLongOrNull() ?: 0
}

@Serializable
data class ThreadTypes(val required: S = "0", @Serializable(with = LooseStringMap::class) val types: Map<String, String> = emptyMap())

/** {id: 名称}；不是对象时为空 */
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

@Serializable
data class GroupPerm(
    val groupid: S = "",
    val grouptitle: S = "",
    val allowpost: S = "",
    val allowreply: S = "",
    val allowsendpm: S = "",
)

@Serializable
data class Attachment(
    val aid: S = "",
    val filename: S = "",
    val isimage: S = "0",
    val url: S = "",
    val attachment: S = "",
    val attachsize: S = "",
    val ext: S = "",
    val price: S = "0",
    val readperm: S = "0",
    val payed: S = "0",
    val downloads: S = "0",
) {
    val fullUrl get() = Api.abs(url + attachment)
    val isImage get() = isimage != "0" && isimage.isNotEmpty()
}

@Serializable
data class Post(
    val pid: S = "",
    val tid: S = "",
    val first: S = "0",
    val author: S = "",
    val authorid: S = "",
    val dbdateline: S = "",
    val dateline: S = "",
    val message: S = "",
    val position: S = "",
    val groupid: S = "",
    val anonymous: S = "0",
) {
    /** attachments 是以 aid 为 key 的对象，游客为 null；单独解析见 Repo */
    @kotlinx.serialization.Transient var attachments: List<Attachment> = emptyList()
    @kotlinx.serialization.Transient var imagelist: List<String> = emptyList()
}

@Serializable
data class ThreadInfo(
    val tid: S = "",
    val fid: S = "",
    val subject: S = "",
    val author: S = "",
    val authorid: S = "",
    val views: S = "0",
    val replies: S = "0",
    val recommend_add: S = "0",
    val favtimes: S = "0",
    val maxposition: S = "1",
    val special: S = "0",
    val price: S = "0",
    val closed: S = "0",
    val dateline: S = "",
)

@Serializable
data class Space(
    val uid: S = "",
    val username: S = "",
    val credits: S = "0",
    val extcredits2: S = "0",
    val extcredits3: S = "0",
    val extcredits4: S = "0",
    val posts: S = "0",
    val threads: S = "0",
    val digestposts: S = "0",
    val regdate: S = "",
    val lastvisit: S = "",
    val oltime: S = "0",
    val follower: S = "0",
    val following: S = "0",
    val friends: S = "0",
    val bio: S = "",
    val sightml: S = "",
    val group: GroupTitle? = null,
)

@Serializable
data class GroupTitle(val grouptitle: S = "")

@Serializable
data class FavItem(
    val favid: S = "",
    val id: S = "",
    val idtype: S = "",
    val title: S = "",
    val dateline: S = "",
    val replies: S = "0",
    val author: S = "",
)

@Serializable
data class NoteItem(
    val id: S = "",
    val type: S = "",
    val new: S = "0",
    val note: S = "",
    val dateline: S = "",
    val authorid: S = "",
    val author: S = "",
)

@Serializable
data class PmItem(
    val plid: S = "",
    val pmid: S = "",
    val touid: S = "",
    val tousername: S = "",
    val msgfromid: S = "",
    val msgfrom: S = "",
    val message: S = "",
    val subject: S = "",
    val dateline: S = "",
    val lastdateline: S = "",
    val isnew: S = "0",
    val pmnum: S = "0",
)

@Serializable
data class PublicPm(val id: S = "", val author: S = "", val authorid: S = "", val dateline: S = "", val message: S = "")

@Serializable
data class Smiley(val code: S = "", val image: S = "")

@Serializable
data class HotForum(
    val fid: S = "",
    val name: S = "",
    val threads: S = "0",
    val posts: S = "0",
    val todayposts: S = "0",
    val lastpost: S = "",
    val lastpost_tid: S = "",
    val lastpost_subject: S = "",
    val lastposter: S = "",
)

/** forumnav 的一个节点：type = group/forum/sub */
@Serializable
data class NavForum(
    val fid: S = "",
    val name: S = "",
    val type: S = "",
    val fup: S = "",
    val status: S = "1",
)
