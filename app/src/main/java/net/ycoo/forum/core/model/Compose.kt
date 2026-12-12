package net.ycoo.forum.core.model

/**
 * 发帖时可选的「帖子属性」——站点发帖页表单里真实存在的字段。
 *
 * 这些字段都会产生**对其他用户可见的后果**（隐藏、收费、权限），
 * 所以每一项都在 [ComposeDraft] 里默认关闭，必须用户显式打开。
 */
data class ThreadOptions(
    /**
     * 正文隐藏，回复后才可见。
     *
     * 实现方式是正文包 `[hide]…[/hide]`（裸标签，不带参数）——
     * 站点编辑器工具栏的 JS 就是这样拼的，不填积分和天数时默认为回复可见。
     * **注意不要和 [repliesAuthorOnly] 搞混**，两者是不同机制。
     */
    val hideUntilReply: Boolean = false,
    /**
     * 回帖仅作者可见（表单字段 `hiddenreplies=1`）。
     *
     * 实测语义：它控制的是**别人回的帖子**只有作者能看到，
     * 跟首楼正文是否隐藏无关（曾误以为它能隐藏正文，实测证伪）。
     */
    val repliesAuthorOnly: Boolean = false,
    /** 阅读权限：需要多少阅读权限才能看，0 表示不限 */
    val readPerm: Int = 0,
    /** 主题售价（星币），0 表示免费 */
    val price: Int = 0,
    /** 标签，逗号分隔 */
    val tags: String = "",
    /** 使用个人签名 */
    val useSignature: Boolean = false,
)

/**
 * 发帖 / 回复的一稿。
 *
 * 富文本编辑在客户端用 BBCode 表达（`[b]`、`[color]` 等），
 * 站点在 `htmlon=0` 下按 BBCode 解析，因此这里不做 HTML 转换。
 */
data class ComposeDraft(
    val fid: String = "",
    val tid: String = "",
    val subject: String = "",
    val message: String = "",
    val typeId: String? = null,
    /** 引用的楼层；回复时有效 */
    val quote: QuoteTarget? = null,
    val options: ThreadOptions = ThreadOptions(),
) {
    val isReply: Boolean get() = tid.isNotEmpty()

    /** 有内容就值得提醒用户「是否丢弃」，空白草稿不算 */
    val isDirty: Boolean
        get() = subject.isNotBlank() || message.isNotBlank() || quote != null
}

/**
 * 引用某一楼。
 *
 * 站点的引用不是「把原文拼进正文」：要同时提交三个隐藏域，且三者**必须成套**，
 * 否则回复发出去不带引用框（实测：自己拼 `[quote]` 只会被当纯文本存进正文）。
 *
 * 其中 `noticeauthor` 是服务端用密钥生成的认证串（形如 `89e5yk/PZLdZ...`），
 * **客户端无法自行构造**，只能从带 `repquote` 的回复页里取。
 * 因此 [QuoteTarget] 只存服务端给的值，不再自己拼。
 *
 * @param pid       被引用楼层
 * @param author    被引用者用户名（仅用于 UI 展示）
 * @param excerpt   引用的纯文本摘要（仅用于 UI 展示与草稿恢复）
 */
data class QuoteTarget(
    val pid: Pid,
    val author: String,
    val excerpt: String,
    /** 服务端生成的三个隐藏域；从回复页抓取后填在这里 */
    val fields: QuoteFields = QuoteFields(),
)

/**
 * 回复页服务端下发的引用三件套。
 *
 * 不自己拼：`noticeauthor` 是加密认证串，`noticetrimstr` 里的时间与跳转链接
 * 也由服务端渲染。照浏览器做法——先开带 `repquote` 的回复页，把值原样提交。
 */
data class QuoteFields(
    val noticeAuthor: String = "",
    val noticeTrimStr: String = "",
    val noticeAuthorMsg: String = "",
) {
    /** 三件套齐全才能带上引用 */
    val isComplete: Boolean
        get() = noticeAuthor.isNotBlank() && noticeTrimStr.isNotBlank()
}
