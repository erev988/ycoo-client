package net.ycoo.forum.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** 一条镜像线路。全部指向同一后端（会话共享）。 */
data class MirrorLine(val name: String, val url: String) {
    val host: String get() = url.removePrefix("https://").removePrefix("http://").trimEnd('/')
    val isCurrent: Boolean get() = Api.BASE.trimEnd('/') == url.trimEnd('/')
}

/**
 * 线路清单，与发布页 https://pr.srcmom.com/ 保持一致。
 * 站点若新增线路，只需在这里追加。
 */
object Mirrors {
    val all = listOf(
        MirrorLine("主域名", "https://src.top"),
        MirrorLine("备用①", "https://ycoo.net"),
        MirrorLine("备用②", "https://pc.sysbbs.com"),
        MirrorLine("备用③", "https://m.sysbbs.com"),
        MirrorLine("备用④", "https://www.ycoo.net"),
        MirrorLine("备用⑤", "https://srcbbs.com"),
        MirrorLine("备用⑥", "https://ycoo-tool.com"),
    )

    private val probeClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /** 探测一条线路能否正常返回接口 JSON，返回耗时毫秒；不可用返回 null。 */
    suspend fun probe(url: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${url.trimEnd('/')}/api/mobile/index.php?version=4&module=forumindex")
                .header("User-Agent", Api.UA)
                .build()
            val t0 = System.currentTimeMillis()
            probeClient.newCall(req).execute().use { resp ->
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
