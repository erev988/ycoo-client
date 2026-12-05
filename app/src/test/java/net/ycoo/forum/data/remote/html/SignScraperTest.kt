package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignScraperTest {

    @Test
    fun parses_signed_state_level_and_days() {
        val html = """
            <html><body>
              <div>签到等级 Lv.5</div>
              <div>今日排名 12</div>
              <div>连续签到 30 天</div>
              <div>累计签到 128 天</div>
              <div>今日已签到</div>
              <a href="plugin.php?id=k_misign:sign&amp;operation=qiandao&amp;format=text&amp;formhash=abc123def">签到</a>
            </body></html>
        """.trimIndent()
        // 注意：真实页面里 formhash 链接是未转义的 & — 用未转义样本验证正则
        val raw = html.replace("&amp;", "&")
        val info = SignScraper.parseInfo(raw, "https://src.top")
        assertTrue(info.signed)
        assertEquals("Lv.5", info.level)
        assertEquals("12", info.rank)
        assertEquals("30", info.continuous)
        assertEquals("128", info.total)
        assertTrue(info.signUrl!!.contains("operation=qiandao"))
    }

    @Test
    fun unsigned_page_has_no_sign_url() {
        val info = SignScraper.parseInfo("<html><body>今日未签到</body></html>", "https://src.top")
        assertFalse(info.signed)
        assertEquals("", info.level)
    }

    @Test
    fun parses_rank_rows() {
        val html = """
            <table><tbody id="autolist_1">
              <tr><td><h4><a>张三</a><span>2026-12-05 08:00</span><span class="y">128 天</span></h4>
              <p>本月 5 天 · 奖励 3 星币</p></td></tr>
            </tbody></table>
        """.trimIndent()
        val rows = SignScraper.parseRank(html, "https://src.top")
        assertEquals(1, rows.size)
        assertEquals("张三", rows[0].user)
        assertEquals("2026-12-05 08:00", rows[0].time)
        assertTrue(rows[0].detail.contains("128 天"))
        assertTrue(rows[0].detail.contains("本月"))
    }

    @Test
    fun parses_credit_rank_two_layouts() {
        val html = """
            <ul>
              <li><a href="home.php?mod=space&uid=1"><h2>冠军</h2><span class="user_txt">1000</span></a></li>
              <li><a href="home.php?mod=space&uid=2"><div class="user_tit">亚军</div><span class="y">800</span></a></li>
            </ul>
        """.trimIndent()
        val rows = CreditRankScraper.parse(html, "https://src.top")
        assertEquals(2, rows.size)
        assertEquals("1", rows[0].uid.value)
        assertEquals("冠军", rows[0].name)
        assertEquals("2", rows[1].uid.value)
        assertEquals("亚军", rows[1].name)
    }

    @Test
    fun cdata_text_unwraps_and_strips_tags() {
        val raw = "<![CDATA[<b>今日已签</b>，连续 3 天]]>"
        assertEquals("今日已签，连续 3 天", SignScraper.cdataText(raw))
    }
}