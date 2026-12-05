package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.RankItemView
import net.ycoo.forum.core.model.Tid
import org.jsoup.Jsoup

/**
 * 榜单解析。三种来源（comiis 七日榜 / misc ranklist / 通用热帖）结构不同，
 * 各一个 parse 函数，repository 决定用哪个/如何降级。
 */
object RankScraper {

    /** 首页「七日排行榜」：comiis_app_portal pid=28 的 .comiis_mh_list19（已去 CDATA）。 */
    fun parseSeven(html: String, base: String): List<RankItemView> {
        val doc = Jsoup.parse(html, base)
        val out = LinkedHashMap<String, RankItemView>()
        for (li in doc.select(".comiis_mh_list19 li")) {
            val a = li.selectFirst("a[href*=thread-]") ?: continue
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: continue
            val extra = li.selectFirst(".f_d")?.text()?.trim().orEmpty()
            if (extra.isBlank() || !extra.contains("人在看")) continue
            val title = ElementClean(a)
                .replace(Regex("[\\d,，]+\\s*人在看"), "")
                .replace(Regex("^\\s*\\d+[.、]?\\s*"), "")
                .trim()
            if (title.isBlank()) continue
            out[tid] = RankItemView(Tid(tid), title, extra)
        }
        return out.values.toList()
    }

    /** misc.php ranklist 周榜/月榜：取所有 thread- 链接标题。 */
    fun parseWeek(html: String, base: String): List<RankItemView> {
        val doc = Jsoup.parse(html, base)
        val out = LinkedHashMap<String, RankItemView>()
        val links = doc.select(".comiis_ranklist_box_all a[href*=thread-], .comiis_ranklist_box a[href*=thread-]")
            .ifEmpty { doc.select("a[href*=thread-]") }
        for (a in links) {
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: continue
            val t = ElementClean(a)
            if (t.isBlank() || t.length <= 1 || t.contains("签到")) continue
            if (tid !in out) out[tid] = RankItemView(Tid(tid), t, "")
        }
        return out.values.take(20).toList()
    }

    /** 通用热帖兜底：所有 thread-/tid= 链接。 */
    fun parseHot(html: String, base: String): List<RankItemView> {
        val doc = Jsoup.parse(html, base)
        val out = LinkedHashMap<String, RankItemView>()
        for (a in doc.select("a[href*=thread-], a[href*=tid=]")) {
            val href = a.attr("href")
            val tid = Regex("thread-(\\d+)-").find(href)?.groupValues?.get(1)
                ?: Regex("tid=(\\d+)").find(href)?.groupValues?.get(1) ?: continue
            if (tid in out) continue
            val title = a.attr("title").ifBlank { a.text() }.trim()
            if (title.isBlank()) continue
            val extra = Regex("(\\d+)人在看").find(a.text())?.value.orEmpty()
            out[tid] = RankItemView(Tid(tid), title, extra)
        }
        return out.values.toList()
    }
}
