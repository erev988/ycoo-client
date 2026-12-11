package net.ycoo.forum.domain.commerce

import net.ycoo.forum.core.model.BountyPayRequirement
import net.ycoo.forum.core.model.Tid

/** 悬赏最佳答案的付费查看（Commerce 上下文）。 */
interface BountyAnswerRepository {

    /**
     * 查询该帖最佳答案是否仍需要付费。
     *
     * 移动接口没有支付标记，只能读帖子网页：仍带购买链接 = 未支付。
     * 非悬赏帖、无最佳答案、已支付、繁星免单都返回 [BountyPayRequirement.price] = null。
     */
    suspend fun requirement(tid: Tid): BountyPayRequirement

    /**
     * 实际支付并解锁最佳答案。
     *
     * 这是**真实扣费**操作，调用前必须由用户确认金额。
     * 成功后重新读取网页确认购买入口已消失。
     */
    suspend fun pay(tid: Tid, pid: String, formHash: String): BountyPayOutcome
}

sealed interface BountyPayOutcome {
    /** 支付成功且已确认解锁 */
    data object Unlocked : BountyPayOutcome

    /** 服务端说之前已买过，同样视为解锁 */
    data object AlreadyOwned : BountyPayOutcome

    /** 支付未成功，附带服务端提示文案 */
    data class Failed(val message: String) : BountyPayOutcome
}
