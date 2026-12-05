package net.ycoo.forum.core.model

/** 一次更新检查的结果。 */
data class UpdateInfo(
    /** 如 `v0.36.0` */
    val tag: String,
    /** 去掉前缀 v 的版本号，如 `0.36.0` */
    val version: String,
    /** Release 标题 */
    val title: String,
    /** Release 说明（Markdown 原文） */
    val notes: String,
    /** Release 页面地址 */
    val pageUrl: String,
    /** 若有 APK 资产，给直链；否则为 null */
    val apkUrl: String?,
)

/**
 * 比较版本号：latest 是否比 current 新。
 * 容忍 `v` 前缀与非数字后缀，按数字段逐段比较（1.10 > 1.9）。
 */
fun isNewerVersion(latest: String, current: String): Boolean {
    val a = parseVersion(latest)
    val b = parseVersion(current)
    val n = maxOf(a.size, b.size)
    for (i in 0 until n) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

private fun parseVersion(v: String): List<Int> =
    v.trim().removePrefix("v").removePrefix("V")
        .split('.', '-', '+', '_', ' ')
        .map { seg -> seg.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
