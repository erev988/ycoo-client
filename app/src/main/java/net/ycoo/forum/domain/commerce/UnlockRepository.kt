package net.ycoo.forum.domain.commerce

import net.ycoo.forum.core.model.Tid

/**
 * 付费主题解锁（Commerce 上下文）。
 * 结果用 sealed 表达，不再靠「返回的中文串里有没有『成功』」判断。
 */
sealed interface UnlockOutcome {
    /** 本次购买成功，服务端给了提示文案 */
    data class Purchased(val message: String) : UnlockOutcome

    /** 之前已购买过（服务端拒绝重复购买） */
    data object AlreadyOwned : UnlockOutcome
}

interface UnlockRepository {
    suspend fun purchase(tid: Tid): UnlockOutcome
}