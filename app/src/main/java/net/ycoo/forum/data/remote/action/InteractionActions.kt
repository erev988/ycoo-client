package net.ycoo.forum.data.remote.action

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.html.SpacecpResult
import net.ycoo.forum.data.remote.html.SpacecpScraper
import net.ycoo.forum.domain.identity.SessionGate
import net.ycoo.forum.domain.interaction.ActionResult

/**
 * 互动动作适配（点赞 / 收藏 / 关注 / 加好友 / 拉黑）。
 * 全部把服务端回应翻译成 [ActionResult]，不再让 UI 匹配中文字符串。
 */
class InteractionActions(
    private val client: DiscuzClient,
    private val session: SessionGate,
) {

    suspend fun like(tid: Tid): ActionResult = try {
        client.mobile(
            module = "recommend",
            params = mapOf("tid" to tid.value, "hash" to session.ensureFormHash()),
            okMessages = setOf("recommend_succeed", "recommend_success"),
        )
        ActionResult.Done("已点赞")
    } catch (e: AppError) {
        // 已经点过赞不算失败
        val msg = e.message.orEmpty()
        if (msg.contains("已经") || msg.contains("重复") || msg.contains("评价过")) {
            ActionResult.AlreadyDone("已点过赞")
        } else throw e
    }

    suspend fun favorite(tid: Tid): ActionResult {
        val fh = session.ensureFormHash()
        return try {
            client.mobile(
                module = "favthread",
                params = mapOf("id" to tid.value, "favoritesubmit" to "yes", "formhash" to fh),
                post = mapOf("formhash" to fh),
                okMessages = setOf("favorite_do_success"),
            )
            ActionResult.Done("已收藏")
        } catch (e: AppError) {
            val msg = e.message.orEmpty()
            if (msg.contains("已经") || msg.contains("收藏过")) ActionResult.AlreadyDone("已收藏")
            else throw e
        }
    }

    suspend fun unfavorite(favId: String) {
        val text = client.postForm(
            "home.php?mod=spacecp&ac=favorite&op=delete&favid=$favId&type=all&inajax=1",
            mapOf("formhash" to session.ensureFormHash(), "deletesubmit" to "true"),
        )
        if (!text.contains("操作成功")) throw AppError.Protocol("取消收藏失败")
    }

    /** 关注/取消：资料页里有 ac=follow&op=add/del 的真实链接，原样请求即可。 */
    suspend fun follow(uid: Uid): ActionResult {
        val prof = client.getText("home.php?mod=space&uid=${uid.value}&do=profile&mobile=2")
        val link = Regex("href=\"([^\"]*ac=follow[^\"]*)\"", RegexOption.IGNORE_CASE)
            .find(prof)?.groupValues?.get(1)?.replace("&amp;", "&")
            ?: return ActionResult.NotAvailable("该用户暂不支持关注")
        val isAdd = link.contains("op=add")
        val res = runCatching { client.getText(link) }.getOrNull().orEmpty()
        return when {
            res.contains("Access Denied") -> ActionResult.NotAvailable("没有权限")
            else -> ActionResult.Done(if (isAdd) "已收听" else "已取消收听")
        }
    }

    suspend fun addFriend(uid: Uid): ActionResult = spacecp("friend", uid, "request")

    suspend fun block(uid: Uid): ActionResult = spacecp("blacklist", uid, "add")

    private suspend fun spacecp(ac: String, uid: Uid, op: String): ActionResult {
        val html = client.postForm(
            "home.php?mod=spacecp&ac=$ac&op=$op&uid=${uid.value}&inajax=1&mobile=2",
            mapOf("formhash" to session.ensureFormHash(), "uid" to uid.value),
        )
        return when (val r = SpacecpScraper.parse(html, op)) {
            is SpacecpResult.Success -> ActionResult.Done(r.text)
            is SpacecpResult.Message -> ActionResult.AlreadyDone(r.text)
            is SpacecpResult.Denied -> ActionResult.NotAvailable(r.text)
            SpacecpResult.Noop -> ActionResult.Done("已提交")
        }
    }
}