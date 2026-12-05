package net.ycoo.forum.core.model

/** 一页数据 + 是否还有下一页。分页协议细节（Discuz 越界返回第 1 页）留在 data 层。 */
data class Page<T>(
    val items: List<T>,
    val page: Int,
    val perPage: Int,
    val hasMore: Boolean,
)

/**
 * 「还有下一页」的判定。
 *
 * **必须用过滤前的原始条数**：屏蔽词会把整页过滤成空，
 * 若用过滤后的条数判断，就会出现「这一页全被屏蔽 → 以为到底 → 后面几页翻不到」。
 *
 * @param rawCount 本页接口返回的原始条数（过滤前）
 * @param total    该版块/主题的总条数（接口给出；为 0 或未知时退化为「本页非空即可能有下一页」）
 */
fun hasMorePages(rawCount: Int, curPage: Int, perPage: Int, total: Int): Boolean {
    if (rawCount == 0) return false
    if (total <= 0) return true
    return curPage * perPage < total
}
