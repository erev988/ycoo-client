package net.ycoo.forum.data.repository

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.AttachmentRef
import net.ycoo.forum.core.model.ThreadAccess
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.data.remote.discuz.AttachmentFetcher
import net.ycoo.forum.domain.content.AttachmentRepository

/**
 * 附件端口实现。**先判访问，再发请求**：
 * 未解锁的付费主题直接抛错，一次网络调用都不产生（可被单测证伪）。
 */
class AttachmentRepositoryImpl(
    private val fetcher: AttachmentFetcher,
) : AttachmentRepository {

    override suspend fun fetch(tid: Tid, attachment: AttachmentRef, access: ThreadAccess): ByteArray {
        if (!access.allowsAttachments) {
            val price = (access as? ThreadAccess.Locked)?.price ?: 0
            throw AppError.PaymentRequired(price, if (price > 0) "该主题未购买（$price 星币），不能下载附件" else "该主题未解锁，不能下载附件")
        }
        return fetcher.fetch(tid, attachment)
    }
}