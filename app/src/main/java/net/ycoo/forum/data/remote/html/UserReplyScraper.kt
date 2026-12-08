package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UserReplyView
import org.jsoup.Jsoup

/** 他人回复列表（空间回复页）解析。 */
object UserReplyScraper {

    fun parse(html: String, base: String): List<UserReplyView> {
        val doc = Jsoup.parse(html, base)
        return doc.select(".mmlist_li_box").mapNotNull { box ->
            val a = box.selectFirst("h2 a[href*=thread-]") ?: return@mapNotNull null
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: return@mapNotNull null
            val title = ElementClean(a).ifBlank { return@mapNotNull null }
            UserReplyView(
                tid = Tid(tid),
                title = title,
                summary = box.selectFirst("a.f_b")?.text()?.replace(PUA, "")?.trim().orEmpty(),
                time = box.selectFirst(".f_d")?.text()?.trim().orEmpty(),
                images = box.select("img[src*=data/attachment]").mapNotNull { it.attr("src").takeIf { u -> u.isNotBlank() } }
                    .map { absUrl(base, it) }.distinct().take(3),
            )
        }
    }
}
