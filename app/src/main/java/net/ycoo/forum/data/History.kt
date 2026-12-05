package net.ycoo.forum.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 浏览历史。记录打开过的帖子（tid/标题/时间），最近的在最前，最多保留 300 条。 */
object History {
    data class Item(val tid: String, val title: String, val time: Long)

    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs == null) prefs = ctx.applicationContext.getSharedPreferences("history", Context.MODE_PRIVATE)
    }

    fun list(): List<Item> {
        val raw = prefs?.getString("items", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val tid = o.optString("tid"); if (tid.isBlank()) return@mapNotNull null
                Item(tid, o.optString("title"), o.optLong("time"))
            }
        }.getOrDefault(emptyList())
    }

    /** 记录一次浏览：同一 tid 去重并置顶。 */
    fun record(tid: String, title: String) {
        if (tid.isBlank()) return
        val cur = list().filter { it.tid != tid }
        val merged = (listOf(Item(tid, title.trim(), System.currentTimeMillis())) + cur).take(300)
        val arr = JSONArray()
        for (it in merged) arr.put(JSONObject().apply { put("tid", it.tid); put("title", it.title); put("time", it.time) })
        prefs?.edit()?.putString("items", arr.toString())?.apply()
    }

    fun remove(tid: String) {
        val arr = JSONArray()
        for (it in list().filter { it.tid != tid }) arr.put(JSONObject().apply { put("tid", it.tid); put("title", it.title); put("time", it.time) })
        prefs?.edit()?.putString("items", arr.toString())?.apply()
    }

    fun clear() { prefs?.edit()?.remove("items")?.apply() }
}
