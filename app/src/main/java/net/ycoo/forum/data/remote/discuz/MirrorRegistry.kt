package net.ycoo.forum.data.remote.discuz

/**
 * 线路清单的唯一真相（Single Source of Truth）。
 *
 * 原先 `Mirrors.all` 与 `Cookies.MIRROR_HOSTS` 各维护一份域名，
 * 加一条线路要改两处、漏一处就静默丢登录态。现在都从这里派生。
 * 全部线路指向同一后端，会话（Cookie）跨域共享。
 */
object MirrorRegistry {

    data class Line(val name: String, val url: String) {
        val host: String get() = url.removePrefix("https://").removePrefix("http://").trimEnd('/')
    }

    val lines: List<Line> = listOf(
        Line("主域名", "https://src.top"),
        Line("备用①", "https://ycoo.net"),
        Line("备用②", "https://pc.sysbbs.com"),
        Line("备用③", "https://m.sysbbs.com"),
        Line("备用④", "https://www.ycoo.net"),
        Line("备用⑤", "https://srcbbs.com"),
        Line("备用⑥", "https://ycoo-tool.com"),
    )

    /** 需要共享 Cookie 的全部域名（由线路清单派生，不再手抄）。 */
    val cookieHosts: Set<String> = lines.map { it.host.lowercase() }.toSet()

    fun isMirrorHost(host: String): Boolean = host.lowercase() in cookieHosts
}