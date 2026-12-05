package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 空间操作返回语义化：成功 / 已做过 / 无权限，不再靠 UI 匹配文案。 */
class SpacecpScraperTest {

    @Test
    fun access_denied_becomes_denied() {
        assertTrue(SpacecpScraper.parse("Access Denied", "add") is SpacecpResult.Denied)
    }

    @Test
    fun friend_request_pending_becomes_success() {
        val r = SpacecpScraper.parse("<![CDATA[好友请求已发送]]>", "friend")
        assertTrue(r is SpacecpResult.Success)
        assertTrue((r as SpacecpResult.Success).text.contains("等待对方通过"))
    }

    @Test
    fun already_friend_becomes_message() {
        val r = SpacecpScraper.parse("<![CDATA[不能添加自己为好友]]>", "friend")
        assertTrue(r is SpacecpResult.Message)
    }

    @Test
    fun alert_element_takes_precedence() {
        val r = SpacecpScraper.parse("<![CDATA[<div class='alert_info'>已发送好友请求</div>]]>", "friend")
        assertTrue(r is SpacecpResult.Message)
        assertEquals("已发送好友请求", (r as SpacecpResult.Message).text)
    }
}