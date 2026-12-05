package net.ycoo.forum.data

import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** HTML 转纯文本（用于极少数解析失败时的兜底展示）。 */
fun stripHtml(html: String): String = runCatching {
    var prev = html
    var cur = Jsoup.parse(prev).text()
    var i = 0
    while (cur != prev && i < 4) { prev = cur; cur = Jsoup.parse(prev).text(); i++ }
    cur
}.getOrDefault("")

/** HTML 实体解码 + 去标签。 */
fun htmlToText(html: String): String = stripHtml(html).trim()

private val HHmm = SimpleDateFormat("HH:mm", Locale.getDefault())
private val MMdd = SimpleDateFormat("MM-dd", Locale.getDefault())
private val yyyyMMdd = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

/**
 * 论坛接口的时间不统一（API.md §1.3），统一用 Unix 秒自己格式化。
 * 规则：1 分钟内“刚刚”，1 小时内“N 分钟前”，今天“HH:mm”，昨天“昨天 HH:mm”，
 * 今年“MM-dd”，更早“yyyy-MM-dd”。
 */
fun formatTime(seconds: Long): String {
    if (seconds <= 0L) return ""
    val now = System.currentTimeMillis()
    val t = seconds * 1000L
    val diff = now - t
    if (diff in 0..59_000L) return "刚刚"
    if (diff in 0..3_599_000L) return "${diff / 60_000L} 分钟前"

    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val date = Date(t)
    return when {
        t >= today -> HHmm.format(date)
        t >= today - 86_400_000L -> "昨天 " + HHmm.format(date)
        t >= today - 6 * 86_400_000L -> "${(today - t) / 86_400_000L + 1} 天前"
        Calendar.getInstance().get(Calendar.YEAR) == Calendar.getInstance().apply { time = date }.get(Calendar.YEAR) -> MMdd.format(date)
        else -> yyyyMMdd.format(date)
    }
}

/** 把相对时间文本（如“昨天 15:35”“4 天前”）解析成 Unix 秒；解析不了返回 0。 */
fun parseRelativeToEpoch(text: String): Long {
    val s = text.replace("\u00A0", " ").trim()
    val now = System.currentTimeMillis()
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis / 1000
    Regex("^(\\d+)\\s*秒前").find(s)?.let { return now / 1000 - it.groupValues[1].toLong() }
    Regex("^(\\d+)\\s*分钟前").find(s)?.let { return now / 1000 - it.groupValues[1].toLong() * 60 }
    Regex("^(\\d+)\\s*小时前").find(s)?.let { return now / 1000 - it.groupValues[1].toLong() * 3600 }
    Regex("^(\\d+)\\s*天前").find(s)?.let { return now / 1000 - it.groupValues[1].toLong() * 86400 }
    if (s.startsWith("昨天")) {
        val hm = Regex("(\\d{1,2}):(\\d{2})").find(s)
        return if (hm != null) today - 86400 + hm.groupValues[1].toLong() * 3600 + hm.groupValues[2].toLong() * 60
        else today - 86400
    }
    val full = Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:\\s+(\\d{1,2}):(\\d{2}))?").find(s)
    if (full != null) {
        val c = Calendar.getInstance().apply {
            set(full.groupValues[1].toInt(), full.groupValues[2].toInt() - 1, full.groupValues[3].toInt())
            full.groupValues[4].toIntOrNull()?.let { set(Calendar.HOUR_OF_DAY, it) }
            full.groupValues[5].toIntOrNull()?.let { set(Calendar.MINUTE, it) }
            set(Calendar.SECOND, 0)
        }
        return c.timeInMillis / 1000
    }
    val md = Regex("^(\\d{1,2})-(\\d{1,2})(?:\\s+(\\d{1,2}):(\\d{2}))?").find(s)
    if (md != null) {
        val c = Calendar.getInstance().apply {
            set(Calendar.MONTH, md.groupValues[1].toInt() - 1)
            set(Calendar.DAY_OF_MONTH, md.groupValues[2].toInt())
            md.groupValues[3].toIntOrNull()?.let { set(Calendar.HOUR_OF_DAY, it) }
            md.groupValues[4].toIntOrNull()?.let { set(Calendar.MINUTE, it) }
            set(Calendar.SECOND, 0)
        }
        return c.timeInMillis / 1000
    }
    return 0L
}

/** 把 “2.4万 / 1.2k / 123” 这类计数文本转成整数。 */
fun parseCount(text: String): Long {
    val s = text.trim().replace(",", "")
    val m = Regex("^([0-9]+(?:\\.[0-9]+)?)([万wWkK]?)$").find(s) ?: return 0L
    var v = m.groupValues[1].toDoubleOrNull() ?: return 0L
    when (m.groupValues[2].lowercase()) {
        "万", "w" -> v *= 10_000
        "k" -> v *= 1_000
    }
    return v.toLong()
}

/** 宽松数字转换：非数字（空串/中文/异常值）一律给默认值。 */
fun String.toIntSafe(def: Int = 0): Int = toIntOrNull() ?: def

fun String.toLongSafe(def: Long = 0): Long = toLongOrNull() ?: def
