package net.ycoo.forum.data.remote.mapper

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import net.ycoo.forum.core.model.ThreadAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 帖子楼层映射：重点验证「Locked ⇒ 模型层不带附件」这条不变量，
 * 以及正文已引用的图片不会被重复追加。
 */
class ThreadMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }
    private val mapper = ThreadMapper(json) { "https://src.top/$it" }

    /** 正文里引用了 a.jpg，附件里还有 b.epub 与未被引用的封面 a1 */
    private fun samplePost(
        pid: String = "11",
        position: String = "1",
        message: String = "正文里有一张图 a.jpg",
    ): JsonObject = json.parseToJsonElement(
        """
        {
          "pid":"$pid","tid":"99","author":"张三","authorid":"7",
          "dbdateline":"1700000000","dateline":"1700000001","position":"$position",
          "message":"$message",
          "attachments":{
            "a1":{"aid":"a1","filename":"封面.jpg","isimage":"1","url":"data/attachment/forum/","attachment":"a.jpg","attachsize":"12 KB","price":"0","downloads":"3"},
            "a2":{"aid":"a2","filename":"书.epub","isimage":"0","url":"data/attachment/forum/","attachment":"b.epub","attachsize":"2 MB","price":"0","downloads":"9"}
          },
          "imagelist":["a1","a2"]
        }
        """.trimIndent()
    ).jsonObject

    @Test
    fun unlocked_post_keeps_attachments_and_dedups_referenced_images() {
        val p = mapper.post(samplePost(), ThreadAccess.Unlocked(20))!!
        assertEquals(2, p.attachments.size)
        assertEquals("https://src.top/data/attachment/forum/b.epub", p.attachments[1].url)
        assertEquals(9, p.attachments[1].downloads)
        assertFalse(p.isPaywallPlaceholder)
        // a.jpg 已在正文中出现 → 只追加 b.epub
        assertEquals(listOf("b.epub"), p.extraImages.map { it.path })
    }

    @Test
    fun locked_post_strips_attachments_only_on_the_paywall_floor() {
        // 服务端真实占位文本（实测固定 13 字，价格内嵌）
        val placeholder = samplePost(pid = "11", position = "1", message = "付费主题, 价格 20 星币")
        val p = mapper.post(placeholder, ThreadAccess.Locked(20))!!
        assertTrue("占位楼层要能被 UI 识别", p.isPaywallPlaceholder)
        assertTrue("占位楼层不带附件", p.attachments.isEmpty())
        assertTrue("占位楼层不追加图片", p.extraImages.isEmpty())
    }

    /**
     * 回归：付费主题下的普通回复不能被标成「去购买」。
     * 旧实现用 `access is Locked` 一刀切，导致所有楼层都显示购买入口。
     */
    @Test
    fun locked_thread_keeps_replies_readable() {
        val reply = samplePost(pid = "12", position = "2", message = "这是正常的回复内容")
        val p = mapper.post(reply, ThreadAccess.Locked(20))!!
        assertFalse("普通回复不是付费墙占位", p.isPaywallPlaceholder)
        assertEquals("普通回复仍可展示（正文由 UI 渲染）", "这是正常的回复内容", p.message)
    }

    @Test
    fun free_post_maps_times_and_position() {
        val p = mapper.post(samplePost(), ThreadAccess.Free())!!
        assertEquals(1700000000L, p.postTime)
        assertEquals("1700000001", p.timeText)
        assertEquals(1, p.position)
        assertEquals("7", p.authorId.value)
        assertFalse(p.isPaywallPlaceholder)
    }
}