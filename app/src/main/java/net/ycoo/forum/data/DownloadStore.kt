package net.ycoo.forum.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 已保存/下载的文件清单（本机记录）。
 * 文件本身保存在系统「下载/源论坛」目录，这里只记录名称、可打开的 uri、大小与时间。
 */
object DownloadStore {
    data class Item(val name: String, val uri: String, val size: Long, val time: Long, val kind: String)

    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs == null) prefs = ctx.applicationContext.getSharedPreferences("downloads", Context.MODE_PRIVATE)
    }

    fun list(): List<Item> {
        val raw = prefs?.getString("items", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val uri = o.optString("uri"); if (uri.isBlank()) return@mapNotNull null
                Item(o.optString("name"), uri, o.optLong("size"), o.optLong("time"), o.optString("kind"))
            }
        }.getOrDefault(emptyList())
    }

    fun add(name: String, uri: String, size: Long, kind: String = "file") {
        if (uri.isBlank()) return
        val cur = list().filter { it.uri != uri }
        val merged = (listOf(Item(name, uri, size, System.currentTimeMillis(), kind)) + cur).take(500)
        val arr = JSONArray()
        for (it in merged) arr.put(JSONObject().apply {
            put("name", it.name); put("uri", it.uri); put("size", it.size); put("time", it.time); put("kind", it.kind)
        })
        prefs?.edit()?.putString("items", arr.toString())?.apply()
    }

    fun remove(uri: String) {
        val arr = JSONArray()
        for (it in list().filter { it.uri != uri }) arr.put(JSONObject().apply {
            put("name", it.name); put("uri", it.uri); put("size", it.size); put("time", it.time); put("kind", it.kind)
        })
        prefs?.edit()?.putString("items", arr.toString())?.apply()
    }

    fun clear() { prefs?.edit()?.remove("items")?.apply() }
}
