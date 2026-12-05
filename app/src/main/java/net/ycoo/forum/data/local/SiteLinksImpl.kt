package net.ycoo.forum.data.local

import net.ycoo.forum.data.Api
import net.ycoo.forum.domain.identity.SiteLinks

/** 基于当前线路（Api.BASE）生成站点链接。 */
class SiteLinksImpl : SiteLinks {
    private val base get() = Api.BASE.trimEnd('/') + "/"
    override fun forumWeb(fid: String) = base + "forum.php?mod=forumdisplay&fid=$fid&mobile=2"
    override fun forumExternal(fid: String) = base + "forum-$fid-1.html"
    override fun threadWeb(tid: String) = base + "forum.php?mod=viewthread&tid=$tid&mobile=2"
    override fun threadShare(tid: String) = base + "thread-$tid-1-1.html"
    override fun loginWeb() = base + "member.php?mod=logging&action=login&mobile=2"
    override fun registerWeb() = base + "member.php?mod=register&mobile=2"
    override fun rechargeWeb() = base + "home.php?mod=spacecp&ac=plugin&op=credit&id=boan_buycredit:buycredit&mobile=2"
}