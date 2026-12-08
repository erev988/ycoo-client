package net.ycoo.forum.data.repository

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import net.ycoo.forum.core.model.FeedPage
import net.ycoo.forum.core.model.FeedSource
import net.ycoo.forum.core.model.GuideThreadView
import net.ycoo.forum.core.model.RankItemView
import net.ycoo.forum.core.model.SearchResultView
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UserReplyView
import net.ycoo.forum.core.model.UserThreadView
import net.ycoo.forum.data.remote.dto.ThreadItemDto
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.html.GuideScraper
import net.ycoo.forum.data.remote.html.RankScraper
import net.ycoo.forum.data.remote.html.SearchScraper
import net.ycoo.forum.data.remote.html.UserReplyScraper
import net.ycoo.forum.data.remote.html.UserThreadScraper
import net.ycoo.forum.domain.content.BlockPolicy
import net.ycoo.forum.domain.discovery.DiscoveryRepository

/**
 * Discovery 端口实现：抓 HTML + 交给纯 scraper 解析 + 应用屏蔽词。
 * 每个 scraper 只吃字符串、可离线 fixture 测试；抓取失败由 DiscuzClient 抛 AppError。
 */
class DiscoveryRepositoryImpl(
    private val client: DiscuzClient,
    private val blockPolicy: BlockPolicy,
) : DiscoveryRepository {

    override suspend fun guide(page: Int): FeedPage {
        val html = client.getText("forum.php?mod=guide&view=newthread&index=1&mobile=2&page=$page")
        val raw = GuideScraper.parse(html, client.base)
        val kept = raw.filterNot { blockPolicy.blocks(it.title) || blockPolicy.blocks(it.summary) }
        // 导读页不提供总条数：本页有原文就认为可能有下一页（屏蔽词清空不算到底）
        return FeedPage(kept, hasMore = raw.isNotEmpty() && raw.size >= GUIDE_PAGE_SIZE)
    }

    override suspend fun hotRanking(): List<RankItemView> {
        val raw = client.getText("plugin.php?id=comiis_app_portal&pid=28&istab=yes&inajax=1")
        val html = cdata(raw)
        return RankScraper.parseSeven(html, client.base)
            .filterNot { blockPolicy.blocks(it.title) }
    }

    override suspend fun search(query: String, page: Int, kind: String): SearchResultView {
        val f = when (kind) {
            "title" -> "&f=title"
            "user" -> "&f=author"
            else -> ""
        }
        val html = client.getText(
            "plugin.php?id=twpx_xunsearch&q=${enc(query)}&s=relevance&syn=yes$f&mod=forum&searchsubmit=yes&mobile=2&page=$page"
        )
        val result = SearchScraper.parse(html, client.base)
        return result.copy(hits = result.hits.filterNot { blockPolicy.blocks(it.title) || blockPolicy.blocks(it.summary) })
    }

    override suspend fun userReplies(uid: String, page: Int): List<UserReplyView> {
        val html = client.getText("home.php?mod=space&uid=$uid&do=thread&view=me&type=reply&mobile=2&page=$page")
        return UserReplyScraper.parse(html, client.base)
    }

    override suspend fun userThreads(uid: String, page: Int): List<UserThreadView> {
        val html = client.getText("home.php?mod=space&uid=$uid&do=thread&view=me&type=thread&mobile=2&page=$page")
        // 空间页只返回该 uid 自己发表的主题；仍按屏蔽词过滤
        return UserThreadScraper.parse(html, client.base)
            .filterNot { blockPolicy.blocks(it.title) }
    }

    /** 剥掉 inajax 的 <![CDATA[ ... ]]> 外壳。 */
    private fun cdata(raw: String): String =
        raw.substringAfter("<![CDATA[", raw).substringBeforeLast("]]>")

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

    /**
     * 指定版块的最新主题。
     *
     * 为什么不用 `newthreads` 一次传多个 fid：接口返回项不含 fid，
     * 合并后就无法知道每条属于哪个版块（版块名要显示在卡片上）。
     * 因此按版块分别取页、各自带上 fid 与版块名，再按时间倒序合并。
     * 选择版块通常只有 1–3 个，额外开销可以接受。
     */
    override suspend fun forumFeed(sources: List<FeedSource>, page: Int): FeedPage {
        if (sources.isEmpty()) return guide(page)
        val limit = FEED_PAGE_SIZE
        val start = (page - 1) * limit

        // 多版块并发取页：选 5 个版块时省掉 4 个往返的等待
        val pages = coroutineScope {
            sources.map { src ->
                async {
                    runCatching {
                        client.mobile(
                            module = "newthreads",
                            params = mapOf("fids" to src.fid, "start" to start.toString(), "limit" to limit.toString()),
                        )
                    }.getOrNull()?.let { src to it.list<ThreadItemDto>("data") }
                }
            }.awaitAll().filterNotNull()
        }

        val merged = ArrayList<GuideThreadView>()
        var rawTotal = 0
        var hasFullPage = false
        for ((src, rawList) in pages) {
            rawTotal += rawList.size
            if (rawList.size >= limit) hasFullPage = true
            rawList
                // 接口会混进只有 tid/fid、无标题的空壳记录（点了是 404）
                .filter { it.tid.isNotBlank() && it.subject.isNotBlank() }
                .filterNot { blockPolicy.blocks(it.subject) }
                .forEach { d ->
                    merged += GuideThreadView(
                        tid = Tid(d.tid),
                        title = d.subject,
                        summary = d.message,
                        forum = src.name,
                        author = d.author,
                        authorId = Uid(d.authorid),
                        time = d.dateline,
                        replies = d.replies,
                        views = d.views,
                        imageUrls = d.attachmentImagePreviewList
                            .mapNotNull { it.attachment.takeIf { a -> a.isNotBlank() } }
                            .map { client.abs("data/attachment/forum/$it") },
                        timeEpoch = d.dbdateline.toLongOrNull() ?: d.dateline.toLongOrNull() ?: 0L,
                    )
                }
        }
        // 只要任一版块返回满页，就说明可能还有下一页（过滤后为空也不算到底）
        return FeedPage(
            merged.sortedByDescending { it.timeEpoch }.take(limit),
            hasMore = hasFullPage || rawTotal >= limit,
        )
    }

    private companion object {
        const val FEED_PAGE_SIZE = 20
        const val GUIDE_PAGE_SIZE = 10
    }
}
