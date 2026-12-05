package net.ycoo.forum.core.model

import net.ycoo.forum.core.model.ThreadAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ThreadAccess 的不变量测试：
 * 「Locked ⇒ 不渲染正文、不取附件」。这是客户端唯一有真实业务的访问规则，
 * 必须能被一条会挂的测试守住。
 */
class ThreadAccessTest {

    @Test
    fun free_thread_allows_everything() {
        val a = ThreadAccess.of(price = 0, headMessage = "随便看看")
        assertEquals(ThreadAccess.Free, a)
        assertTrue(a.allowsBody)
        assertTrue(a.allowsAttachments)
    }

    @Test
    fun paid_thread_with_paywall_placeholder_is_locked() {
        val a = ThreadAccess.of(price = 20, headMessage = "付费主题，请先购买后查看")
        assertEquals(ThreadAccess.Locked(20), a)
    }

    @Test
    fun locked_forbids_body_and_attachments() {
        val a = ThreadAccess.of(price = 20, headMessage = "付费主题，请先购买后查看")
        assertFalse(a.allowsBody)
        assertFalse(a.allowsAttachments)
    }

    @Test
    fun paid_thread_with_real_content_is_unlocked() {
        val a = ThreadAccess.of(price = 20, headMessage = "这是购买后拿到的正常正文")
        assertEquals(ThreadAccess.Unlocked(20), a)
        assertTrue(a.allowsAttachments)
    }

    @Test
    fun placeholder_detection_tolerates_leading_whitespace() {
        assertEquals(ThreadAccess.Locked(5), ThreadAccess.of(5, "\n\n  付费主题已隐藏"))
    }

    @Test
    fun free_thread_with_placeholder_text_stays_free() {
        // 价格 0 时不做付费判定，避免普通帖子正文以「付费主题」开头就被误锁
        assertEquals(ThreadAccess.Free, ThreadAccess.of(0, "付费主题这个词出现在免费帖里"))
    }
}