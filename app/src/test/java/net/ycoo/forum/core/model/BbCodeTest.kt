package net.ycoo.forum.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BBCode 编辑的纯函数测试。
 *
 * 工具栏的正确性完全取决于「选区 → 标记插入 → 光标位置」这三件事，
 * 一旦算错，用户点加粗就会把光标跳到别处，所以逐项钉住。
 */
class BbCodeTest {

    @Test
    fun wrap_with_selection_brackets_the_selection() {
        val r = BbCode.bold("hello world", 6, 11)
        assertEquals("hello [b]world[/b]", r.text)
        // 光标留在被包裹的内容内，方便继续调整
        assertEquals("world", r.text.substring(r.selectionStart, r.selectionEnd))
    }

    @Test
    fun wrap_with_empty_selection_inserts_placeholder_and_puts_caret_inside() {
        val r = BbCode.bold("abc", 3, 3)
        assertEquals("abc[b]粗体[/b]", r.text)
        assertEquals("粗体", r.text.substring(r.selectionStart, r.selectionEnd))
    }

    @Test
    fun wrap_again_unwraps() {
        // 先加粗，再选中内容加一次，应该取消标记（开关行为）
        val once = BbCode.bold("abc", 0, 3)
        assertEquals("[b]abc[/b]", once.text)
        val twice = BbCode.bold(once.text, once.selectionStart, once.selectionEnd)
        assertEquals("abc", twice.text)
        assertEquals("abc", twice.text.substring(twice.selectionStart, twice.selectionEnd))
    }

    @Test
    fun insert_places_snippet_at_caret() {
        val r = BbCode.insert("ab", 1, 1, ":smile:")
        assertEquals("a:smile:b", r.text)
        assertEquals(8, r.selectionStart)
    }

    @Test
    fun insert_replaces_selection() {
        val r = BbCode.insert("abcdef", 1, 4, "X")
        assertEquals("aXef", r.text)
    }

    @Test
    fun prefix_lines_prefixes_each_line_of_selection() {
        val text = "第一行\n第二行\n第三行"
        val r = BbCode.prefixLines(text, 0, text.length, "> ")
        assertEquals("> 第一行\n> 第二行\n> 第三行", r.text)
    }

    @Test
    fun prefix_lines_only_touches_the_selected_lines() {
        val text = "a\nb\nc"
        // 只选第二行
        val r = BbCode.prefixLines(text, 2, 3, "> ")
        assertEquals("a\n> b\nc", r.text)
    }

    @Test
    fun color_and_size_carry_their_parameter() {
        assertEquals("[color=#FF0000]x[/color]", BbCode.color("x", 0, 1, "#FF0000").text)
        assertEquals("[size=4]x[/size]", BbCode.size("x", 0, 1, 4).text)
    }

    @Test
    fun url_wraps_selection_but_inserts_when_empty() {
        assertEquals("[url=https://a.com]点我[/url]", BbCode.url("点我", 0, 2, "https://a.com").text)
        val empty = BbCode.url("", 0, 0, "https://a.com")
        assertEquals("[url=https://a.com]链接文字[/url]", empty.text)
    }

    @Test
    fun hide_wraps_for_reply_only_content() {
        val r = BbCode.hide("秘密内容", 0, 4)
        assertEquals("[hide]秘密内容[/hide]", r.text)
    }

    @Test
    fun visible_length_ignores_bbcode_tags() {
        // 标记不计入字数，否则用户会被「字数」误导
        assertEquals(2, BbCode.visibleLength("[b]文字[/b]"))
        assertEquals(2, BbCode.visibleLength("[color=#FF0000]红[/color]字"))
        assertEquals(2, BbCode.visibleLength("[url=https://a.com]点我[/url]"))
        assertEquals(2, BbCode.visibleLength("[hide]隐藏[/hide]"))
        // 纯文本原样计数（不剥任何东西）
        assertEquals(5, BbCode.visibleLength("一二三Ab"))
    }

    @Test
    fun selection_bounds_are_clamped() {
        // 越界的选区不能让崩溃
        val r = BbCode.bold("abc", 99, 200)
        assertEquals("abc[b]粗体[/b]", r.text)
        val r2 = BbCode.bold("abc", -5, 1)
        assertTrue(r2.text.startsWith("[b]"))
    }
}
