package net.ycoo.forum.data.repository

import kotlinx.coroutines.runBlocking
import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.AttachmentRef
import net.ycoo.forum.core.model.ThreadAccess
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.data.remote.discuz.AttachmentFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 附件端口的访问门禁测试：
 * 未解锁的付费主题必须在**发请求之前**被拦下——用计数假实现证伪。
 */
class AttachmentRepositoryImplTest {

    private val attachment = AttachmentRef(
        aid = "abc", filename = "book.epub", path = "data/attachment/forum/x.epub",
        url = "https://src.top/x.epub", isImage = false, sizeText = "1 MB",
        price = 0, readPerm = 0, downloads = 0,
    )

    private class CountingFetcher : AttachmentFetcher {
        var calls = 0
        override suspend fun fetch(tid: Tid, attachment: AttachmentRef): ByteArray {
            calls++
            return byteArrayOf(1, 2, 3)
        }
    }

    @Test
    fun locked_thread_never_touches_the_network() = runBlocking {
        val fetcher = CountingFetcher()
        val repo = AttachmentRepositoryImpl(fetcher)
        try {
            repo.fetch(Tid("99"), attachment, ThreadAccess.Locked(20))
            fail("Locked 状态必须抛错")
        } catch (e: AppError.PaymentRequired) {
            assertEquals(20, e.price)
        }
        assertEquals("未解锁时不应发起抓取", 0, fetcher.calls)
    }

    @Test
    fun unlocked_thread_fetches_bytes() = runBlocking {
        val fetcher = CountingFetcher()
        val repo = AttachmentRepositoryImpl(fetcher)
        val bytes = repo.fetch(Tid("99"), attachment, ThreadAccess.Unlocked(20))
        assertTrue(bytes.isNotEmpty())
        assertEquals(1, fetcher.calls)
    }

    @Test
    fun free_thread_fetches_bytes() = runBlocking {
        val fetcher = CountingFetcher()
        val repo = AttachmentRepositoryImpl(fetcher)
        repo.fetch(Tid("1"), attachment, ThreadAccess.Free())
        assertEquals(1, fetcher.calls)
    }
}