package net.ycoo.forum.data.local

import android.content.Context
import net.ycoo.forum.domain.library.BlocklistRepository

/** 屏蔽词存储 + 判定（SharedPreferences 存关键词，不区分大小写匹配）。 */
class PrefsBlocklistRepository(context: Context) : BlocklistRepository {
    private val prefs = context.applicationContext.getSharedPreferences("blocklist", Context.MODE_PRIVATE)

    override fun keywords(): List<String> =
        (prefs.getStringSet("kw", emptySet()) ?: emptySet())
            .map { it.trim() }.filter { it.isNotEmpty() }.sorted()

    override fun add(keyword: String) {
        val k = keyword.trim()
        if (k.isEmpty()) return
        val set = (prefs.getStringSet("kw", emptySet()) ?: emptySet()).toMutableSet().apply { add(k) }
        prefs.edit().putStringSet("kw", set).apply()
    }

    override fun remove(keyword: String) {
        val set = (prefs.getStringSet("kw", emptySet()) ?: emptySet()).toMutableSet().apply { remove(keyword) }
        prefs.edit().putStringSet("kw", set).apply()
    }

    override fun clear() { prefs.edit().remove("kw").apply() }

    override fun blocks(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val kws = prefs.getStringSet("kw", emptySet()) ?: return false
        if (kws.isEmpty()) return false
        val t = text.lowercase()
        return kws.any { it.isNotBlank() && t.contains(it.trim().lowercase()) }
    }
}