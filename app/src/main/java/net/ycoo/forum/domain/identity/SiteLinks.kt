package net.ycoo.forum.domain.identity

/**
 * 站点链接端口：把「拼网页地址」从 UI 里拿出来。
 * 换线路、改路径只改一处；UI 不再直接摸 BASE。
 */
interface SiteLinks {
    fun forumWeb(fid: String): String
    fun forumExternal(fid: String): String
    fun threadWeb(tid: String): String
    fun threadShare(tid: String): String
    fun loginWeb(): String
    fun registerWeb(): String
    fun rechargeWeb(): String
}