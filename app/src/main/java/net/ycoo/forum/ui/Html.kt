package net.ycoo.forum.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import net.ycoo.forum.data.stripHtml
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextOverflow

/**
 * 帖子正文 HTML → 块列表。实测正文里只有 br/div.img/img/a/div.locked/strong/script（2026-11 抽样 20 帖），
 * 另外兼容 Discuz 常见的 blockquote/quote、font color、b/i/u、表情图片。
 */
sealed interface Block {
    data class Text(val text: AnnotatedString) : Block
    data class Image(val url: String, val smiley: Boolean) : Block
    data class Locked(val text: String) : Block

    /**
     * 被引用的楼。
     *
     * Discuz 的引用结构是「头部（作者 发表于 时间）+ <br> + 正文」，
     * 所以拆成 [header] 与 [text] 两部分：卡片里作者行要明显比正文弱，
     * 否则引用和正式回复混在一起分不清（用户的抱怨）。
     */
    data class Quote(
        val header: String,
        val text: AnnotatedString,
    ) : Block
}

private val blockTags = setOf("div", "p", "blockquote", "table", "tr", "li", "ul", "ol", "h1", "h2", "h3", "h4", "pre", "center")

/**
 * 拆出「引用块」的作者行与正文。
 *
 * Discuz 引用块里的文字形态是：
 * `回复 Seeker 发表于 2026-12-12 20:15\n722722`
 * 第一行是头部（含链接文字时可能更长），之后才是被引用的正文。
 * 找不到明显分隔时就整段当正文，不丢内容。
 */
internal fun splitQuote(raw: String): Block.Quote {
    val text = raw.trim()
    val nl = text.indexOf('\n')
    if (nl <= 0 || nl >= text.length - 1) return Block.Quote(header = "", text = AnnotatedString(text))
    val head = text.substring(0, nl).trim()
    val bodyRaw = text.substring(nl + 1).trim()
    // 头部应含作者与时间特征，否则视为普通换行（不误拆）
    val looksHeader = head.contains("发表于") || head.length <= 40
    return if (looksHeader && bodyRaw.isNotEmpty()) {
        Block.Quote(header = head, text = AnnotatedString(bodyRaw))
    } else {
        Block.Quote(header = "", text = AnnotatedString(text))
    }
}

fun parseHtml(html: String, linkColor: Color): List<Block> {
    val doc = Jsoup.parseBodyFragment(html, "https://ycoo.net/")
    doc.select("script, style, ignore_js_op > script").remove()
    val out = ArrayList<Block>()
    var sb = AnnotatedString.Builder()

    // 文字段结束：去掉首尾空行后输出，然后换一个新的 builder（Builder 不能清空）
    fun flush() {
        val t = sb.toAnnotatedString()
        val text = t.text
        var s = 0; var e = text.length
        while (s < e && (text[s] == '\n' || text[s] == ' ')) s++
        while (e > s && (text[e - 1] == '\n' || text[e - 1] == ' ')) e--
        if (e > s) out += Block.Text(t.subSequence(s, e))
        sb = AnnotatedString.Builder()
    }

    fun walk(node: Node) {
        when (node) {
            is TextNode -> sb.append(node.text().replace('\u00A0', ' '))
            is Element -> {
                val tag = node.tagName().lowercase()
                when {
                    tag == "br" -> sb.append('\n')
                    tag == "img" -> {
                        val src = node.absUrl("file").ifEmpty { node.absUrl("zoomfile") }.ifEmpty { node.absUrl("src") }
                        if (src.isEmpty()) return
                        val smiley = node.attr("smilieid").isNotEmpty() || src.contains("/smiley/")
                        flush(); out += Block.Image(src, smiley)
                    }
                    node.hasClass("locked") -> { flush(); out += Block.Locked(node.text()) }
                    tag == "blockquote" || node.hasClass("quote") -> {
                        flush()
                        val q = AnnotatedString.Builder(); inline(node, q, linkColor)
                        val txt = q.toAnnotatedString()
                        if (txt.text.isNotBlank()) out += splitQuote(txt.text)
                    }
                    tag == "a" -> {
                        val href = node.absUrl("href")
                        val inner = node.select("img")
                        if (inner.isNotEmpty() && node.text().isBlank()) { node.childNodes().forEach { walk(it) }; return }
                        if (href.isEmpty()) { node.childNodes().forEach { walk(it) }; return }
                        sb.withLink(LinkAnnotation.Url(href, TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)))) {
                            append(node.text().ifBlank { href })
                        }
                    }
                    tag == "strong" || tag == "b" -> sb.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { node.childNodes().forEach { walk(it) } }
                    tag == "i" || tag == "em" -> sb.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { node.childNodes().forEach { walk(it) } }
                    tag == "u" -> sb.withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { node.childNodes().forEach { walk(it) } }
                    tag == "strike" || tag == "del" || tag == "s" -> sb.withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { node.childNodes().forEach { walk(it) } }
                    tag == "font" && node.hasAttr("color") -> {
                        val c = parseColor(node.attr("color"))
                        if (c != null) sb.withStyle(SpanStyle(color = c)) { node.childNodes().forEach { walk(it) } }
                        else node.childNodes().forEach { walk(it) }
                    }
                    tag in blockTags -> {
                        if (sb.length > 0 && !sb.toAnnotatedString().text.endsWith('\n')) sb.append('\n')
                        node.childNodes().forEach { walk(it) }
                        if (sb.length > 0 && !sb.toAnnotatedString().text.endsWith('\n')) sb.append('\n')
                    }
                    else -> node.childNodes().forEach { walk(it) }
                }
            }
        }
    }
    doc.body().childNodes().forEach { walk(it) }
    flush()
    return out
}

