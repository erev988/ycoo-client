package net.ycoo.forum.domain.content

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.AttachmentRef
import net.ycoo.forum.core.model.ThreadAccess
import net.ycoo.forum.core.model.Tid

/**
 * 附件获取端口。
 *
 * 不变量在这里强制：未解锁的付费主题一律不发请求，直接抛 [AppError.PaymentRequired]。
 * 该规则不放在 UI（否则又是一处「规则散落」），也不依赖服务端返回来兜底。
 */
interface AttachmentRepository {
    suspend fun fetch(tid: Tid, attachment: AttachmentRef, access: ThreadAccess): ByteArray
}