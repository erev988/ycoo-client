package net.ycoo.forum.data.remote.html

import org.jsoup.Jsoup

/**
 * 空间操作（关注 / 加好友 / 拉黑）的返回解析。
 * 服务端不给状态码，只给一段 CDATA 文案；这里把文案收敛成三种语义。
 */
sealed interface SpacecpResult {
    data class Message(val text: String) : SpacecpResult
    data class Success(val text: String) : SpacecpResult
    data class Denied(val text: String) : SpacecpResult
    data object Noop : SpacecpResult
}

object SpacecpScraper {

    /**
     * @param html 整个响应
     * @param op   "add" / "del" / "friend" / "blacklist"，用于决定兜底文案
     */
    fun parse(html: String, op: String): SpacecpResult {
        if (html.contains("Access Denied")) return SpacecpResult.Denied("站点未开放此功能")

        val body = html.substringAfter("<![CDATA[", html).substringBeforeLast("]]>").ifBlank { html }
        val doc = Jsoup.parse(body)
        val text = doc.text()

        doc.selectFirst(".alert_info, .alert_error, #messagetext")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { return SpacecpResult.Message(it) }

        return when {
            text.contains("等待验证") || text.contains("请求已发送") || text.contains("已发送好友请求") ->
                SpacecpResult.Success("好友请求已发送，等待对方通过")
            text.contains("不能添加") || text.contains("不允许") || text.contains("已经") ->
                SpacecpResult.Message("无法添加（可能已是好友或在对方黑名单）")
            text.contains("访问权限") || text.contains("没有权限") ->
                SpacecpResult.Denied("没有权限执行该操作")
            op == "friend" -> SpacecpResult.Success("好友请求已提交，可在「我的→好友」确认")
            else -> SpacecpResult.Success("已提交")
        }
    }
}