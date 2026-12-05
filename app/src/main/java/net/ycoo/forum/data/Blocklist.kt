package net.ycoo.forum.data

import android.content.Context

/** 帖子/回复关键词屏蔽。命中的帖子或回复在列表中隐藏。 */
object Blocklist {
    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs == null) prefs = ctx.applicationContext.getSharedPreferences("blocklist", Context.MODE_PRIVATE)
    }

    fun keywords(): List<String> =
        (prefs?.getStringSet("kw", emptySet()) ?: emptySet()).map { it.trim() }.filter { it.isNotEmpty() }.sorted()

    fun add(kw: String) {
        val k = kw.trim()
        if (k.isEmpty()) return
        val set = (prefs?.getStringSet("kw", emptySet()) ?: emptySet()).toMutableSet()
        set.add(k)
        prefs?.edit()?.putStringSet("kw", set)?.apply()
    }

    fun remove(kw: String) {
        val set = (prefs?.getStringSet("kw", emptySet()) ?: emptySet()).toMutableSet()
        set.remove(kw)
        prefs?.edit()?.putStringSet("kw", set)?.apply()
    }

    fun clear() { prefs?.edit()?.remove("kw")?.apply() }

    /** 文本是否命中任一屏蔽词（不区分大小写）。 */
    fun blocked(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val kws = prefs?.getStringSet("kw", emptySet()) ?: return false
        if (kws.isEmpty()) return false
        val t = text.lowercase()
        return kws.any { it.isNotBlank() && t.contains(it.trim().lowercase()) }
    }
}
