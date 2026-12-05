package net.ycoo.forum.data.remote.action

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UploadResultView
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.domain.identity.SessionGate

/**
 * 发帖 / 回复 / 上传（swfupload）。
 * 上传凭证走「页面抓取 → 正则取 uid+hash」，凭证按 fid 缓存，避免跨版块串用。
 */
class ComposeActions(
    private val client: DiscuzClient,
    private val session: SessionGate,
) {
    private val authCache = HashMap<String, Pair<String, String>>()

    suspend fun reply(tid: String, message: String, replyPid: String?, attachIds: List<String>): Pid {
        val form = linkedMapOf("formhash" to session.ensureFormHash(), "message" to message)
        if (replyPid != null) form["reppid"] = replyPid
        attachIds.forEach { form["attachnew[$it][description]"] = "" }
        val env = client.mobile(
            module = "sendreply",
            params = mapOf("tid" to tid, "replysubmit" to "yes"),
            post = form,
        )
        return Pid(env.str("pid").orEmpty())
    }

    suspend fun newThread(fid: String, subject: String, message: String, typeId: String?, attachIds: List<String>): Tid {
        val form = linkedMapOf(
            "formhash" to session.ensureFormHash(),
            "subject" to subject,
            "message" to message,
            "allownoticeauthor" to "1",
        )
        if (typeId != null) form["typeid"] = typeId
        attachIds.forEach { form["attachnew[$it][description]"] = "" }
        val env = client.mobile(
            module = "newthread",
            params = mapOf("fid" to fid, "topicsubmit" to "yes"),
            post = form,
        )
        return Tid(env.str("tid") ?: throw AppError.Protocol("发帖失败"))
    }

    /**
     * 上传图片。凭证失效（空响应）时强制重取一次。
     * 缓存按 fid 分键——原实现是不分 fid 的全局缓存，多版块会串凭证。
     */
    suspend fun uploadImage(fid: String, fileName: String, mime: String, bytes: ByteArray): UploadResultView {
        var lastError: AppError? = null
        for (attempt in 0..1) {
            val (uid, hash) = uploadAuth(fid, force = attempt > 0)
            val text = client.postMultipart(
                url = "misc.php?mod=swfupload&action=swfupload&operation=upload&fid=$fid&inajax=1&simple=2",
                fields = mapOf("uid" to uid, "hash" to hash),
                fileField = "Filedata",
                fileName = fileName,
                mime = mime,
                bytes = bytes,
            ).trim()

            // DISCUZUPLOAD|0|0|aid|-1|path|name|0
            if (text.startsWith("DISCUZUPLOAD|")) {
                val parts = text.split("|")
                if (parts.getOrNull(1) == "0" && parts.size > 5) {
                    return UploadResultView(parts[3], client.base + "data/attachment/forum/" + parts[5])
                }
                lastError = AppError.Protocol("上传失败（错误码 ${parts.getOrNull(1)}）")
                continue
            }
            // 空响应 = hash 失效，重取一次
        }
        throw lastError ?: AppError.Protocol("上传失败，服务器没有返回结果")
    }

    private suspend fun uploadAuth(fid: String, force: Boolean): Pair<String, String> {
        if (!force) authCache[fid]?.let { return it }
        val html = client.getText("forum.php?mod=post&action=newthread&fid=$fid&mobile=2")
        val m = Regex("uploadformdata:\\{uid:\"(\\d+)\", hash:\"([0-9a-f]{32})\"\\}").find(html)
            ?: throw AppError.Forbidden("取不到上传凭证，可能没有在这个版块上传的权限")
        return (m.groupValues[1] to m.groupValues[2]).also { authCache[fid] = it }
    }
}