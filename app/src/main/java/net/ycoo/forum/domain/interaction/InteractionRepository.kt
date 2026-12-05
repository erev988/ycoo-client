package net.ycoo.forum.domain.interaction

import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid

/**
 * 互动结果。把原先「返回中文字符串」变成可判定的类型：
 * 调用方可以分支处理「已点过赞 / 已收藏过 / 站点未开放」，而不是匹配文案。
 */
sealed interface ActionResult {
    /** 成功。message 是给人看的提示，可空表示用默认文案。 */
    data class Done(val message: String = "") : ActionResult

    /** 之前已做过（赞过/收藏过/已是好友），不视为失败。 */
    data class AlreadyDone(val message: String) : ActionResult

    /** 站点没有开放这个能力。 */
    data class NotAvailable(val message: String) : ActionResult
}

/** 点赞 / 收藏 / 关注 / 加好友 / 拉黑。 */
interface InteractionRepository {
    suspend fun like(tid: Tid): ActionResult

    /** 收藏或取消收藏（已收藏时传 favId 走删除接口）。 */
    suspend fun favorite(tid: Tid): ActionResult

    suspend fun unfavorite(favId: String)

    suspend fun follow(uid: Uid): ActionResult

    suspend fun addFriend(uid: Uid): ActionResult

    suspend fun block(uid: Uid): ActionResult
}