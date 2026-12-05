package net.ycoo.forum.data.remote.html

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * HTML 抓取的公共工具。Discuz 的列表标题里混着字体图标（私用区字符 PUA），
 * 不清掉会显示成空白方块。
 */

/** 私用区字符（字体图标）。 */
val PUA = Regex("[\\uE000-\\uF8FF]")

/** 取元素文本，去掉字体图标与多余空白。 */
fun ElementClean(e: Element): String {
    val c = e.clone()
    c.select("i, .comiis_font, .f_f, .bg_a, .bg_del").remove()
    return PUA.replace(c.text(), "").replace(Regex("\\s+"), " ").trim()
}

/** 纯文本去图标。 */
fun cleanGuideText(src: String): String = PUA.replace(Jsoup.parse(src).text(), "").trim()

/** 从 box 向上/向前找版块链接文本（导读页结构不固定，逐个退路尝试）。 */
fun guideForum(box: Element): String {
    val scope = box.parent()
    val a = scope?.selectFirst("a[href*=forum-]")
        ?: box.previousElementSibling()?.selectFirst("a[href*=forum-]")
        ?: scope?.previousElementSibling()?.selectFirst("a[href*=forum-]")
    return a?.text()?.trim().orEmpty()
}

/** 相对 URL 补成绝对 URL（scraper 只做解析，base 由调用方传入）。 */
fun absUrl(base: String, url: String): String =
    if (url.startsWith("http")) url else base.trimEnd('/') + "/" + url.trimStart('/').removePrefix("./")
