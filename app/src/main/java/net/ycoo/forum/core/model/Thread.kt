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

/**
 * 帖子访问状态（值对象）。客户端唯一有真实不变量的业务点之一。
 *
 * 不变量：Locked 状态下不得渲染正文、不得取附件字节。
 * 最终裁判仍是服务端——这里只做前置拦截，避免无意义的请求与误导性展示。
 */
sealed interface ThreadAccess {
    val allowsBody: Boolean
    val allowsAttachments: Boolean

    data object Free : ThreadAccess {
        override val allowsBody get() = true
        override val allowsAttachments get() = true
    }

    data class Locked(val price: Int) : ThreadAccess {
        override val allowsBody get() = false
        override val allowsAttachments get() = false
    }

    data class Unlocked(val price: Int) : ThreadAccess {
        override val allowsBody get() = true
        override val allowsAttachments get() = true
    }

    companion object {
        /** 服务端在未购买时把正文换成「付费主题…」占位，据此判定。 */
        fun of(price: Int, headMessage: String): ThreadAccess = when {
            price <= 0 -> Free
            headMessage.trimStart().startsWith(PAYWALL_PREFIX) -> Locked(price)
            else -> Unlocked(price)
        }

        private const val PAYWALL_PREFIX = "付费主题"
    }
}

data class ThreadPageView(
    val thread: ThreadInfoView,
    val posts: Page<PostView>,
    /** 悬赏金额（仅 special==3 时由服务端给出） */
    val reward: String?,
    val access: ThreadAccess,
)