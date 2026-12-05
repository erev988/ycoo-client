package net.ycoo.forum.data.remote.discuz

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.AttachmentRef
import net.ycoo.forum.core.model.Tid
import java.util.Base64

/**
 * 附件字节抓取（Discuz 的 aid 带签名，纯数字会被拒）。
 *
 * 依次尝试：直链路径 → 帖子页里的真实带签名链接 → 纯 aid，
 * 遇到 HTML 报错页就换下一种。这是纯协议适配，不含「能不能下」的规则
 * （那条规则在 AttachmentRepositoryImpl 里，以 ThreadAccess 判定）。
 */
interface AttachmentFetcher {
    /** 原始字节抓取，不做访问判定。 */
    suspend fun fetch(tid: Tid, attachment: AttachmentRef): ByteArray
}

class DiscuzAttachmentFetcher(private val client: DiscuzClient) : AttachmentFetcher {

    override suspend fun fetch(tid: Tid, attachment: AttachmentRef): ByteArray {
        val candidates = ArrayList<String>()

        val p = attachment.path.trimStart('/').removePrefix("./")
        if (p.isNotBlank()) {
            candidates += if (p.startsWith("data/")) p else "data/attachment/forum/$p"
        }

        // 帖子页里有带签名的真实下载链接，比对解码后的 aid 前缀
        runCatching {
            val html = client.getText("forum.php?mod=viewthread&tid=${tid.value}&page=1&mobile=2")
            for (m in Regex("href=\"([^\"]*mod=attachment[^\"]*)\"").findAll(html)) {
                val href = m.groupValues[1].replace("&amp;", "&")
                val ap = Regex("[?&]aid=([^&\"]+)").find(href)?.groupValues?.get(1) ?: continue
                val decoded = runCatching { decodeAid(ap) }.getOrNull().orEmpty()
                if (decoded.substringBefore('|') == attachment.aid) {
                    candidates += href
                    break
                }
            }
        }

        candidates += "forum.php?mod=attachment&aid=${attachment.aid}"

        var last: ByteArray? = null
        for (u in candidates.distinct()) {
            val bytes = runCatching { client.getBytes(u) }.getOrNull() ?: continue
            val head = String(bytes.copyOfRange(0, minOf(64, bytes.size)))
            val looksHtml = head.trimStart().startsWith("<") || head.contains("html")
            if (!looksHtml) return bytes
            last = bytes
        }
        last?.let { return it }
        throw AppError.NotFound("附件下载失败")
    }

    private fun decodeAid(raw: String): String =
        String(Base64.getDecoder().decode(java.net.URLDecoder.decode(raw, "UTF-8")))
}