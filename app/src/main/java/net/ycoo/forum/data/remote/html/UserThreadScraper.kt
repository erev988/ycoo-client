package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UserThreadView
import org.jsoup.Jsoup

/**
 * 用户发表的主题（空间 `do=thread&view=me&type=thread` 页）解析。
 * 结构与导读页一致：整条是 `li.forumlist_li`，标题在 `.mmlist_li_box`，
 * 版块在 `.comiis_xznalist_bk`，时间在 `.f_d`。
 */
object UserThreadScraper {

    fun parse(html: String, base: String): List<UserThreadView> {
        val doc = Jsoup.parse(html, base)
        return doc.select("li.forumlist_li").mapNotNull { li ->
            val box = li.selectFirst(".mmlist_li_box") ?: li
            val a = box.selectFirst("h2 a[href*=thread-]") ?: return@mapNotNull null
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1)
                ?: return@mapNotNull null
            val title = ElementClean(a).ifBlank { return@mapNotNull null }
            UserThreadView(
                tid = Tid(tid),
                title = title,
                summary = (box.selectFirst(".list_body") ?: box.selectFirst("a.f_b"))
                    ?.text()?.replace(PUA, "")?.trim().orEmpty(),
                forum = PUA.replace(
                    li.selectFirst(".comiis_xznalist_bk a[href*=forum-]")?.text().orEmpty(), "",
                ).trim(),
                time = li.selectFirst(".f_d")?.text()?.trim().orEmpty(),
                images = box.select("img[src*=data/attachment]").mapNotNull { it.attr("src").takeIf { u -> u.isNotBlank() } }
                    .map { absUrl(base, it) }.distinct().take(3),
            )
        }
    }
}
