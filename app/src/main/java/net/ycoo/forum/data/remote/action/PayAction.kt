package net.ycoo.forum.data.remote.action

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.domain.commerce.UnlockOutcome
import org.jsoup.Jsoup

/**
 * 付费主题购买（Discuz 网页表单 action，非移动 JSON 接口）。
 *
 * 成功/已购买/失败靠返回的 CDATA 文案判别——服务端只给文本，没有状态码。
 * 但这里把文本收敛成 sealed [UnlockOutcome]，外界不再解析中文串。
 */
class PayAction(
    private val client: DiscuzClient,
    private val formHash: suspend () -> String,
) {
    suspend fun buy(tid: Tid): UnlockOutcome {
        val text = client.postForm(
            "forum.php?mod=misc&action=pay&paysubmit=yes&infloat=yes&inajax=1&mobile=2",
            mapOf(
                "formhash" to formHash(),
                "referer" to (client.base + "./"),
                "tid" to tid.value,
                "handlekey" to "",
                "paysubmit" to "提交",
            ),
        )
        val body = text.substringAfter("<![CDATA[", text).substringBefore("]]>").ifBlank { text }
        val msg = runCatching { Jsoup.parse(body).text() }.getOrDefault(body).trim()
        return when {
            msg.contains("已经购买") || msg.contains("已购买") -> UnlockOutcome.AlreadyOwned
            msg.contains("成功") -> UnlockOutcome.Purchased(msg)
            msg.isBlank() -> UnlockOutcome.Purchased("购买请求已提交，请下拉刷新")
            else -> throw AppError.Protocol(msg)
        }
    }
}