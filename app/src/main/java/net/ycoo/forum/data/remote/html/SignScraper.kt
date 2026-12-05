package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.RankUserView
import net.ycoo.forum.core.model.SignInfoView
import net.ycoo.forum.core.model.SignRankView
import org.jsoup.Jsoup

/**
 * 插件页解析（签到 k_misign / 积分排行 / 通用 CDATA）。
 * 全部纯函数，可离线 fixture 测试。
 */
object SignScraper {

    /** 签到状态页：文字里带等级、排名、连续/累计天数，另有带 formhash 的签到链接。 */
    fun parseInfo(html: String, base: String): SignInfoView {
        val doc = Jsoup.parse(html, base)
        doc.select("script,style").remove()
        val text = doc.text()
        fun grab(re: String) = Regex(re).find(text)?.groupValues?.get(1).orEmpty()
        val url = Regex("plugin\\.php\\?id=k_misign:sign&operation=qiandao&format=text&formhash=[0-9a-f]+")
            .find(html)?.value
        return SignInfoView(
            signed = text.contains("已签到") || text.contains("今日已签"),
            level = grab("签到等级\\s*(Lv\\.\\d+)"),
            rank = grab("今日排名\\s*(\\d+)"),
            continuous = grab("连续签到\\s*(\\d+)\\s*天"),
            total = grab("累计签到\\s*(\\d+)\\s*天"),
            signUrl = url,
        )
    }

    /** 签到排行：每个 tbody[id^=autolist_] 是一个人。 */
    fun parseRank(html: String, base: String): List<SignRankView> {
        val doc = Jsoup.parse(html, base)
        return doc.select("tbody[id^=autolist_]").mapNotNull { tb ->
            val h4 = tb.selectFirst("h4") ?: return@mapNotNull null
            val user = h4.selectFirst("a")?.text()?.trim().orEmpty()
            if (user.isEmpty()) return@mapNotNull null
            val spans = h4.select("span")
            val time = spans.firstOrNull { !it.hasClass("y") }?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            val total = spans.firstOrNull { it.hasClass("y") }?.text()?.trim().orEmpty()
            val detail = listOf(total, tb.selectFirst("p")?.text()?.trim().orEmpty())
                .filter { it.isNotEmpty() }.joinToString(" · ")
            SignRankView(user, time, detail)
        }
    }

    /** 积分排行：前三名与第 4 名起是两种布局。 */
    fun parseCreditRank(html: String, base: String): List<RankUserView> = CreditRankScraper.parse(html, base)

    /** 去掉 inajax 的 CDATA 外壳并转纯文本（签到结果等）。 */
    fun cdataText(raw: String): String {
        val body = raw.substringAfter("<![CDATA[", raw).substringBefore("]]>")
        return Jsoup.parse(body).text()
    }
}

/** 积分排行榜（misc.php?mod=ranklist&type=member）。 */
object CreditRankScraper {
    fun parse(html: String, base: String): List<RankUserView> {
        val doc = Jsoup.parse(html, base)
        val out = LinkedHashMap<String, RankUserView>()
        for (a in doc.select("li > a[href*=uid=]")) {
            val uid = Regex("uid=(\\d+)").find(a.attr("href"))?.groupValues?.get(1) ?: continue
            val name = (a.selectFirst("h2") ?: a.selectFirst(".user_tit"))?.text()?.trim().orEmpty()
            val v = (a.selectFirst(".user_txt") ?: a.selectFirst("span.y"))?.text()?.trim().orEmpty()
            if (name.isEmpty() || v.isEmpty()) continue
            if (uid !in out) out[uid] = RankUserView(
                uid = net.ycoo.forum.core.model.Uid(uid),
                name = name,
                value = v.replace("积分", " 积分"),
            )
        }
        return out.values.toList()
    }
}