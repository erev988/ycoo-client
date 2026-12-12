package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.QuoteFields

/**
 * 从回复页 HTML 里取引用三件套。
 *
 * 为什么必须抓页面而不是自己拼：
 * `noticeauthor` 不是 `uid|username`，而是服务端用密钥生成的认证串
 * （形如 `89e5yk/PZLdZ...`），客户端无法构造；`noticetrimstr` 里的时间、
 * 作者、跳转链接也都由服务端渲染。浏览器点「引用」时就是打开带 `repquote`
 * 的回复页、把这些隐藏域原样提交，这里照做。
 *
 * 纯函数，便于用 fixture 单测。
 */
object QuoteFormScraper {

    /** 取某个 input 的 value（属性顺序不保证，所以先定位 name 再找 value）。 */
    private fun inputValue(html: String, name: String): String? {
        val tag = Regex("""<input[^>]*name="${Regex.escape(name)}"[^>]*>""").find(html) ?: return null
        val v = Regex("""value="([^"]*)"""").find(tag.value) ?: return null
        return unescape(v.groupValues[1])
    }

    /** HTML 实体会被转义进 value，提交前要还原，否则引用框里会出现 `&amp;`。 */
    private fun unescape(s: String): String = s
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    /**
     * @return 三个字段都在才算成功；缺任何一个都返回 null（调用方退回不带引用）。
     */
    fun parse(html: String): QuoteFields? {
        val author = inputValue(html, "noticeauthor")?.takeIf { it.isNotBlank() } ?: return null
        val trim = inputValue(html, "noticetrimstr")?.takeIf { it.isNotBlank() } ?: return null
        val msg = inputValue(html, "noticeauthormsg").orEmpty()
        return QuoteFields(noticeAuthor = author, noticeTrimStr = trim, noticeAuthorMsg = msg)
    }
}
