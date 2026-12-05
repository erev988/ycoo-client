package net.ycoo.forum.data.remote.mapper

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import net.ycoo.forum.data.remote.dto.ForumDto
import net.ycoo.forum.data.remote.dto.ThreadItemDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 契约测试：用贴近真实响应的样本喂 DTO，验证「站点方言 → 领域模型」的翻译。
 * 站点字段一旦改名，这里会先红，而不是线上默默错。
 */
class ForumMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }
    private val mapper = ForumMapper { "https://src.top/$it" }

    @Test
    fun forum_maps_numbers_and_resolves_icon() {
        // threads 是数字、posts 是字符串——LooseString 应都能吃下
        val d = json.decodeFromString<ForumDto>(
            """{"fid":"36","name":"技术","icon":"data/attachment/common/x.png",
               "threads":1234,"posts":"5678","todayposts":3,"description":"x"}"""
        )
        val s = mapper.forum(d)
        assertEquals("36", s.fid.value)
        assertEquals("技术", s.name)
        assertEquals("https://src.top/data/attachment/common/x.png", s.iconUrl)
        assertEquals(1234, s.threads)
        assertEquals(5678, s.posts)
        assertEquals(3, s.todayPosts)
    }

    @Test
    fun forum_without_icon_has_null_icon() {
        val d = json.decodeFromString<ForumDto>("""{"fid":"1","name":"A","threads":"0"}""")
        assertNull(mapper.forum(d).iconUrl)
    }

    @Test
    fun thread_maps_fields_flags_and_images() {
        val d = json.decodeFromString<ThreadItemDto>(
            """{"tid":"99","fid":"36","subject":"标题","message":"正文","author":"张三","authorid":"7",
               "dbdateline":"1700000000","dateline":"1700000001","views":"12","replies":"3",
               "displayorder":"1","digest":"0","special":"3","price":"20","readperm":"0",
               "attachmentImagePreviewList":[{"attachment":"a.jpg"},{"attachment":""}]}"""
        )
        val s = mapper.thread(d)
        assertEquals("99", s.tid.value)
        assertEquals("36", s.fid.value)
        assertEquals("标题", s.title)
        assertEquals("张三", s.author)
        assertEquals("7", s.authorId.value)
        assertEquals(1700000000L, s.postTime)
        assertEquals("1700000001", s.postTimeText)
        assertEquals(12, s.views)
        assertEquals(3, s.replies)
        assertTrue(s.isTop)
        assertFalse(s.isDigest)
        assertEquals(3, s.special)
        assertEquals(20, s.price)
        // 空 attachment 被过滤，相对地址补成绝对
        assertEquals(listOf("https://src.top/data/attachment/forum/a.jpg"), s.imageUrls)
    }

    @Test
    fun thread_falls_back_to_dateline_when_dbdateline_missing() {
        val d = json.decodeFromString<ThreadItemDto>("""{"tid":"1","fid":"2","dbdateline":"","dateline":"1700000099"}""")
        assertEquals(1700000099L, mapper.thread(d).postTime)
    }
}
