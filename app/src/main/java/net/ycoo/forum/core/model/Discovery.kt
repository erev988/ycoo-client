package net.ycoo.forum.core.model

/**
 * Discovery 上下文（首页导读 / 榜单 / 搜索）的只读模型。
 * 这些数据全部来自 HTML 页面抓取——字段是"展示文本"，故计数/时间保留字符串，
 * 只有身份字段用强类型 ID。
 */

data class GuideThreadView(
    val tid: Tid,
    val title: String,
    val summary: String,
    val forum: String,
    val author: String,
    val authorId: Uid,
    val time: String,
    val replies: String,
    val views: String,
    val imageUrls: List<String>,
    /** 时间戳（秒）。抓取页只有文本，此值为 0；接口来源会填，UI 优先用它格式化。 */
    val timeEpoch: Long = 0L,
)

/** 首页信息源：一个被选中的版块。 */
data class FeedSource(val fid: String, val name: String)

/**
 * 一页首页信息流。
 *
 * `hasMore` 由 data 层按**过滤前**的条数给出——屏蔽词可能把整页清空，
 * 若让 UI 用 `items.isNotEmpty()` 判断，会误以为到底而停止翻页。
 */
data class FeedPage(
    val items: List<GuideThreadView>,
    val hasMore: Boolean,
)

data class RankItemView(
    val tid: Tid,
    val title: String,
    val extra: String,
)

data class SearchHitView(
    val tid: Tid,
    val pid: Pid,
    val title: String,
    val summary: String,
    val author: String,
    val authorUid: Uid,
    val forum: String,
    val date: String,
)

data class SearchResultView(
    val total: String,
    val hits: List<SearchHitView>,
)

data class UserReplyView(
    val tid: Tid,
    val title: String,
    val summary: String,
    val time: String,
    val images: List<String> = emptyList(),
)

/** 用户自己发表的主题（空间「帖子」页）。 */
data class UserThreadView(
    val tid: Tid,
    val title: String,
    val summary: String,
    val forum: String,
    val time: String,
    val images: List<String> = emptyList(),
)
