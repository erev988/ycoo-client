package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RankScraperTest {

    @Test
    fun seven_day_board_strips_rank_prefix_and_viewer_count() {
        val html = """
            <div class="comiis_mh_list19"><ul>
              <li><a href="thread-111-1-1.html">1. 热帖标题 25人在看</a><span class="f_d">25人在看</span></li>
              <li><a href="thread-222-1-1.html">2. 另一个帖 3人在看</a><span class="f_d">3人在看</span></li>
            </ul></div>
        """.trimIndent()
        val list = RankScraper.parseSeven(html, "https://src.top")
        assertEquals(2, list.size)
        assertEquals("111", list[0].tid.value)
        assertEquals("热帖标题", list[0].title)
        assertEquals("25人在看", list[0].extra)
    }

    @Test
    fun seven_board_skips_items_without_viewer_count() {
        val html = """<div class="comiis_mh_list19"><ul>
            <li><a href="thread-333-1-1.html">没有人在看</a><span class="f_d">广告</span></li>
        </ul></div>"""
        assertTrue(RankScraper.parseSeven(html, "https://src.top").isEmpty())
    }

    @Test
    fun week_board_reads_thread_links() {
        val html = """<div class="comiis_ranklist_box_all"><a href="thread-444-1-1.html">周榜第一</a></div>"""
        val list = RankScraper.parseWeek(html, "https://src.top")
        assertEquals(1, list.size)
        assertEquals("444", list[0].tid.value)
        assertEquals("周榜第一", list[0].title)
    }

    @Test
    fun hot_fallback_reads_title_attr_and_viewer_count() {
        val html = """<a href="thread-555-1-1.html" title="热帖标题">热帖标题 8人在看</a>"""
        val list = RankScraper.parseHot(html, "https://src.top")
        assertEquals(1, list.size)
        assertEquals("555", list[0].tid.value)
        assertEquals("热帖标题", list[0].title)
        assertEquals("8人在看", list[0].extra)
    }
}