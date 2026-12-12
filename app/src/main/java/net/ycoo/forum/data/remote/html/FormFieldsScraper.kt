package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.QuoteFields

/**
 * 从 Discuz 发帖/回复/编辑页抓取表单字段。
 *
 * 为什么必须抓页面：`formhash` 每次页面不同，`posttime` 由服务端下发，
 * 引用三件套里的 `noticeauthor` 还是加密串。这些都无法在客户端自行生成。
 *
 * 纯函数，便于用 fixture 单测。
 */
object FormFieldsScraper {

    data class Fields(
        val formHash: String?,
        val postTime: String?,
        val quote: QuoteFields?,
    )

    /** 取某个 input 的 value（name 与 value 的属性顺序不保证）。 */
    private fun inputValue(html: String, name: String): String? {
        val tag = Regex("""<input[^>]*name="${Regex.escape(name)}"[^>]*>""").find(html) ?: return null
        val v = Regex("""value="([^"]*)"""").find(tag.value) ?: return null
        return unescape(v.groupValues[1]).takeIf { it.isNotBlank() }
    }

    /** HTML 实体会被转义进 value，提交前要还原，否则引用框里会出现 `&amp;`。 */
    private fun unescape(s: String): String = s
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    fun parse(html: String): Fields = Fields(
        formHash = inputValue(html, "formhash"),
        postTime = inputValue(html, "posttime"),
        quote = QuoteFormScraper.parse(html),
    )
}
