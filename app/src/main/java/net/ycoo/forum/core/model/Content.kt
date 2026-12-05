package net.ycoo.forum.core.model

/**
 * Content 上下文的只读模型。全部是「已翻译」的领域值：
 * 无站点字段名、无相对 URL、无 String 化的数字。UI 只消费这里的类型。
 */

/** 版块摘要（列表/子版块用） */
data class ForumSummary(
    val fid: Fid,
    val name: String,
    val iconUrl: String?,   // 已解析为绝对 URL；无图标为 null
    val threads: Int,
    val posts: Int,
    val todayPosts: Int,
)

/** 首页/社区页的一个分区 */
data class CategoryView(
    val fid: Fid,
    val name: String,
    val forums: List<ForumSummary>,
)

/** 社区页（forumindex）视图 */
data class ForumIndexView(
    val categories: List<CategoryView>,
)

/** 主题摘要（版块列表卡片用） */
data class ThreadSummary(
    val tid: Tid,
    val fid: Fid,
    val title: String,
    val summary: String,        // 正文纯文本摘要（未解码实体，UI 负责 decodeHtmlEntities 以保留旧行为）
    val author: String,
    val authorId: Uid,
    val postTime: Long,         // epoch 秒；0 表示未知
    val postTimeText: String,   // 接口给的原始时间文本，作兜底
    val replies: Int,
    val views: Int,
    val isTop: Boolean,
    val isDigest: Boolean,
    val special: Int,           // 0 普通 1 投票 2 商品 3 悬赏 4 活动
    val price: Int,
    val readPerm: Int,
    val imageUrls: List<String>, // 已解析为绝对 URL 的正文预览图
)

/** 主题分类（版块内筛选用） */
data class ForumType(val id: String, val name: String)

/** 版块页视图 */
data class ForumPageView(
    val forum: ForumSummary,
    val threads: Page<ThreadSummary>,
    val subForums: List<ForumSummary>,
    val types: List<ForumType>,
    val canPost: Boolean,
)

/** 版块排序方式（领域语义；到 Discuz 参数的映射属于 data 层） */
enum class ForumSort(val label: String) {
    Default("默认"),
    Newest("最新发表"),
    MostReplies("最多回复"),
    MostViews("最多浏览"),
    Digest("精华"),
}
