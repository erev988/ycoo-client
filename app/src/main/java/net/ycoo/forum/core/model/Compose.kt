package net.ycoo.forum.core.model

/**
 * 发帖时可选的「帖子属性」——站点发帖页表单里真实存在的字段。
 *
 * 这些字段都会产生**对其他用户可见的后果**（隐藏、收费、权限），
 * 所以每一项都在 [ComposeDraft] 里默认关闭，必须用户显式打开。
 */
data class ThreadOptions(
    /** 回复后才可见（hiddenreplies=1）。正文整体放入 [hide] 标签，未回复者看不到 */
    val hideUntilReply: Boolean = false,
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
 * 站点的引用不是「把原文拼进正文」这么简单：需要同时提交
 * `noticetrimstr`（引用块）与 `noticeauthor`（被引用者编码），
 * 三者必须成套，否则回复发出去不会带引用框。
 *
 * @param pid       被引用楼层
 * @param author    被引用者用户名
 * @param authorId  被引用者 uid
 * @param excerpt   展示在引用框里的原文（纯文本，客户端截断）
 */
data class QuoteTarget(
    val pid: Pid,
    val author: String,
    val authorId: Uid,
    val excerpt: String,
) {
    /**
     * Discuz 的 `noticeauthor` 编码：`uid|username` 做 URL 编码后再套一层。
     * 站点自己输出形如 `aHR0cHM6...` 的串，实测等价于对 `uid\u0009username` 取 base64，
     * 但服务端接受明文 `uid|username` 的 urlencode 形式，故这里用后者（更稳、可读）。
     */
    val noticeAuthor: String
        get() = "$authorId|$author"

    /** 引用块文本：Discuz 用它生成 `[quote]` 结构 */
    fun trimStr(subject: String): String = buildString {
        append("[quote][size=2][url=forum.php?mod=redirect&goto=findpost&pid=${pid.value}][color=#999999]")
        append(author).append(" 发表于 ").append(subject.ifBlank { "本帖" })
        append("[/color][/url][/size]\n").append(excerpt).append("\n[/quote]\n")
    }
}