private fun inline(el: Element, b: AnnotatedString.Builder, linkColor: Color) {
    for (n in el.childNodes()) when (n) {
        is TextNode -> b.append(n.text().replace('\u00A0', ' '))
        is Element -> when (n.tagName().lowercase()) {
            "br" -> b.append('\n')
            "a" -> b.withLink(LinkAnnotation.Url(n.absUrl("href"), TextLinkStyles(SpanStyle(color = linkColor)))) { append(n.text()) }
            else -> inline(n, b, linkColor)
        }
    }
}


private fun parseColor(s: String): Color? {
    val v = s.trim().lowercase()
    val named = mapOf("red" to 0xFFE53935, "blue" to 0xFF1E88E5, "green" to 0xFF43A047, "orange" to 0xFFFB8C00, "purple" to 0xFF8E24AA, "gray" to 0xFF757575, "grey" to 0xFF757575, "darkred" to 0xFFB71C1C, "black" to null, "white" to null)
    if (v in named) return named[v]?.let { Color(it) }
    val hex = v.removePrefix("#")
    if (hex.length == 6 && hex.all { it.isLetterOrDigit() }) {
        val c = hex.toLongOrNull(16) ?: return null
        if (c == 0L || c == 0xFFFFFFL) return null // 黑白字在深色/浅色主题下会看不见，跟随主题色
        return Color(0xFF000000 or c)
    }
    return null
}

@Composable
fun HtmlContent(
    html: String,
    onImageClick: (String) -> Unit,
    onLockedClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    compactImages: Boolean = false,
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val blocks = remember(html, linkColor) { runCatching { parseHtml(decodeEntitiesFully(html), linkColor) }.getOrElse { listOf(Block.Text(AnnotatedString(stripHtml(html)))) } }
    Column(modifier) {
        for (b in blocks) when (b) {
            is Block.Text -> SelectionContainer { Text(b.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 2.dp)) }
            is Block.Image -> if (b.smiley) {
                AsyncImage(model = b.url, contentDescription = null, modifier = Modifier.padding(2.dp).width(if (compactImages) 20.dp else 28.dp))
            } else {
                AsyncImage(
                    model = b.url,
                    contentDescription = "图片",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .heightIn(min = 40.dp, max = if (compactImages) 96.dp else 1600.dp)
                        .clip(RoundedCornerShape(6.dp)).clickable { onImageClick(b.url) },
                )
            }
            // 服务端 `<div class="locked">` 只有一种含义：回复后可见。
            // （实测：悬赏最佳答案、付费答案都不在 locked 里，各有自己的标记）
            // 所以用一行紧凑提示即可，不必占一整块卡片。
            is Block.Locked -> Row(
                Modifier.fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = onLockedClick != null) { onLockedClick?.invoke() }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Lock, null,
                    Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "此处内容回复后可见",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
            is Block.Quote -> QuoteCard(b)
        }
    }
}

/**
 * 引用卡片。
 *
 * 目标是「一眼能看出这是引用而不是本人发言」，所以做了三重区分：
 * 左侧竖条（引用标志）、内缩的底色块、作者行小一号且淡化。
 * 单纯给个淡底色不够——长回复里引用和正文混排，用户根本分不清。
 */
@Composable
private fun QuoteCard(q: Block.Quote) {
    val extra = net.ycoo.forum.ui.theme.LocalYcooExtra.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(extra.quoteBg),
    ) {
        // 左侧竖条：引用块最直观的识别标志
        Box(
            Modifier.width(3.dp).fillMaxHeight().background(extra.quoteBar),
        )
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (q.header.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        Modifier.size(12.dp),
                        tint = extra.quoteBar,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        q.header,
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.quoteHeader,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
            Text(
                q.text,
                style = MaterialTheme.typography.bodySmall,
                color = extra.quoteText,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
