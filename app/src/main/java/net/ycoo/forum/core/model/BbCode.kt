package net.ycoo.forum.core.model

/**
 * BBCode 编辑操作（纯函数）。
 *
 * 站点在 `htmlon=0` 下按 BBCode 解析正文，所以富文本工具栏的正确形态是
 * 「在选区的两侧插入标记」，而不是维护一份富文本 DOM：
 * 后者既容易与站点解析结果不一致，也会在草稿还原时丢失格式。
 *
 * 所有函数都接受并返回 `(text, selectionStart, selectionEnd)`，
 * UI 只需把结果塞回 `TextFieldValue`，不持有额外状态，因此可完整单测。
 */
object BbCode {

    /** 一次编辑的结果。 */
    data class Result(val text: String, val selectionStart: Int, val selectionEnd: Int)

    /**
     * 用 [open]/[close] 包裹选区。
     *
     * - 有选区：包住选区，光标留在标记之后
     * - 无选区：插入空标记对，光标落在中间，方便直接输入
     * - 已包裹：再次点击则去掉标记（简易开关，避免反复叠标记）
     */
    fun wrap(text: String, start: Int, end: Int, open: String, close: String, placeholder: String = ""): Result {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)

        // 已经包着 → 取消
        if (s >= open.length && e + close.length <= text.length &&
            text.substring(s - open.length, s) == open &&
            text.substring(e, e + close.length) == close
        ) {
            val inner = text.substring(s, e)
            val out = text.substring(0, s - open.length) + inner + text.substring(e + close.length)
            val ns = s - open.length
            return Result(out, ns, ns + inner.length)
        }

        val selected = text.substring(s, e)
        val body = selected.ifEmpty { placeholder }
        val out = text.substring(0, s) + open + body + close + text.substring(e)
        return if (selected.isEmpty()) {
            // 无选区：光标放在标记中间
            Result(out, s + open.length, s + open.length + body.length)
        } else {
            Result(out, s + open.length, s + open.length + body.length)
        }
    }

    /** 在光标处插入一段固定文本（表情、链接等）。 */
    fun insert(text: String, start: Int, end: Int, snippet: String): Result {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val out = text.substring(0, s) + snippet + text.substring(e)
        val caret = s + snippet.length
        return Result(out, caret, caret)
    }

    /** 在行首插入前缀（列表、引用）。多行时会逐行加。 */
    fun prefixLines(text: String, start: Int, end: Int, prefix: String): Result {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val lineStart = text.lastIndexOf('\n', (s - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val block = text.substring(lineStart, e)
        val replaced = block.split('\n').joinToString("\n") { prefix + it }
        val out = text.substring(0, lineStart) + replaced + text.substring(e)
        return Result(out, lineStart + replaced.length, lineStart + replaced.length)
    }

    // ---- 具体格式 ----

    fun bold(t: String, s: Int, e: Int) = wrap(t, s, e, "[b]", "[/b]", "粗体")
    fun italic(t: String, s: Int, e: Int) = wrap(t, s, e, "[i]", "[/i]", "斜体")
    fun underline(t: String, s: Int, e: Int) = wrap(t, s, e, "[u]", "[/u]", "下划线")
    fun strike(t: String, s: Int, e: Int) = wrap(t, s, e, "[s]", "[/s]", "删除线")
    fun code(t: String, s: Int, e: Int) = wrap(t, s, e, "[code]", "[/code]", "代码")
    fun quote(t: String, s: Int, e: Int) = wrap(t, s, e, "[quote]", "[/quote]", "")
    fun color(t: String, s: Int, e: Int, hex: String) = wrap(t, s, e, "[color=$hex]", "[/color]", "彩色文字")
    fun size(t: String, s: Int, e: Int, level: Int) = wrap(t, s, e, "[size=$level]", "[/size]", "文字")
    fun url(t: String, s: Int, e: Int, href: String) =
        if (e > s) wrap(t, s, e, "[url=$href]", "[/url]") else insert(t, s, e, "[url=$href]链接文字[/url]")

    /** 回复可见：正文需要被它包住才对未回复者隐藏 */
    fun hide(t: String, s: Int, e: Int) = wrap(t, s, e, "[hide]", "[/hide]", "回复后可见的内容")

    fun list(t: String, s: Int, e: Int) = wrap(t, s, e, "[list]\n[*]", "[/list]", "条目一\n[*]条目二")

    /**
     * BBCode 标记，拆成三条规则（按顺序分别剔除）：
     * 1. 带参数的开始标签：`[color=#fff]`、`[url=..]`、`[size=4]`
     * 2. 无参数的开始标签：`[b]`、`[hide]`、`[*]`
     * 3. 闭合标签：`[/b]`、`[/color]`、`[/url]` —— 闭合标签不带参数，
     *    必须单独一条，否则 `[/color]` 会被当成普通文本。
     */
    private val TAG_OPEN_ARG = Regex("""\[(?:color|size|url)=[^\]]*\]""")
    private val TAG_OPEN_PLAIN = Regex("""\[(?:b|i|u|s|code|quote|hide|list|free|url|\*)\]""")
    private val TAG_CLOSE = Regex("""\[/(?:b|i|u|s|code|quote|hide|list|free|url|color|size)\]""")

    fun visibleLength(text: String): Int =
        TAG_CLOSE.replace(TAG_OPEN_PLAIN.replace(TAG_OPEN_ARG.replace(text, ""), ""), "").length
}
