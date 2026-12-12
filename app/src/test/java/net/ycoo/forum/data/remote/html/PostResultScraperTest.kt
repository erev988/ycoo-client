package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.error.AppError
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 网页表单提交结果判定测试。
 *
 * 判据全部来自实测：
 * - 提交成功会 302 回帖子页，正文在页内，没有提示块
 * - `System Error` 页是明确失败（「请求中含有非法字符」就这样触发）
 */
class PostResultScraperTest {

    @Test
    fun normal_thread_page_is_success() {
        val page = """
            <html><body><div class="comiis_message">帖子正文</div></body></html>
        """.trimIndent()
        PostResultScraper.throwIfFailed(page)
    }

    @Test
    fun system_error_page_throws_with_reason() {
        val page = """
            <html><head><title>ycoo.net - System Error</title></head>
            <body>Discuz! System Error 您当前的访问请求当中含有非法字符，已经被系统拒绝</body></html>
        """.trimIndent()
        try {
            PostResultScraper.throwIfFailed(page)
            fail("应抛出异常")
        } catch (e: AppError) {
            assertTrue("错误信息应包含原因", e.message?.contains("非法字符") == true)
        }
    }

    @Test
    fun system_error_without_reason_still_throws() {
        try {
            PostResultScraper.throwIfFailed("<html>Discuz! System Error</html>")
            fail("应抛出异常")
        } catch (e: AppError) {
            assertTrue(e.message?.isNotEmpty() == true)
        }
    }

    @Test
    fun pending_review_is_success() {
        // 站点对某些版块要求审核，这不是失败
        val page = """
            <div class="alert_info">本版回帖需要审核，您的帖子将在通过审核后显示</div>
        """.trimIndent()
        PostResultScraper.throwIfFailed(page)
    }

    @Test
    fun rate_limit_alert_throws() {
        val page = """<div class="alert_error">抱歉，您两次发表间隔少于 15 秒，请稍候再发表</div>"""
        try {
            PostResultScraper.throwIfFailed(page)
            fail("应抛出异常")
        } catch (e: AppError) {
            assertTrue(e.message?.contains("间隔") == true)
        }
    }

    @Test
    fun permission_denied_alert_throws() {
        val page = """<div class="alert_error">抱歉，您没有权限编辑他人帖子</div>"""
        try {
            PostResultScraper.throwIfFailed(page)
            fail("应抛出异常")
        } catch (e: AppError) {
            assertTrue(e.message?.contains("权限") == true)
        }
    }

    @Test
    fun unrelated_alert_is_not_treated_as_failure() {
        // 页面里可能有各种提示，只有明确失败词才抛
        val page = """<div class="alert_info">欢迎回来</div>"""
        PostResultScraper.throwIfFailed(page)
    }
}
