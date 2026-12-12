package net.ycoo.forum.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 正文解析测试。
 *
 * 重点钉住站点的**真实引用结构**：移动接口给的是
 * `<div class="reply_wrap">`，不是 `<blockquote>`。
 * 早期只认 blockquote，导致引用块根本没被识别、原样当成正文渲染。
 */
class ParseHtmlQuoteTest {

    private val linkColor = Color(0xFF2563EB)

    /** 站点移动接口返回的真实引用楼（pid 3288018）。 */
    private val realQuote = """
        <div class="reply_wrap"><a href="https://ycoo.net/forum.php?mod=redirect&amp;amp;goto=findpost&amp;amp;pid=3287982&amp;amp;ptid=182174"><font color="#999999">Seeker 发表于 2026-12-12 20:15</font></a><br />
        722722</div><br />
        QTEST999
    """.trimIndent()

    @Test
    fun reply_wrap_is_parsed_as_quote() {
        val blocks = parseHtml(realQuote, linkColor)
        val quote = blocks.filterIsInstance<Block.Quote>().firstOrNull()
        assertTrue("reply_wrap 必须识别为引用块", quote != null)
        assertTrue("作者行应含作者名", quote!!.header.contains("Seeker"))
        assertTrue("作者行应含时间", quote.header.contains("2026-12-12"))
        assertEquals("被引正文", "722722", quote.text.text)
    }

    @Test
    fun text_after_quote_stays_separate() {
        val blocks = parseHtml(realQuote, linkColor)
        val texts = blocks.filterIsInstance<Block.Text>().map { it.text.text }
        assertTrue("引用之后的回复正文要独立成段", texts.any { it.contains("QTEST999") })
    }

    @Test
    fun blockquote_still_supported() {
        // 站点 PC 版/其他版块可能用 blockquote，保留兼容
        val pc = """<blockquote>回复 张三 发表于 2026-12-11 09:00<br>原文内容</blockquote>"""
        val quote = parseHtml(pc, linkColor).filterIsInstance<Block.Quote>().firstOrNull()
        assertTrue("blockquote 也要能识别", quote != null)
        assertEquals("原文内容", quote!!.text.text)
    }

    @Test
    fun locked_div_is_parsed_as_locked() {
        val html = """<div class="locked">游客如果您要查看本帖隐藏内容请回复</div>"""
        val locked = parseHtml(html, linkColor).filterIsInstance<Block.Locked>().firstOrNull()
        assertTrue("回复可见必须识别为 Locked 块", locked != null)
        assertTrue(locked!!.text.contains("回复"))
    }

    @Test
    fun plain_text_has_no_quote_block() {
        val blocks = parseHtml("就是一段普通回复，没有引用", linkColor)
        assertTrue(blocks.none { it is Block.Quote })
    }
}
