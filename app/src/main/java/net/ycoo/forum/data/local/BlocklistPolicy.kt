package net.ycoo.forum.data.local

import net.ycoo.forum.domain.content.BlockPolicy
import net.ycoo.forum.domain.library.BlocklistRepository

/** BlockPolicy 的适配：判定委托给屏蔽词仓库（同一份数据驱动「内容过滤」与「屏蔽设置页」）。 */
class BlocklistPolicy(private val repo: BlocklistRepository) : BlockPolicy {
    override fun blocks(text: String?): Boolean = repo.blocks(text)
}