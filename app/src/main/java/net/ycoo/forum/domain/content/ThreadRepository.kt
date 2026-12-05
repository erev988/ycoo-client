package net.ycoo.forum.domain.content

import net.ycoo.forum.core.model.ThreadPageView

/** 帖子详情端口。 */
interface ThreadRepository {
    /**
     * 读取一页楼层。
     * @param authorId 只看楼主时传楼主 uid
     * @param reverse 倒序
     */
    suspend fun view(tid: String, page: Int, authorId: String?, reverse: Boolean): ThreadPageView
}