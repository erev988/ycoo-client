package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.GuideThreadView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid
import org.jsoup.Jsoup

/**
 * 首页「最新」导读页（forum.php?mod=guide&view=newthread）解析。
 * 纯函数：只吃 HTML 字符串 + base，不发请求，方便用 fixture 测试。
 */
object GuideScraper {

    fun parse(html: String, base: String): List<GuideThreadView> {
        val doc = Jsoup.parse(html, base)
        return doc.select("li.forumlist_li").mapNotNull { li ->
            val box = li.selectFirst(".mmlist_li_box") ?: li
            val a = box.selectFirst("h2 a[href*=thread-]") ?: li.selectFirst("h2 a[href*=thread-]") ?: return@mapNotNull null
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: return@mapNotNull null
            val title = ElementClean(a).ifBlank { return@mapNotNull null }
            val uid = li.selectFirst("a[href*=space][href*=uid=], a[href*=uid=]")
                ?.let { Regex("uid=(\\d+)").find(it.attr("href"))?.groupValues?.get(1) }.orEmpty()
            val nums = li.select(".comiis_xznalist_bottom span.comiis_tm").map { it.text().replace(PUA, "").trim() }
            GuideThreadView(
                tid = Tid(tid),
                title = title,
                summary = (box.selectFirst(".list_body") ?: box.selectFirst("a.f_b"))?.text()?.replace(PUA, "")?.trim().orEmpty(),
                forum = PUA.replace(li.selectFirst(".comiis_xznalist_bk a[href*=forum-]")?.text() ?: guideForum(box), "").trim(),
                author = li.selectFirst(".top_user")?.text()?.trim().orEmpty(),
                authorId = Uid(uid),
                time = li.selectFirst(".f_d")?.text()?.trim().orEmpty(),
                replies = nums.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: "0",
                views = nums.getOrNull(2)?.takeIf { it.isNotEmpty() } ?: "0",
                imageUrls = box.select("img[src*=data/attachment]").mapNotNull { it.attr("src").takeIf { u -> u.isNotBlank() } }
                    .map { absUrl(base, it) }.distinct().take(3),
            )
        }
    }
}
