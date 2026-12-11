package net.ycoo.forum.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ThreadAccess 的不变量测试：
 * 「Locked ⇒ 不渲染正文、不取附件」。这是客户端唯一有真实业务的访问规则，
 * 必须能被一条会挂的测试守住。
 *
 * 实测依据（fid=106 悬赏问答，21 帖全量 + 全站 588 条列表记录）：
 * - 悬赏主题 special=3、price 是赏金（10/-15/-20/50…，可为负），**没有** netprice 字段
 * - 真付费主题 special=0、price>0、**有** netprice，未购买时正文是
 *   「付费主题, 价格 N 星币」（固定 13 字）
 */
class ThreadAccessTest {

    private fun of(special: Int, price: Int, netprice: Int?, body: String = "") =
        ThreadAccess.of(special = special, price = price, netprice = netprice, headMessage = body)

    @Test
    fun free_thread_allows_everything() {
        val a = of(0, 0, null, "随便看看")
        assertEquals(ThreadAccess.Free(ThreadKind.Normal), a)
        assertTrue(a.allowsBody)
        assertTrue(a.allowsAttachments)
    }

    // ---- 回归：悬赏问答区被误判为付费主题 ----

    @Test
    fun bounty_thread_with_price_is_never_paywalled() {
        // 悬赏帖 price 是赏金，不是售价；网页端也不需要购买
        val a = of(special = 3, price = 10, netprice = null, body = "网站链接：…问题描述：…")
        assertEquals(ThreadAccess.Free(ThreadKind.Bounty), a)
        assertTrue(a.allowsBody)
        assertTrue(a.allowsAttachments)
    }

    @Test
    fun bounty_thread_with_negative_price_is_free() {
        // 实测存在 price=-15/-20/-50 的悬赏帖；负价格更不能当售价
        assertEquals(ThreadAccess.Free(ThreadKind.Bounty), of(3, -15, null, "书名：…"))
        assertEquals(ThreadAccess.Free(ThreadKind.Bounty), of(3, -50, null, "求一个…"))
    }

    @Test
    fun bounty_thread_without_netprice_stays_free_even_with_paywall_like_body() {
        // 兜底：正文碰巧是占位文本也不能锁悬赏帖
        val a = of(special = 3, price = 20, netprice = null, body = "付费主题, 价格 20 星币")
        assertEquals(ThreadAccess.Free(ThreadKind.Bounty), a)
    }

    @Test
    fun poll_goods_activity_are_not_paywalled() {
        assertEquals(ThreadAccess.Free(ThreadKind.Poll), of(1, 20, 5, "付费主题, 价格 20 星币"))
        assertEquals(ThreadAccess.Free(ThreadKind.Goods), of(2, 20, 5, "付费主题, 价格 20 星币"))
        assertEquals(ThreadAccess.Free(ThreadKind.Activity), of(4, 20, 5, "付费主题, 价格 20 星币"))
    }

    // ---- 真付费主题 ----

    @Test
    fun paid_thread_with_placeholder_body_is_locked() {
        val a = of(special = 0, price = 20, netprice = 16, body = "付费主题, 价格 20 星币")
        assertEquals(ThreadAccess.Locked(20, ThreadKind.Normal), a)
        assertFalse(a.allowsBody)
        assertFalse(a.allowsAttachments)
    }

    @Test
    fun paid_thread_with_real_content_is_unlocked() {
        val a = of(special = 0, price = 20, netprice = 16, body = "这是购买后拿到的正常正文")
        assertEquals(ThreadAccess.Unlocked(20, ThreadKind.Normal), a)
        assertTrue(a.allowsAttachments)
    }

    @Test
    fun paid_price_without_netprice_is_free() {
        // 缺结算字段 = 不是真付费主题（悬赏帖正是这种结构）
        assertEquals(ThreadAccess.Free(ThreadKind.Normal), of(0, 20, null, "付费主题, 价格 20 星币"))
    }

    @Test
    fun negative_or_zero_price_is_free() {
        assertEquals(ThreadAccess.Free(ThreadKind.Normal), of(0, -1, null, "关闭！！"))
        assertEquals(ThreadAccess.Free(ThreadKind.Normal), of(0, 0, null, "随便看看"))
    }

    @Test
    fun paywall_body_tolerates_spacing_and_fullwidth_comma() {
        assertTrue(ThreadAccess.isPaywallBody("付费主题, 价格 2 星币"))
        assertTrue(ThreadAccess.isPaywallBody("  付费主题，价格 2 星币  "))
        assertTrue(ThreadAccess.isPaywallBody("付费主题,价格2星币"))
        // 只是正文里提到这串字不算占位
        assertFalse(ThreadAccess.isPaywallBody("付费主题, 价格 2 星币 这个提示好烦"))
        assertFalse(ThreadAccess.isPaywallBody("付费主题这个词出现在免费帖里"))
    }

    // ---- 列表摘要占位 ----

    @Test
    fun list_placeholder_is_recognised_but_not_evidence_of_payment() {
        val s = "**** 本内容购买后可见 ****"
        assertTrue(ThreadAccess.isListPlaceholder(s))
        // 悬赏帖的摘要也被服务端替换成这句话，所以同一句在悬赏帖上必须仍然判 Free
        assertEquals(ThreadAccess.Free(ThreadKind.Bounty), of(3, 10, null, s))
    }

    @Test
    fun normal_summary_is_not_placeholder() {
        assertFalse(ThreadAccess.isListPlaceholder("网站链接：https://example.com"))
        assertFalse(ThreadAccess.isListPlaceholder(""))
    }

    // ---- 列表粗判定 ----

    @Test
    fun list_level_check_only_suspects_normal_threads() {
        assertTrue(threadMayBePaywalled(special = 0, price = 5))
        assertFalse(threadMayBePaywalled(special = 3, price = 10))
        assertFalse(threadMayBePaywalled(special = 0, price = 0))
        assertFalse(threadMayBePaywalled(special = 0, price = -1))
    }

    @Test
    fun unknown_special_is_treated_as_maybe_paywalled() {
        // 未知类型不排除收费，但同样要求 netprice 才落 Locked
        assertEquals(ThreadKind.Unknown, ThreadKind.of(99))
        assertEquals(ThreadAccess.Free(ThreadKind.Unknown), of(99, 20, null, "正文"))
    }

    // ---- 悬赏结束状态（已解决）----

    @Test
    fun bounty_is_settled_only_when_price_turns_negative() {
        // 实测 fid=106 全 19 帖：price<0 当且仅当网页标「悬赏已解决」，零例外
        assertTrue(isBountySettled(special = 3, price = -15))
        assertTrue(isBountySettled(special = 3, price = -50))
        assertFalse(isBountySettled(special = 3, price = 10))
        assertFalse(isBountySettled(special = 3, price = 0))
    }

    @Test
    fun non_bounty_negative_price_is_not_settled() {
        // price=-1 在普通主题里是内部标记，不是「已解决」
        assertFalse(isBountySettled(special = 0, price = -1))
        assertFalse(isBountySettled(special = 1, price = -10))
    }

    @Test
    fun settled_bounty_stays_free() {
        // 结束的悬赏与未结束的一样，都不该进付费墙
        assertEquals(ThreadAccess.Free(ThreadKind.Bounty), of(3, -15, null, "网站链接：…"))
    }
}
