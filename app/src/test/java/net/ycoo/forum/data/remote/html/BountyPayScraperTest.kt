package net.ycoo.forum.data.remote.html

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** BountyPayScraper 的 fixture 测试。样例取自站点真实输出结构。 */
class BountyPayScraperTest {

    /** 未支付：网页给出购买链接 + 金额。 */
    private val unpaid = """
        <div class="kmmessage f_b"><div style="margin:5px 0">
        <a href="javascript:;" onclick="popup.open('您当前有258星币,确认支付嘛' , 'confirm',
        'plugin.php?id=asc_rewardthread_pay:buy&formhash=dd656db3&act=pay&tid=181303&pid=3277908')"
        style="background:#3EBBFD;">支付12星币查看答案</a></div></div>
        <div class="kmall f_a"><a href="plugin.php?id=boan_group&frame=yes">繁星用户可免费查看答案</a></div>
    """.trimIndent()

    /** 已支付 / 免费答案：没有购买链接。 */
    private val paid = """
        <div class="kmmessage f_b">
        <div style="margin:5px 0"><a href="https://example.com/source.json">答案内容</a></div>
        </div>
    """.trimIndent()

    @Test
    fun parses_price_pid_and_formhash_when_unpaid() {
        val r = BountyPayScraper.parse(unpaid)
        assertTrue("未支付必须能识别", r.needsPayment)
        assertEquals(12, r.price)
        assertEquals("3277908", r.pid?.value)
        assertEquals("dd656db3", r.formHash)
    }

    @Test
    fun no_buy_link_means_unlocked() {
        val r = BountyPayScraper.parse(paid)
        assertFalse("没有购买入口就不该拦", r.needsPayment)
        assertNull(r.price)
        assertNull(r.pid)
        assertNull(r.formHash)
    }

    @Test
    fun empty_html_is_not_paywalled() {
        assertFalse(BountyPayScraper.parse("").needsPayment)
    }

    @Test
    fun tolerates_spacing_in_price_text() {
        val html = unpaid.replace("支付12星币", "支付 12 星币")
        assertEquals(12, BountyPayScraper.parse(html).price)
    }

    @Test
    fun different_price_is_read_from_text_not_assumed() {
        val html = unpaid.replace("支付12星币", "支付30星币")
        assertEquals(30, BountyPayScraper.parse(html).price)
    }

    @Test
    fun missing_price_text_still_detects_payment_needed() {
        // 链接在但金额文本没解析出来：仍必须判为需要支付，不能放行
        val html = unpaid.replace("支付12星币查看答案", "查看答案")
        val r = BountyPayScraper.parse(html)
        assertNull(r.price)
        assertEquals("3277908", r.pid?.value)
    }
}
