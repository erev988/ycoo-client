package net.ycoo.forum.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 悬赏答案付费状态的不变量。
 *
 * 实测依据：
 * - 插件 `asc_rewardthread_pay` 的支付接口**成功与失败都返回 HTTP 200 + 空响应体**
 * - 帖子网页是否带 `asc_rewardthread_pay:buy` 链接，才是唯一可靠判据
 * - 同一帖对不同账号表现不同：未购账号有链接、已购账号没有（用 seeker / erev 对照验证过）
 */
class BountyAnswerTest {

    private fun answer(
        message: String = "https://example.com/source.json",
        price: Int = 0,
        unlocked: Boolean = false,
    ) = BountyAnswer(
        pid = Pid("3280788"),
        author = "某人",
        authorId = Uid("53246"),
        message = message,
        price = price,
        unlocked = unlocked,
    )

    @Test
    fun locked_answer_hides_its_body() {
        val a = answer(message = "真实答案内容", price = 12, unlocked = false)
        // UI 只能通过 visibleMessage 拿正文；未解锁时必须为 null
        assertNull("未解锁不得暴露正文", a.visibleMessage)
        // 但原始数据仍保留，供解锁后展示与测试断言
        assertEquals("真实答案内容", a.message)
    }

    @Test
    fun unlocked_answer_exposes_body() {
        val a = answer(message = "真实答案内容", price = 12, unlocked = true)
        assertEquals("真实答案内容", a.visibleMessage)
    }

    @Test
    fun free_answer_is_unlocked_with_zero_price() {
        val a = answer(message = "免费答案", price = 0, unlocked = true)
        assertEquals("免费答案", a.visibleMessage)
        assertEquals(0, a.price)
    }

    // ---- 购买要求（网页解析结果）----

    @Test
    fun requirement_needs_payment_only_when_price_positive() {
        assertTrue(BountyPayRequirement(price = 3, pid = Pid("1"), formHash = "abc").needsPayment)
        assertFalse("没有购买入口就不拦", BountyPayRequirement(null, null, null).needsPayment)
        // 链接在但金额没解析出来：price 为 null 时上层会以此判「不拦」，
        // 因此解析器必须保住 pid 与 formHash，且实际站点一定带金额文本
        assertFalse(BountyPayRequirement(price = 0, pid = Pid("1"), formHash = "abc").needsPayment)
    }

    @Test
    fun settled_bounty_still_may_require_payment() {
        // 悬赏已结束（price 为负）不代表答案免费：付费墙与赏金状态互相独立
        // 实测 tid=179100：price=-5 已解决，但对未购账号仍要求支付 3 星币
        assertTrue(isBountySettled(special = 3, price = -5))
    }
}
