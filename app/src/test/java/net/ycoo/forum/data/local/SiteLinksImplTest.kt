package net.ycoo.forum.data.local

import net.ycoo.forum.data.Api
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 站点链接端口：验证换线路后所有网页/分享地址都跟随 BASE，且路径拼装正确。
 * 只读 Api.BASE（有默认值），不需要初始化网络。
 */
class SiteLinksImplTest {

    @Test
    fun all_links_follow_current_base() {
        val links = SiteLinksImpl()
        val base = Api.BASE.trimEnd('/') + "/"
        assertEquals(base + "forum.php?mod=forumdisplay&fid=36&mobile=2", links.forumWeb("36"))
        assertEquals(base + "forum-36-1.html", links.forumExternal("36"))
        assertEquals(base + "forum.php?mod=viewthread&tid=99&mobile=2", links.threadWeb("99"))
        assertEquals(base + "thread-99-1-1.html", links.threadShare("99"))
        assertTrue(links.loginWeb().contains("member.php?mod=logging"))
        assertTrue(links.registerWeb().contains("member.php?mod=register"))
        assertTrue(links.rechargeWeb().contains("ac=plugin"))
    }
}