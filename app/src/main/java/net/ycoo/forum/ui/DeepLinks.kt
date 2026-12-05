package net.ycoo.forum.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.UriHandler
import androidx.navigation.NavController

/**
 * 把站内链接转成 App 页面：帖子、版块、用户空间。
 * 返回 null 表示不认识，交给 WebView 或外部浏览器。
 */
fun routeFor(url: String): String? {
    val u = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = u.host ?: "ycoo.net"
    if (!host.endsWith("ycoo.net")) return null
    val path = u.path ?: ""
    Regex("thread-(\\d+)-").find(path)?.let { return Routes.thread(it.groupValues[1]) }
    Regex("forum-(\\d+)-").find(path)?.let { return Routes.forum(it.groupValues[1]) }
    Regex("space-uid-(\\d+)").find(path)?.let { return Routes.user(it.groupValues[1]) }
    val mod = u.getQueryParameter("mod")
    if (path.endsWith("forum.php")) {
        when (mod) {
            "viewthread" -> u.getQueryParameter("tid")?.let { return Routes.thread(it) }
            "forumdisplay" -> u.getQueryParameter("fid")?.let { return Routes.forum(it) }
            "redirect" -> u.getQueryParameter("ptid")?.let { return Routes.thread(it) }
        }
    }
    if (path.endsWith("home.php") && mod == "space") u.getQueryParameter("uid")?.let { return Routes.user(it) }
    return null
}

/** 正文里点链接：站内跳 App 页面，其他站内页用 WebView，站外用系统浏览器 */
class AppUriHandler(private val nav: NavController, private val context: android.content.Context) : UriHandler {
    override fun openUri(uri: String) {
        val r = routeFor(uri)
        when {
            r != null -> nav.navigate(r)
            Uri.parse(uri).host?.endsWith("ycoo.net") == true -> nav.navigate(Routes.web(uri))
            else -> openExternal(context, uri)
        }
    }
}

fun openExternal(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
