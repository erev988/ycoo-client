package net.ycoo.forum.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 分页「还有下一页」判定。
 *
 * 回归背景：屏蔽词会把整页过滤成空。若用**过滤后**的条数判断是否到底，
 * 用户一旦屏蔽了常见词，就会出现「翻到某页就再也翻不动」。
 */
class PageTest {

    @Test
    fun empty_raw_page_is_end() {
        assertFalse(hasMorePages(rawCount = 0, curPage = 1, perPage = 20, total = 100))
    }

    @Test
    fun fully_filtered_page_still_has_more() {
        // 20 条全被屏蔽词命中，过滤后为 0，但总条数 100、第 1 页只是开头
        assertTrue(
            "整页被屏蔽也必须还能翻下一页",
            hasMorePages(rawCount = 20, curPage = 1, perPage = 20, total = 100)
        )
    }

    @Test
    fun last_page_has_no_more() {
        assertFalse(hasMorePages(rawCount = 20, curPage = 5, perPage = 20, total = 100))
        assertFalse(hasMorePages(rawCount = 7, curPage = 6, perPage = 20, total = 100))
    }

    @Test
    fun unknown_total_falls_back_to_raw_count() {
        // 导读页不提供总条数：本页有原文就当可能还有下一页
        assertTrue(hasMorePages(rawCount = 10, curPage = 2, perPage = 10, total = 0))
        assertFalse(hasMorePages(rawCount = 0, curPage = 2, perPage = 10, total = 0))
    }
}