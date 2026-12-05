package net.ycoo.forum.data.remote.mapper

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import net.ycoo.forum.core.model.AttachmentRef
import net.ycoo.forum.core.model.Fid
import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.PostView
import net.ycoo.forum.core.model.ThreadAccess
import net.ycoo.forum.core.model.ThreadInfoView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.data.remote.dto.AttachmentDto
import net.ycoo.forum.data.remote.dto.PostDto
import net.ycoo.forum.data.remote.dto.ThreadInfoDto

/**
 * 帖子详情：wire → 领域。
 *
 * 这里承担两件事：
 * 1. 方言翻译（数字字符串、相对 URL、0/1 布尔）；
 * 2. **访问状态与展示的一致性**：未解锁时把附件清空、标出占位楼层，
 *    使「Locked ⇒ 无附件」成为模型层不变量，而不是 UI 里的一句 if。
 */
class ThreadMapper(private val json: Json, private val abs: (String) -> String) {

    fun info(d: ThreadInfoDto): ThreadInfoView = ThreadInfoView(
        tid = Tid(d.tid),
        fid = Fid(d.fid),
        subject = d.subject,
        author = d.author,
        authorId = Uid(d.authorid),
        views = d.views.toIntSafe(),
        replies = d.replies.toIntSafe(),
        likes = d.recommend_add.toIntSafe(),
        favTimes = d.favtimes.toIntSafe(),
        maxPosition = d.maxposition.toIntSafe(),
        special = d.special.toIntSafe(),
        price = d.price.toIntSafe(),
        closed = d.closed == "1",
        postTime = d.dateline.toLongOrNull() ?: 0L,
        timeText = d.dateline,
    )

    /**
     * 一个楼层。raw 里还嵌着 attachments（{aid: {...}}）与 imagelist（aid 数组），
     * 属于同一条帖子的子结构，只能拿到 raw 才能解析。
     */
    fun post(raw: JsonObject, access: ThreadAccess): PostView? {
        val d = runCatching { json.decodeFromJsonElement(PostDto.serializer(), raw) }.getOrNull() ?: return null

        // 只有服务端把正文替换成「付费主题…」占位的那一层才是付费墙。
        // 不能因为整帖 Locked 就把所有楼层都标成占位——楼上的正常回复会被误判成「去购买」。
        val placeholder = access is ThreadAccess.Locked && d.message.trimStart().startsWith(PAYWALL_PREFIX)

        // 占位楼层不带附件；其余楼层正常解析。真正的下载门禁在 AttachmentRepositoryImpl
        // （它拿整个 ThreadAccess 判定），所以这里不需要为了「安全」而清空所有附件。
        val attachments = if (placeholder) emptyList() else {
            (raw["attachments"] as? JsonObject)?.values?.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                runCatching { json.decodeFromJsonElement(AttachmentDto.serializer(), o) }.getOrNull()?.let(::attachment)
            } ?: emptyList()
        }

        val imageAids = if (placeholder) emptyList() else {
            (raw["imagelist"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
        }

        return PostView(
            pid = Pid(d.pid),
            author = d.author,
            authorId = Uid(d.authorid),
            postTime = d.dbdateline.toLongOrNull() ?: d.dateline.toLongOrNull() ?: 0L,
            timeText = d.dateline,
            position = d.position.toIntSafe(),
            message = d.message,
            attachments = attachments,
            // 正文未引用的图片：imagelist 指向的附件里，路径没出现在正文中的那些
            extraImages = imageAids.mapNotNull { aid -> attachments.firstOrNull { it.aid == aid } }
                .filterNot { d.message.contains(it.path) },
            isPaywallPlaceholder = placeholder,
        )
    }

    private companion object {
        const val PAYWALL_PREFIX = "付费主题"
    }

    fun attachment(d: AttachmentDto): AttachmentRef = AttachmentRef(
        aid = d.aid,
        filename = d.filename,
        path = d.attachment,
        url = abs(d.url + d.attachment),
        isImage = d.isimage != "0" && d.isimage.isNotEmpty(),
        sizeText = d.attachsize,
        price = d.price.toIntSafe(),
        readPerm = d.readperm.toIntSafe(),
        downloads = d.downloads.toIntSafe(),
    )

    private fun String.toIntSafe(): Int = toIntOrNull() ?: 0
}