package net.ycoo.forum.domain.content

/**
 * 屏蔽策略：按关键词隐藏帖子/回复。把原先散落在 Repo 六处的 Blocklist 调用
 * 收敛为一个领域概念（Specification 思路：判定给定文本是否命中屏蔽）。
 */
interface BlockPolicy {
    fun blocks(text: String?): Boolean
}
