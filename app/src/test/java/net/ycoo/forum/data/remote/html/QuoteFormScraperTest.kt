package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 引用三件套抓取测试。
 *
 * fixture 取自站点真实回复页（带 repquote）的隐藏域片段。
 * 这些值的格式是实测出来的，不能靠猜：`noticeauthor` 是服务端加密串，
 * 自己拼 `uid|username` 会导致引用不生效（已验证）。
 */
class QuoteFormScraperTest {

    /** 真实回复页的隐藏域（属性顺序、HTML 实体转义都照原样） */
    private val realFragment = """
        <input type="hidden" name="formhash" id="formhash" value="6a1b442a" />
        <input type="hidden" name="posttime" id="posttime" value="1797078221" />
        <input type="hidden" name="noticeauthor" value="aeb77GMtmt5wQWtNKXw0HwxVaV+x68E1PwFlRhpXqi9bIamC" />
        <input type="hidden" name="noticetrimstr" value="[quote][size=2][url=forum.php?mod=redirect&amp;goto=findpost&amp;pid=3287982&amp;ptid=182174][color=#999999]Seeker 发表于 2026-12-12 20:15[/color][/url][/size]
    722722[/quote]" />
        <input type="hidden" name="noticeauthormsg" value="722722" />
    """.trimIndent()

    @Test
    fun parses_all_three_fields_from_real_page() {
        val q = QuoteFormScraper.parse(realFragment)
        assertTrue("三件套应解析成功", q != null && q.isComplete)
        assertEquals("aeb77GMtmt5wQWtNKXw0HwxVaV+x68E1PwFlRhpXqi9bIamC", q!!.noticeAuthor)
        assertTrue(q.noticeTrimStr.contains("[quote]"))
        assertEquals("722722", q.noticeAuthorMsg)
    }

    @Test
    fun html_entities_in_value_are_unescaped() {
        val q = QuoteFormScraper.parse(realFragment)!!
        // 提交前必须还原成 &，否则引用框里的链接会变成 &amp;
        assertTrue("应还原 &amp;", q.noticeTrimStr.contains("&goto="))
        assertTrue("不应残留 &amp;", !q.noticeTrimStr.contains("&amp;"))
    }

    @Test
    fun no_quote_fields_returns_null() {
        // 不带 repquote 的普通回复页：三个隐藏域都是空值
        val plain = """
            <input type="hidden" name="noticeauthor" value="" />
            <input type="hidden" name="noticetrimstr" value="" />
            <input type="hidden" name="noticeauthormsg" value="" />
        """.trimIndent()
        assertNull("空值视为没有引用", QuoteFormScraper.parse(plain))
    }

    @Test
    fun missing_noticetrimstr_returns_null() {
        // 只有 noticeauthor 不算完整，缺引用块就不能带引用
        val partial = """<input type="hidden" name="noticeauthor" value="abc123" />"""
        assertNull(QuoteFormScraper.parse(partial))
    }

    @Test
    fun form_fields_scraper_also_gets_formhash_and_posttime() {
        val f = FormFieldsScraper.parse(realFragment)
        assertEquals("6a1b442a", f.formHash)
        assertEquals("1797078221", f.postTime)
        assertTrue(f.quote?.isComplete == true)
    }

    @Test
    fun attribute_order_does_not_matter() {
        // value 在 name 之前的写法也要能解析
        val swapped = """<input value="deadbeef" type="hidden" name="formhash">"""
        assertEquals("deadbeef", FormFieldsScraper.parse(swapped).formHash)
    }
}
