package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Test

class UserReplyScraperTest {

    @Test
    fun parses_user_reply_rows() {
        val html = """
            <div class="mmlist_li_box">
              <h2><a href="thread-777-1-1.html">回复过的帖子</a></h2>
              <a class="f_b">我在帖子里的回复内容</a>
              <div class="f_d">昨天 12:30</div>
            </div>
        """.trimIndent()
        val list = UserReplyScraper.parse(html, "https://src.top")
        assertEquals(1, list.size)
        assertEquals("777", list[0].tid.value)
        assertEquals("回复过的帖子", list[0].title)
        assertEquals("我在帖子里的回复内容", list[0].summary)
        assertEquals("昨天 12:30", list[0].time)
    }
}