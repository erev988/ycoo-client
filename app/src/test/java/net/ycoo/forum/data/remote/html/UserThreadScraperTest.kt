package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Test

class UserThreadScraperTest {

    @Test
    fun parses_user_own_threads() {
        val html = """
            <ul>
              <li class="forumlist_li comiis_znalist bg_f b_t b_b">
                <div class="forumlist_li_top cl">
                  <a href="home.php?mod=space&uid=53625&do=profile" class="wblist_tximg"><img src="./data/avatar/x.jpg"></a>
                  <h2><a href="home.php?mod=space&uid=53625&do=profile" class="top_user">某人</a></h2>
                  <div class="forumlist_li_time"><span class="f_d">3 小时前</span></div>
                </div>
                <div class="mmlist_li_box cl">
                  <h2><a href="thread-179900-1-1.html">我发的主题标题</a></h2>
                  <div class="list_body cl">主题摘要内容</div>
                  <div class="comiis_pyqlist_img"><img src="./data/attachment/image/1.jpg"></div>
                </div>
                <div class="comiis_xznalist_bk cl">
                  <a href="forum-49-1.html" class="bg_g f_0"><i class="comiis_font">&#xe6df;</i>主题专区</a>
                </div>
              </li>
            </ul>
        """.trimIndent()

        val list = UserThreadScraper.parse(html, "https://src.top")

        assertEquals(1, list.size)
        assertEquals("179900", list[0].tid.value)
        assertEquals("我发的主题标题", list[0].title)
        assertEquals("主题摘要内容", list[0].summary)
        assertEquals("主题专区", list[0].forum)
        assertEquals("3 小时前", list[0].time)
        assertEquals(listOf("https://src.top/data/attachment/image/1.jpg"), list[0].images)
    }

    @Test
    fun skips_rows_without_thread_link() {
        val html = """<li class="forumlist_li"><div class="mmlist_li_box"><h2><a href="forum-49-1.html">版块</a></h2></div></li>"""
        assertEquals(0, UserThreadScraper.parse(html, "https://src.top").size)
    }
}