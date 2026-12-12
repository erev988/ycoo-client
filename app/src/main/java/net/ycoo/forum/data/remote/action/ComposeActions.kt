package net.ycoo.forum.data.remote.action

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.ComposeDraft
import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.QuoteFields
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UploadResultView
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.html.FormFieldsScraper
import net.ycoo.forum.data.remote.html.PostResultScraper
import net.ycoo.forum.data.remote.html.QuoteFormScraper
import net.ycoo.forum.domain.identity.SessionGate
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject

/**
 * 发帖 / 回复 / 编辑 / 上传。
 *
 * 两条路径的分工是实测出来的，不是随意选择：
 *
 * - **发帖**走移动接口 `module=newthread`：返回结构化 tid，稳定。
 * - **回复**走网页表单 `forum.php?mod=post&action=reply`：移动接口
 *   `module=sendreply` 一旦带上引用的 `noticetrimstr`（内含 `&goto=`），
 *   Discuz 的 `discuz_application->init` 会判定「请求中含有非法字符」直接 503。
 * - **编辑**只能走网页表单：移动接口没有编辑模块（`module=edittrade` 返回
 *   `module_not_exists`）。
 *
 * 引用三件套（`noticeauthor` / `noticetrimstr` / `noticeauthormsg`）必须由服务端
 * 从带 `repquote` 的回复页下发——`noticeauthor` 是加密认证串，自己拼的
 * `[quote]` 只会被当作纯文本存进正文（已实测）。
 */
class ComposeActions(
    private val client: DiscuzClient,
    private val session: SessionGate,
) {
    private val authCache = HashMap<String, Pair<String, String>>()

    /** 回复页 URL：带 repquote 才有引用三件套。 */
    private fun replyPageUrl(fid: String, tid: String, repPid: String?): String = buildString {
        append("forum.php?mod=post&action=reply&fid=").append(fid)
        append("&tid=").append(tid)
        if (!repPid.isNullOrBlank()) append("&repquote=").append(repPid).append("&page=1")
        append("&mobile=2")
    }

    suspend fun reply(draft: ComposeDraft, attachIds: List<String>): Pid {
        // 回复页同时提供 formhash / posttime 与引用三件套，一次抓取全部拿到
        val html = client.getText(replyPageUrl(draft.fid, draft.tid, draft.quote?.pid?.value))
        val fields = FormFieldsScraper.parse(html)

        val form = linkedMapOf(
            "formhash" to (fields.formHash ?: session.ensureFormHash()),
            "message" to draft.message,
            "replysubmit" to "yes",
        )
        fields.postTime?.let { form["posttime"] = it }
        // 引用三件套：优先用刚抓到的那份，其次用草稿里存的
        val quote = fields.quote ?: draft.quote?.fields?.takeIf { it.isComplete }
        quote?.let { q ->
            form["noticeauthor"] = q.noticeAuthor
            form["noticetrimstr"] = q.noticeTrimStr
            form["noticeauthormsg"] = q.noticeAuthorMsg
        }
        if (draft.options.useSignature) form["usesig"] = "1"
        attachIds.forEach { form["attachnew[$it][description]"] = "" }

        val url = "forum.php?mod=post&action=reply&fid=${draft.fid}&tid=${draft.tid}&replysubmit=yes&mobile=2"
        val out = client.postForm(url, form, referer = replyPageUrl(draft.fid, draft.tid, draft.quote?.pid?.value))
        PostResultScraper.throwIfFailed(out)

        // 网页表单不返回 pid，回读帖子取最后一楼
        return Pid(latestPid(draft.tid).orEmpty())
    }

    /**
     * 编辑已发帖（主题或回复）。
     *
     * 关键点：编辑页必须带 `pid`（只给 tid 会显示「帖子不存在」），
     * 且提交 action 是 `forum.php?mod=post&action=edit&extra=&editsubmit=yes&mobile=2`
     * ——tid/pid/fid 全在表单字段里，不放 query。
     */
    suspend fun edit(draft: ComposeDraft, pid: String, attachIds: List<String>): Unit {
        val pageUrl = "forum.php?mod=post&action=edit&fid=${draft.fid}&tid=${draft.tid}" +
            "&pid=$pid&page=1&mobile=2"
        val html = client.getText(pageUrl)
        val fields = FormFieldsScraper.parse(html)

        val form = linkedMapOf(
            "formhash" to (fields.formHash ?: session.ensureFormHash()),
            "editsubmit" to "yes",
            "fid" to draft.fid,
            "tid" to draft.tid,
            "pid" to pid,
            "page" to "1",
            "delete" to "0",
            "message" to draft.message,
            "htmlon" to "0",
        )
        fields.postTime?.let { form["posttime"] = it }
        // 主题才有标题与这些选项；回复只改正文
        if (draft.subject.isNotBlank()) {
            form["subject"] = draft.subject
            val o = draft.options
            if (o.tags.isNotBlank()) form["tags"] = o.tags
            form["price"] = o.price.toString()
            form["readperm"] = o.readPerm.toString()
            form["hiddenreplies"] = if (o.repliesAuthorOnly) "1" else "0"
            form["usesig"] = if (o.useSignature) "1" else "0"
        }
        attachIds.forEach { form["attachnew[$it][description]"] = "" }

        val url = "forum.php?mod=post&action=edit&extra=&editsubmit=yes&mobile=2"
        val out = client.postForm(url, form, referer = pageUrl)
        PostResultScraper.throwIfFailed(out)
    }

    /** 取引用表单：打开带 repquote 的回复页，解析服务端下发的三个隐藏域。 */
    suspend fun quoteForm(fid: String, tid: String, pid: String): QuoteFields? {
        val html = client.getText(replyPageUrl(fid, tid, pid))
        return QuoteFormScraper.parse(html)
    }

    suspend fun newThread(draft: ComposeDraft, attachIds: List<String>): Tid {
        val o = draft.options
        val body = buildString {
            // 回复可见：整段包进裸 [hide]（不填积分/天数即“回复可见”）。
            // 注意：不要同时依赖 hiddenreplies，那是“回帖仅作者可见”，另一回事。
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
        if (o.repliesAuthorOnly) form["hiddenreplies"] = "1"
        if (o.useSignature) form["usesig"] = "1"
        attachIds.forEach { form["attachnew[$it][description]"] = "" }

        val env = client.mobile(
            module = "newthread",
            params = mapOf("fid" to draft.fid, "topicsubmit" to "yes"),
            post = form,
        )
        return Tid(env.str("tid") ?: throw AppError.Protocol("发帖失败"))
    }

    /** 回读主题最后一楼的 pid（网页表单提交后不返回 pid）。 */
    private suspend fun latestPid(tid: String): String? = runCatching {
        val env = client.mobile("viewthread", mapOf("tid" to tid, "page" to "1"))
        val arr = env.vars["postlist"] as? kotlinx.serialization.json.JsonArray
            ?: return@runCatching null
        var last: String? = null
        for (el in arr) {
            val o = el as? JsonObject ?: continue
            val pid = (o["pid"] as? JsonPrimitive)?.contentOrNull
            if (pid != null) last = pid
        }
        last
    }.getOrNull()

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
