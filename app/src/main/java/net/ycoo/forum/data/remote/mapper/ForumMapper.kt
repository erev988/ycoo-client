package net.ycoo.forum.data.remote.mapper

import net.ycoo.forum.core.model.Fid
import net.ycoo.forum.core.model.ForumSummary
import net.ycoo.forum.core.model.ThreadSummary
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.data.remote.dto.ForumDto
import net.ycoo.forum.data.remote.dto.ThreadItemDto

/**
 * wire DTO → 领域模型。所有「站点方言」在这一层被翻译掉：
 * 数字字符串转 Int、相对地址转绝对地址、displayorder/digest 转布尔、时间字段归一。
 *
 * @param abs 相对 URL 转绝对 URL（由 DiscuzClient 提供）。
 */
class ForumMapper(private val abs: (String) -> String) {

    fun forum(d: ForumDto): ForumSummary = ForumSummary(
        fid = Fid(d.fid),
        name = d.name,
        iconUrl = d.icon.takeIf { it.isNotBlank() }?.let(abs),
        threads = d.threads.toIntSafe(),
        posts = d.posts.toIntSafe(),
        todayPosts = d.todayposts.toIntSafe(),
    )

    fun thread(d: ThreadItemDto): ThreadSummary = ThreadSummary(
        tid = Tid(d.tid),
        fid = Fid(d.fid),
        title = d.subject,
        summary = d.message,
        author = d.author,
        authorId = Uid(d.authorid),
        postTime = d.dbdateline.toLongOrNull() ?: d.dateline.toLongOrNull() ?: 0L,
        postTimeText = d.dateline,
        replies = d.replies.toIntSafe(),
        views = d.views.toIntSafe(),
        isTop = d.displayorder.toIntSafe() > 0,
        isDigest = d.digest.toIntSafe() > 0,
        special = d.special.toIntSafe(),
        price = d.price.toIntSafe(),
        readPerm = d.readperm.toIntSafe(),
        imageUrls = d.attachmentImagePreviewList
            .mapNotNull { it.attachment.takeIf { a -> a.isNotBlank() } }
            .map { abs("data/attachment/forum/$it") },
    )

    private fun String.toIntSafe(): Int = toIntOrNull() ?: 0
}
