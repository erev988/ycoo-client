package net.ycoo.forum.domain.content

import net.ycoo.forum.core.model.ForumIndexView
import net.ycoo.forum.core.model.ForumPageView
import net.ycoo.forum.core.model.ForumSort

/**
 * 版块浏览端口。UI 只依赖这个接口，不关心 Discuz。
 */
interface ForumRepository {
    /** 社区页：分区 + 各版块。 */
    suspend fun index(): ForumIndexView

    /** 版块页：本页主题 + 子版块 + 分类 + 发帖权限。 */
    suspend fun page(fid: String, page: Int, sort: ForumSort, typeId: String?): ForumPageView

    /** 收藏版块。 */
    suspend fun favorite(fid: String)
}