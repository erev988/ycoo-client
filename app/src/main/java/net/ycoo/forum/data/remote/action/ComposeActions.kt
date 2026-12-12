package net.ycoo.forum.data.remote.action

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.ComposeDraft
import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UploadResultView
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.domain.identity.SessionGate

/**
 * 发帖 / 回复 / 上传（swfupload）。
 *
 * 上传凭证走「页面抓取 → 正则取 uid+hash」，凭证按 fid 缓存，避免跨版块串用。
 *
 * 发帖字段对齐站点 `forum.php?mod=post` 表单实测到的字段名（见 README-dev）：
 * subject / message / typeid / tags / readperm / price / usesig / hiddenreplies，
 * 回复另加 noticetrimstr / noticeauthor / noticeauthormsg。
 */
class ComposeActions(
    private val client: DiscuzClient,
    private val session: SessionGate,
) {
    private val authCache = HashMap<String, Pair<String, String>>()

    suspend fun reply(draft: ComposeDraft, attachIds: List<String>): Pid {
        val form = linkedMapOf(
            "formhash" to session.ensureFormHash(),
            "message" to draft.message,
            "replysubmit" to "yes",
        )
        // 引用三件套必须成套提交，缺一个回复就不带引用框
        draft.quote?.let { q ->
            form["reppid"] = q.pid.value
            form["noticetrimstr"] = q.trimStr(draft.subject)
            form["noticeauthor"] = q.noticeAuthor
            form["noticeauthormsg"] = q.excerpt.take(200)
        }
        if (draft.options.useSignature) form["usesig"] = "1"
        attachIds.forEach { form["attachnew[$it][description]"] = "" }

        val env = client.mobile(
            module = "sendreply",
            params = mapOf("tid" to draft.tid, "replysubmit" to "yes"),
            post = form,
        )
        return Pid(env.str("pid").orEmpty())
    }

    suspend fun newThread(draft: ComposeDraft, attachIds: List<String>): Tid {
        val o = draft.options
        val body = buildString {
            // 回复可见：整段包进 [hide]，未回复者只能看到标签外的内容
            if (o.hideUntilReply && draft.message.isNotBlank()) {
                append("[hide]").append(draft.message).append("[/hide]")
            } else {
                append(draft.message)
            }
        }
        val form = linkedMapOf(
            "formhash" to session.ensureFormHash(),
            "subject" to draft.subject,
            "message" to body,
            "allownoticeauthor" to "1",
        )
        draft.typeId?.let { form["typeid"] = it }
        if (o.tags.isNotBlank()) form["tags"] = o.tags
        if (o.readPerm > 0) form["readperm"] = o.readPerm.toString()
        if (o.price > 0) form["price"] = o.price.toString()
        if (o.useSignature) form["usesig"] = "1"
        attachIds.forEach { form["attachnew[$it][description]"] = "" }

        val env = client.mobile(
            module = "newthread",
            params = mapOf("fid" to draft.fid, "topicsubmit" to "yes"),
            post = form,
        )
        return Tid(env.str("tid") ?: throw AppError.Protocol("发帖失败"))
    }

    /**
     * 上传附件。
     *
     * 与图片共用同一个 swfupload 端点——站点不区分类型，区别只在调用方如何引用 aid：
     * 图片用 `[attachimg]`，其他文件用 `[attach]`。
     */
    suspend fun uploadAttachment(fid: String, fileName: String, mime: String, bytes: ByteArray): UploadResultView {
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

    suspend fun uploadImage(fid: String, fileName: String, mime: String, bytes: ByteArray): UploadResultView =
        uploadAttachment(fid, fileName, mime, bytes)

    private suspend fun uploadAuth(fid: String, force: Boolean): Pair<String, String> {
        if (!force) authCache[fid]?.let { return it }
        val html = client.getText("forum.php?mod=post&action=newthread&fid=$fid&mobile=2")
        val m = Regex("uploadformdata:\\{uid:\"(\\d+)\", hash:\"([0-9a-f]{32})\"\\}").find(html)
            ?: throw AppError.Forbidden("取不到上传凭证，可能没有在这个版块上传的权限")
        return (m.groupValues[1] to m.groupValues[2]).also { authCache[fid] = it }
    }
}
