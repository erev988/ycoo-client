package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.SearchHitView
import net.ycoo.forum.core.model.SearchResultView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid
import org.jsoup.Jsoup

/** xunsearch 搜索结果页解析（plugin.php?id=twpx_xunsearch...）。 */
object SearchScraper {

    fun parse(html: String, base: String): SearchResultView {
        val doc = Jsoup.parse(html, base)
        val total = doc.selectFirst("p:contains(项符合查询结果) b")?.text() ?: "0"
        val hits = ArrayList<SearchHitView>()
        val dl = doc.selectFirst("dl.result-list") ?: return SearchResultView(total, hits)
        val dts = dl.select("> dt")
        val dds = dl.select("> dd")
        for (i in dts.indices) {
            val a = dts[i].selectFirst("a[href*=tid=]") ?: continue
            val href = a.attr("href")
            val tid = Regex("tid=(\\d+)").find(href)?.groupValues?.get(1) ?: continue
            val pid = Regex("pid(\\d+)").find(href)?.groupValues?.get(1) ?: ""
            val h4 = a.selectFirst("h4")
            h4?.select("small")?.remove()
            val title = (h4?.text() ?: a.text()).replace(Regex("^\\d+\\s+"), "")
            val dd = dds.getOrNull(i)
            val info = dd?.selectFirst("p.field-info")
            val summary = dd?.select("p")?.firstOrNull { !it.hasClass("field-info") && it.select("img").isEmpty() }?.text().orEmpty()
            val authorA = info?.selectFirst("a[href*=uid=]")
            hits += SearchHitView(
                tid = Tid(tid),
                pid = Pid(pid),
                title = title,
                summary = summary.take(140),
                author = authorA?.text().orEmpty(),
                authorUid = Uid(Regex("uid=(\\d+)").find(authorA?.attr("href").orEmpty())?.groupValues?.get(1).orEmpty()),
                forum = info?.selectFirst("a[href*=fid=]")?.text().orEmpty(),
                date = info?.selectFirst("span")?.text()?.removePrefix("发帖时间:")?.trim().orEmpty(),
            )
        }
        return SearchResultView(total, hits)
    }
}
