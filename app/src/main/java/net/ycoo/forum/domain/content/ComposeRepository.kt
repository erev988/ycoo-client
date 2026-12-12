package net.ycoo.forum.domain.content

import net.ycoo.forum.core.model.ComposeDraft
import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.SmileyView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UploadResultView

/**
 * 发帖 / 回复 / 上传（内容写入侧）。
 * 与读取侧分开：写入有 formhash、上传凭证、附件绑定这些额外协议步骤。
 */
interface ComposeRepository {
    suspend fun smilies(): List<List<SmileyView>>

    suspend fun uploadImage(fid: String, fileName: String, mime: String, bytes: ByteArray): UploadResultView

    /** 任意附件（书源等非图片文件）。 */
    suspend fun uploadAttachment(fid: String, fileName: String, mime: String, bytes: ByteArray): UploadResultView

    /** @return 新楼层 pid */
    suspend fun reply(draft: ComposeDraft, attachIds: List<String>): Pid

    /**
     * 编辑已发的帖子或回复。
     *
     * @param pid 要编辑的楼层（编辑页必须带，否则站点显示「帖子不存在」）
     */
    suspend fun edit(draft: ComposeDraft, pid: String, attachIds: List<String>)

    /**
     * 取引用表单（服务端下发的三件套）。
     * 返回 null 表示取不到，调用方应退回不带引用的普通回复。
     */
    suspend fun quoteForm(fid: String, tid: String, pid: String): net.ycoo.forum.core.model.QuoteFields?

    /** @return 新主题 tid */
    suspend fun newThread(draft: ComposeDraft, attachIds: List<String>): Tid
}

/** 草稿本地保存（按 fid / tid 分键）。 */
interface DraftStore {
    fun save(key: String, draft: ComposeDraft)
    fun load(key: String): ComposeDraft?
    fun clear(key: String)
}

/** 草稿的稳定键：发帖按版块，回复按主题。 */
fun draftKey(draft: ComposeDraft): String =
    if (draft.isReply) "reply:${draft.tid}" else "thread:${draft.fid}"

/** 附件类型：图片走 `[attachimg]`，其余走 `[attach]`。 */
enum class AttachmentKind { Image, File }
