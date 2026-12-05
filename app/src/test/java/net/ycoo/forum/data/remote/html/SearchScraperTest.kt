package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchScraperTest {

    // 真实 Discuz 输出的 href 用 &amp; 转义；Jsoup 会解码成 &，scraper 的正则按 & 解析。
    private val html = """
        <html><body>
          <p>共找到 <b>1</b> 项符合查询结果</p>
          <dl class="result-list">
            <dt>
              <a href="forum.php?mod=viewthread&amp;tid=555&amp;extra=page%3D1#pid666">
                <h4>搜索到的标题<small> - 技术区</small></h4>
              </a>
            </dt>
            <dd>
              <p class="field-info">
                <a href="forum.php?mod=forumdisplay&amp;fid=36">技术区</a>
                <a href="home.php?mod=space&amp;uid=7">李四</a>
                <span>发帖时间:2026-01-01</span>
              </p>
              <p>这是搜索命中的摘要片段</p>
            </dd>
          </dl>
        </body></html>
    """.trimIndent()

    @Test
    fun parses_total_and_hit_fields() {
        val r = SearchScraper.parse(html, "https://src.top")
        assertEquals("1", r.total)
        assertEquals(1, r.hits.size)
        val h = r.hits[0]
        assertEquals("555", h.tid.value)
        assertEquals("666", h.pid.value)
        assertEquals("搜索到的标题", h.title) // small 被移除
        assertEquals("技术区", h.forum)
        assertEquals("李四", h.author)
        assertEquals("7", h.authorUid.value)
        assertEquals("2026-01-01", h.date)
        assertEquals("这是搜索命中的摘要片段", h.summary)
    }

    @Test
    fun missing_result_list_returns_empty_hits() {
        val r = SearchScraper.parse("<html><body></body></html>", "https://src.top")
        assertEquals("0", r.total)
        assertEquals(0, r.hits.size)
    }
}