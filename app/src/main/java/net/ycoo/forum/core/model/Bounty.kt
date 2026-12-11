package net.ycoo.forum.core.model

/**
 * 悬赏帖「最佳答案」的付费查看状态。
 *
 * ## 站点机制
 *
 * 悬赏问答版挂了一个插件 `asc_rewardthread_pay`：采纳最佳答案后，
 * 答案本身被单帖定价（实测 3–30 星币不等），未支付时网页只显示
 * 「支付 N 星币查看答案」按钮，**不显示答案正文**；
 * 繁星用户组可免费查看。
 *
 * ## 为什么客户端必须自己把关
 *
 * 移动接口 `viewthread` 的 `postlist` 里，最佳答案楼层是**明文**的，
 * 服务端没有执行这道付费拦截。所以如果直接渲染，等于绕过站点收费。
 * 这里的模型负责把「该不该显示」变成显式状态，UI 只按状态渲染。
 *
 * ## 支付状态从哪来
 *
 * 移动接口没有任何支付标记字段（`special_reward` 只有 `rewardprice` 和 `bestpost`）。
 * 唯一可靠来源是帖子网页：仍带 `asc_rewardthread_pay` 购买链接 = 未支付；
 * 链接消失 = 已支付（或本身就是免费答案）。
 */
data class BountyAnswer(
    /** 最佳答案所在楼层 pid，用于在楼层列表里打标 */
    val pid: Pid,
    /** 答案作者 */
    val author: String,
    val authorId: Uid,
    /** 正文（HTML）。未解锁时 UI 不得渲染它 */
    val message: String,
    /** 需要支付的星币数；0 表示无需支付 */
    val price: Int,
    /** 是否已解锁（已支付 / 免费 / 权限足够） */
    val unlocked: Boolean,
) {
    /** 只有解锁后才允许把正文交给 UI。 */
    val visibleMessage: String?
        get() = if (unlocked) message else null
}

/**
 * 从帖子网页里解析出的购买要求。
 *
 * @param price 需要支付的星币数；null 表示网页没有出现购买入口
 * @param formHash 支付请求必须带的令牌
 */
data class BountyPayRequirement(
    val price: Int?,
    val pid: Pid?,
    val formHash: String?,
) {
    val needsPayment: Boolean get() = price != null && price > 0
}
