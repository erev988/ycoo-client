package net.ycoo.forum.ui

import net.ycoo.forum.data.formatTime
import net.ycoo.forum.data.toLongSafe
import java.util.Locale

/** 时间：优先用 Unix 秒格式化，没有就用接口给的文本兜底 */
fun relTime(sec: Long, fallback: String = ""): String =
    if (sec > 0) formatTime(sec) else decodeHtmlEntities(fallback)

/** 计数：1.2万 / 1234 之类 */
fun countText(n: String): String {
    val v = n.toLongOrNull() ?: return n
    return if (v >= 10000) String.format(Locale.CHINA, "%.1f万", v / 10000.0) else v.toString()
}

fun String.toLongOrZero(): Long = this.toLongSafe(0L)
