package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.error.AppError

/**
 * 判定网页表单提交（回复 / 编辑）是否成功。
 *
 * 网页路径不返回 JSON，只看 HTML，所以判据必须从实测中来：
 *
 * - Discuz 的 `System Error` 页（「请求中含有非法字符」等）→ 明确失败
 * - `alert_error` / `alert_info` 提示块 → 取其中文字作为错误
 * - 其余情况视为成功（提交成功会 302 回帖子页，正文已在页内）
 *
 * 纯函数，便于用 fixture 单测。
 */
object PostResultScraper {

    /** 从 System Error 页里取出可读原因，取不到就用默认文案。 */
    private fun systemErrorReason(html: String): String? {
        if (!html.contains("System Error") && !html.contains("System Error!")) return null
        val m = Regex("""(您当前的访问请求当中含有非法字符[^<]*)""").find(html)
        return m?.groupValues?.get(1) ?: "服务器拒绝了这次提交"
    }

    /** 取 Discuz 提示块里的文字（`alert_error` / `alert_info`，含 messagetext id）。 */
    private fun alertText(html: String): String? {
        for (pat in ALERT_PATTERNS) {
            val m = pat.find(html) ?: continue
            val text = stripTags(m.groupValues[1]).trim()
            if (text.isNotEmpty()) return text
        }
        return null
    }

    private val ALERT_PATTERNS = listOf(
        // 新版：<div class="alert_error">...<p>文字</p>
        Regex("""class="alert_(?:error|info|right)"[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL),
        // 旧版：<div id="messagetext" class="alert_error"><p>文字</p>
        Regex("""id="messagetext"[^>]*>(.*?)</(?:div|p)>""", RegexOption.DOT_MATCHES_ALL),
    )

    private fun stripTags(s: String): String =
        s.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()

    /**
     * @throws AppError 当页面显示明确失败时抛出。
     */
    fun throwIfFailed(html: String) {
        systemErrorReason(html)?.let { throw AppError.Protocol(it) }

        val text = alertText(html) ?: return
        // 成功提示是「回复成功」「编辑成功」「需要审核」这类，不算失败
        if (SUCCESS_HINTS.any { text.contains(it) }) return
        // 只有明确的失败词才抛，避免把无关提示当错误
        if (FAIL_HINTS.any { text.contains(it) }) throw AppError.Protocol(text)
    }

    private val SUCCESS_HINTS = listOf(
        "需要审核", "审核后", "已通过", "回复成功", "编辑成功", "保存成功",
    )

    private val FAIL_HINTS = listOf(
        "抱歉", "错误", "失败", "无权", "权限不足", "禁止", "太快", "间隔", "不能为空", "非法",
    )
}
