package net.ycoo.forum.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilTest {
    @Test fun parseCount_units() {
        assertEquals(24000L, parseCount("2.4万"))
        assertEquals(24000L, parseCount("2.4w"))
        assertEquals(1200L, parseCount("1.2k"))
        assertEquals(123L, parseCount("123"))
        assertEquals(1234567L, parseCount("1,234,567"))
        assertEquals(0L, parseCount("abc"))
    }

    @Test fun relative_minutes() {
        val now = System.currentTimeMillis() / 1000
        val t = parseRelativeToEpoch("5 分钟前")
        assertTrue("5 分钟前应接近 now-300，实际差 ${now - t}", kotlin.math.abs(now - t - 300) <= 3)
    }

    @Test fun relative_days() {
        val now = System.currentTimeMillis() / 1000
        val t = parseRelativeToEpoch("3 天前")
        assertTrue(kotlin.math.abs(now - t - 3 * 86400) <= 3)
    }

    @Test fun relative_plain_time_zero() {
        assertEquals(0L, parseRelativeToEpoch("随便一段无法解析的文字"))
    }

    @Test fun format_empty() {
        assertEquals("", formatTime(0))
    }

    @Test fun strip_html() {
        assertEquals("你好 世界", stripHtml("<b>你好</b> <a href=x>世界</a>").replace("\u00A0", " "))
    }
}
