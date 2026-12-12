package net.ycoo.forum.ui

import net.ycoo.forum.ui.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 引用块拆分测试。
 *
 * 为什么重要：引用和正文如果长一个样，长回复里就分不清谁在说话
 * （用户的原始抱怨）。拆分后作者行能单独淡化显示。
 *
 * fixture 取自站点真实引用块文本。
 */
class SplitQuoteTest {

    @Test
    fun splits_author_line_from_body() {
        val raw = "回复 Seeker 发表于 2026-12-12 20:15\n722722"
        val q = splitQuote(raw)
        assertTrue("头部应含作者与时间", q.header.contains("Seeker") && q.header.contains("2026-12-12"))
        assertEquals("722722", q.text.text)
    }

    @Test
    fun body_keeps_multiple_lines() {
        val raw = "回复 张三 发表于 2026-12-11 09:00\n第一行\n第二行\n第三行"
        val q = splitQuote(raw)
        assertEquals("第一行\n第二行\n第三行", q.text.text)
    }

    @Test
    fun single_line_has_no_header() {
        // 没有换行说明没有作者行，整段都是正文
        val q = splitQuote("只有一段话")
        assertEquals("", q.header)
        assertEquals("只有一段话", q.text.text)
    }

    @Test
    fun dynamic_quote_header_is_recognized() {
        // 引用不同楼层时站点写的是「回复」，同样要能拆分
        val raw = "回复 游客 发表于 2026-1-1 00:00\n内容"
        val q = splitQuote(raw)
        assertTrue(q.header.contains("发表于"))
        assertEquals("内容", q.text.text)
    }

    @Test
    fun trailing_newline_does_not_break_split() {
        val raw = "回复 A 发表于 2026-12-12 20:15\n正文\n"
        val q = splitQuote(raw)
        assertEquals("正文", q.text.text)
    }

    @Test
    fun long_first_line_without_date_is_not_treated_as_header() {
        // 第一行很长且不含「发表于」时，不应误判为作者行而丢掉内容
        val longLine = "这是一段很长的正文内容".repeat(6)
        val raw = "$longLine\n第二段"
        val q = splitQuote(raw)
        assertEquals("", q.header)
        assertTrue(q.text.text.startsWith(longLine.take(10)))
        assertTrue("两段内容都要保留", q.text.text.contains("第二段"))
    }
}
