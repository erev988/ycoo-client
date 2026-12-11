package net.ycoo.forum.core.model

/**
 * 帖子详情上下文（Content）的只读模型 + 访问状态值对象。
 */

data class ThreadInfoView(
    val tid: Tid,
    val fid: Fid,
    val subject: String,
    val author: String,
    val authorId: Uid,
    val views: Int,
    val replies: Int,
    val likes: Int,
    val favTimes: Int,
    val maxPosition: Int,
    val special: Int,      // 1 投票 2 商品 3 悬赏 4 活动，0 普通
    val price: Int,
    val closed: Boolean,
    val postTime: Long,    // epoch 秒
    val timeText: String,
)

data class AttachmentRef(
    val aid: String,
    val filename: String,
    /** 站点相对路径（原始 attachment 字段），用于判断正文是否已引用 */
    val path: String,
    /** 绝对下载地址 */
    val url: String,
    val isImage: Boolean,
    /** 接口给的原始大小文本，如 "12.3 KB" */
    val sizeText: String,
    val price: Int,
    val readPerm: Int,
    val downloads: Int,
)

data class PostView(
    val pid: Pid,
    val author: String,
    val authorId: Uid,
    val postTime: Long,
    val timeText: String,
    val position: Int,
    val message: String,
    val attachments: List<AttachmentRef>,
    /** 正文未引用、需要追加展示的图片 */
    val extraImages: List<AttachmentRef>,
    /** 服务端返回的付费占位记录（不是真实正文） */
    val isPaywallPlaceholder: Boolean,
)

data class ThreadPageView(
    val thread: ThreadInfoView,
    val posts: Page<PostView>,
    /** 悬赏金额（仅 special==3 时由服务端给出） */
    val reward: String?,
    val access: ThreadAccess,
    /**
     * 悬赏最佳答案。仅第一页且帖子里真有最佳答案时非 null。
     *
     * 注意：接口返回的正文是明文，但站点对该答案单独收费，
     * 所以 [BountyAnswer.unlocked] 为 false 时 UI **不得**渲染正文，
     * 只能用 [BountyAnswer.visibleMessage]（此时为 null）。
     */
    val bestAnswer: BountyAnswer? = null,
)