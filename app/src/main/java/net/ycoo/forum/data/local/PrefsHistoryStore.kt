package net.ycoo.forum.data.local

import android.content.Context
import net.ycoo.forum.core.model.HistoryItem
import net.ycoo.forum.domain.library.HistoryStore
import org.json.JSONArray
import org.json.JSONObject

/** 浏览历史（SharedPreferences，最多 300 条，按 tid 去重置顶）。 */
class PrefsHistoryStore(context: Context) : HistoryStore {
    private val prefs = context.applicationContext.getSharedPreferences("history", Context.MODE_PRIVATE)

    override fun list(): List<HistoryItem> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val tid = o.optString("tid"); if (tid.isBlank()) return@mapNotNull null
                HistoryItem(tid, o.optString("title"), o.optLong("time"))
            }
        }.getOrDefault(emptyList())
    }

    override fun record(tid: String, title: String) {
        if (tid.isBlank()) return
        val merged = (listOf(HistoryItem(tid, title.trim(), System.currentTimeMillis())) + list().filter { it.tid != tid }).take(300)
        persist(merged)
    }

    override fun remove(tid: String) = persist(list().filter { it.tid != tid })

    override fun clear() { prefs.edit().remove("items").apply() }

    private fun persist(items: List<HistoryItem>) {
        val arr = JSONArray()
        for (it in items) arr.put(JSONObject().apply { put("tid", it.tid); put("title", it.title); put("time", it.time) })
        prefs.edit().putString("items", arr.toString()).apply()
    }
}