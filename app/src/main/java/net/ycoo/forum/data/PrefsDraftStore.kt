package net.ycoo.forum.data

import android.content.Context
import net.ycoo.forum.core.model.ComposeDraft
import net.ycoo.forum.core.model.ThreadOptions
import net.ycoo.forum.domain.content.DraftStore
import org.json.JSONObject

/**
 * 草稿本地保存。
 *
 * 只用 SharedPreferences + JSON，不引 Room：草稿是「一次一稿」的短命数据，
 * 按 key 覆盖写即可，没有必要建模成表，也不值得为它增加启动期开销。
 *
 * 保存时机由 UI 控制（内容变更后防抖写入、发送成功后清除），
 * 这样误退、崩溃都不会丢稿。
 */
class PrefsDraftStore(context: Context) : DraftStore {

    private val prefs = context.applicationContext
        .getSharedPreferences("compose_drafts", Context.MODE_PRIVATE)

    override fun save(key: String, draft: ComposeDraft) {
        val o = JSONObject().apply {
            put("fid", draft.fid)
            put("tid", draft.tid)
            put("subject", draft.subject)
            put("message", draft.message)
            draft.typeId?.let { put("typeId", it) }
            put("hide", draft.options.hideUntilReply)
            put("repliesAuthorOnly", draft.options.repliesAuthorOnly)
            put("readPerm", draft.options.readPerm)
            put("price", draft.options.price)
            put("tags", draft.options.tags)
            put("usesig", draft.options.useSignature)
            draft.quote?.let { q ->
                put("qPid", q.pid.value)
                put("qAuthor", q.author)
                put("qExcerpt", q.excerpt)
                // 引用能否带上取决于服务端字段，必须一起存，否则草稿恢复后引用失效
                put("qNoticeAuthor", q.fields.noticeAuthor)
                put("qNoticeTrim", q.fields.noticeTrimStr)
                put("qNoticeMsg", q.fields.noticeAuthorMsg)
            }
        }
        prefs.edit().putString(key, o.toString()).apply()
    }

    override fun load(key: String): ComposeDraft? {
        val raw = prefs.getString(key, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            ComposeDraft(
                fid = o.optString("fid"),
                tid = o.optString("tid"),
                subject = o.optString("subject"),
                message = o.optString("message"),
                typeId = o.optString("typeId").takeIf { it.isNotEmpty() },
                quote = o.optString("qPid").takeIf { it.isNotEmpty() }?.let { pid ->
                    net.ycoo.forum.core.model.QuoteTarget(
                        pid = net.ycoo.forum.core.model.Pid(pid),
                        author = o.optString("qAuthor"),
                        excerpt = o.optString("qExcerpt"),
                        fields = net.ycoo.forum.core.model.QuoteFields(
                            noticeAuthor = o.optString("qNoticeAuthor"),
                            noticeTrimStr = o.optString("qNoticeTrim"),
                            noticeAuthorMsg = o.optString("qNoticeMsg"),
                        ),
                    )
                },
                options = ThreadOptions(
                    hideUntilReply = o.optBoolean("hide"),
                    repliesAuthorOnly = o.optBoolean("repliesAuthorOnly"),
                    readPerm = o.optInt("readPerm"),
                    price = o.optInt("price"),
                    tags = o.optString("tags"),
                    useSignature = o.optBoolean("usesig"),
                ),
            )
        }.getOrNull()
    }

    override fun clear(key: String) {
        prefs.edit().remove(key).apply()
    }
}
