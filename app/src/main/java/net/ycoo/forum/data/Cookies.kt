package net.ycoo.forum.data

import android.content.Context
import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject

/**
 * 持久化 CookieJar，同时把 ycoo.net 的 Cookie 同步给 WebView。
 * 登录凭证是 YPSa_2132_auth + YPSa_2132_saltkey，必须一起保存（API.md §2.11 实测）。
 */
class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs = context.getSharedPreferences("cookies", Context.MODE_PRIVATE)
    private val lock = Any()
    private val store = LinkedHashMap<String, Cookie>()

    init {
        val raw = prefs.getString("all", null)
        if (raw != null) runCatching {
            val arr = JSONArray(raw)
            val now = System.currentTimeMillis()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val c = Cookie.Builder()
                    .name(o.getString("n")).value(o.getString("v"))
                    .domain(o.getString("d")).path(o.getString("p"))
                    .expiresAt(o.getLong("e"))
                    .apply { if (o.optBoolean("s")) secure() }
                    .apply { if (o.optBoolean("h")) httpOnly() }
                    .build()
                if (c.expiresAt > now) store[key(c)] = c
            }
        }
    }

    private fun key(c: Cookie) = "${c.domain}|${c.path}|${c.name}"

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            for (c in cookies) {
                if (c.expiresAt <= now) store.remove(key(c)) else store[key(c)] = c
            }
            persist()
        }
        syncToWebView(cookies)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            store.values.removeAll { it.expiresAt <= now }
            // 镜像线路共用同一后端会话：对这些域名一律下发同一批 Cookie，切线路不掉登录
            val host = url.host.lowercase()
            if (host in MIRROR_HOSTS) return store.values.toList()
            return store.values.filter { it.matches(url) }
        }
    }

    companion object {
        /** 发布页 https://pr.srcmom.com/ 列出的全部镜像域名（同一后端）。 */
        val MIRROR_HOSTS = setOf(
            "ycoo.net", "www.ycoo.net", "src.top", "pc.sysbbs.com",
            "m.sysbbs.com", "srcbbs.com", "ycoo-tool.com",
        )
    }

    private fun persist() {
        val arr = JSONArray()
        for (c in store.values) {
            if (!c.persistent) continue
            arr.put(JSONObject().apply {
                put("n", c.name); put("v", c.value); put("d", c.domain); put("p", c.path)
                put("e", c.expiresAt); put("s", c.secure); put("h", c.httpOnly)
            })
        }
        // 会话 Cookie（sid 等）也保存一天，避免进程重启后丢失
        for (c in store.values) {
            if (c.persistent) continue
            arr.put(JSONObject().apply {
                put("n", c.name); put("v", c.value); put("d", c.domain); put("p", c.path)
                put("e", System.currentTimeMillis() + 86_400_000L); put("s", c.secure); put("h", c.httpOnly)
            })
        }
        prefs.edit().putString("all", arr.toString()).apply()
    }

    fun clear() {
        synchronized(lock) { store.clear(); prefs.edit().remove("all").apply() }
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    /** 把 OkHttp 的 Cookie 写进 WebView，让 App 内打开的网页也是登录状态。 */
    private fun syncToWebView(cookies: List<Cookie>) {
        runCatching {
            val cm = CookieManager.getInstance()
            for (c in cookies) cm.setCookie(Api.BASE, c.toString())
            cm.flush()
        }
    }

    fun syncAllToWebView() = syncToWebView(synchronized(lock) { store.values.toList() })

    /** WebView 登录后，把它的 Cookie 读回 OkHttp。 */
    fun importFromWebView() {
        val header = runCatching { CookieManager.getInstance().getCookie(Api.BASE) }.getOrNull() ?: return
        val url = Api.BASE.toHttpUrl()
        val list = header.split(";").mapNotNull { part ->
            val kv = part.trim()
            if (kv.isEmpty() || !kv.contains('=')) null
            else Cookie.parse(url, "$kv; Path=/; Max-Age=2592000")
        }
        synchronized(lock) {
            for (c in list) store[key(c)] = c
            persist()
        }
    }

    fun hasAuth(): Boolean = synchronized(lock) { store.values.any { it.name.endsWith("_auth") && it.value.isNotEmpty() } }
}
