package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 导读页 scraper 的 fixture 测试：站点改版时这里先红。 */
class GuideScraperTest {

    private val html = """
        <html><body><ul>
        <li class="forumlist_li">
          <div class="top_user">张三</div>
          <a href="home.php?mod=space&uid=7">主页</a>
          <div class="f_d">3 分钟前</div>
          <div class="comiis_xznalist_bk"><a href="forum-36-1.html">技术区</a></div>
          <div class="mmlist_li_box">
            <h2><a href="thread-999-1-1.html">帖子标题<small>置顶</small></a></h2>
            <div class="list_body">这里是摘要内容</div>
            <img src="data/attachment/forum/a.jpg"/>
          </div>
          <div class="comiis_xznalist_bottom">
            <span class="comiis_tm">忽略</span>
            <span class="comiis_tm">12</span>
            <span class="comiis_tm">34</span>
          </div>
        </li>
        </ul></body></html>
    """.trimIndent()

    @Test
    fun parses_one_thread_with_all_fields() {
        val list = GuideScraper.parse(html, "https://src.top")
        assertEquals(1, list.size)
        val g = list[0]
        assertEquals("999", g.tid.value)
        assertEquals("帖子标题置顶", g.title) // small 里的文字会被 ElementClean 保留为普通文本
        assertEquals("技术区", g.forum)
        assertEquals("张三", g.author)
        assertEquals("7", g.authorId.value)
        assertEquals("3 分钟前", g.time)
        assertEquals("12", g.replies)
        assertEquals("34", g.views)
        assertEquals(listOf("https://src.top/data/attachment/forum/a.jpg"), g.imageUrls)
        assertTrue(g.summary.contains("摘要"))
    }

    @Test
    fun empty_html_yields_empty_list() {
        assertTrue(GuideScraper.parse("<html></html>", "https://src.top").isEmpty())
    }
}