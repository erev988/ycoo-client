package net.ycoo.forum.domain.content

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

    /** @return 新楼层 pid */
    suspend fun reply(tid: String, message: String, replyPid: String?, attachIds: List<String>): Pid

    /** @return 新主题 tid */
    suspend fun newThread(fid: String, subject: String, message: String, typeId: String?, attachIds: List<String>): Tid
}