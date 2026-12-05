package net.ycoo.forum.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import net.ycoo.forum.data.remote.discuz.MirrorRegistry
import okhttp3.Request

/** 一条镜像线路。全部指向同一后端（会话共享）。 */
data class MirrorLine(val name: String, val url: String) {
    val host: String get() = url.removePrefix("https://").removePrefix("http://").trimEnd('/')
    val isCurrent: Boolean get() = Api.BASE.trimEnd('/') == url.trimEnd('/')
}

/**
 * 线路清单。**唯一真相在 [MirrorRegistry]**（含 Cookie 共享域名），
 * 这里只保留给旧 UI（线路切换面板）使用的视图，避免两份域名各改一遍。
 */
object Mirrors {
    val all: List<MirrorLine> = MirrorRegistry.lines.map { MirrorLine(it.name, it.url) }

    /** 探测一条线路能否正常返回接口 JSON，返回耗时毫秒；不可用返回 null。 */
    suspend fun probe(url: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${url.trimEnd('/')}/api/mobile/index.php?version=4&module=forumindex")
                .header("User-Agent", Api.UA)
                .build()
            val t0 = System.currentTimeMillis()
            Api.probeClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val dt = System.currentTimeMillis() - t0
                if (resp.isSuccessful && body.trimStart().startsWith("{")) dt else null
            }
        }.getOrNull()
    }

    suspend fun probeAll(): Map<String, Long?> = coroutineScope {
        all.map { line -> async { line.url to probe(line.url) } }.awaitAll().toMap()
    }
}