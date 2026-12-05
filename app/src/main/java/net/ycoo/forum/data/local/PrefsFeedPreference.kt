package net.ycoo.forum.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.ycoo.forum.core.model.FeedSource
import net.ycoo.forum.domain.discovery.FeedPreference
import org.json.JSONArray
import org.json.JSONObject

/** 首页信息源偏好（SharedPreferences，存 fid + 版块名，名字用于卡片上显示版块）。 */
class PrefsFeedPreference(context: Context) : FeedPreference {
    private val prefs = context.applicationContext.getSharedPreferences("feed", Context.MODE_PRIVATE)
    private val _selected = MutableStateFlow(readFromDisk())
    override val selected: StateFlow<List<FeedSource>> = _selected.asStateFlow()

    override fun setSelected(sources: List<FeedSource>) {
        val arr = JSONArray()
        for (s in sources) arr.put(JSONObject().apply { put("fid", s.fid); put("name", s.name) })
        prefs.edit().putString("sources", arr.toString()).apply()
        _selected.value = sources
    }

    private fun readFromDisk(): List<FeedSource> {
        val raw = prefs.getString("sources", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val fid = o.optString("fid"); if (fid.isBlank()) return@mapNotNull null
                FeedSource(fid, o.optString("name"))
            }
        }.getOrDefault(emptyList())
    }
}