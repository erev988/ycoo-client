package net.ycoo.forum.data.local

import android.content.Context
import net.ycoo.forum.core.model.DownloadItem
import net.ycoo.forum.domain.library.DownloadRepository
import org.json.JSONArray
import org.json.JSONObject

/** 下载记录（SharedPreferences，最多 500 条，按 uri 去重置顶）。 */
class PrefsDownloadRepository(context: Context) : DownloadRepository {
    private val prefs = context.applicationContext.getSharedPreferences("downloads", Context.MODE_PRIVATE)

    override fun list(): List<DownloadItem> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val uri = o.optString("uri"); if (uri.isBlank()) return@mapNotNull null
                DownloadItem(o.optString("name"), uri, o.optLong("size"), o.optLong("time"), o.optString("kind"))
            }
        }.getOrDefault(emptyList())
    }

    override fun add(item: DownloadItem) {
        if (item.uri.isBlank()) return
        persist((listOf(item) + list().filter { it.uri != item.uri }).take(500))
    }

    override fun remove(uri: String) = persist(list().filter { it.uri != uri })

    override fun clear() { prefs.edit().remove("items").apply() }

    private fun persist(items: List<DownloadItem>) {
        val arr = JSONArray()
        for (it in items) arr.put(JSONObject().apply {
            put("name", it.name); put("uri", it.uri); put("size", it.size); put("time", it.time); put("kind", it.kind)
        })
        prefs.edit().putString("items", arr.toString()).apply()
    }
}