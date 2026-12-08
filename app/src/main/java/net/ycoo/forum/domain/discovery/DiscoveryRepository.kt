package net.ycoo.forum.domain.discovery

import net.ycoo.forum.core.model.FeedPage
import net.ycoo.forum.core.model.FeedSource
import net.ycoo.forum.core.model.RankItemView
import net.ycoo.forum.core.model.SearchResultView
import net.ycoo.forum.core.model.UserReplyView
import net.ycoo.forum.core.model.UserThreadView

/**
 * 发现上下文端口：首页导读、榜单、搜索。
 *
 * 抓取的脆弱性关在 `data/remote/html` 的 scraper 里，UI 只认领域模型。
 */
interface DiscoveryRepository {
    /** 首页「最新」全站导读流（自带版块名）。 */
    suspend fun guide(page: Int): FeedPage

    /**
     * 指定版块的信息流（走 `newthreads` 接口，多版块并发取页后按时间倒序合并）。
     * @param sources 非空；每个版块单独取一页，保证卡片上的版块归属准确
     */
    suspend fun forumFeed(sources: List<FeedSource>, page: Int): FeedPage

    /** 首页七日排行榜。 */
    suspend fun hotRanking(): List<RankItemView>

    /**
     * xunsearch 全文搜索。
     * @param kind 空=全文；"title"=标题；"user"=作者
     */
    suspend fun search(query: String, page: Int, kind: String = ""): SearchResultView

    /** 他人回复列表（空间「回复」页）。 */
    suspend fun userReplies(uid: String, page: Int): List<UserReplyView>

    /** 他人发表的主题（空间「帖子」页）。 */
    suspend fun userThreads(uid: String, page: Int): List<UserThreadView>
}