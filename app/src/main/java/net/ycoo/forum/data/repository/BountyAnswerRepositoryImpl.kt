package net.ycoo.forum.data.repository

import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.BountyPayRequirement
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.html.BountyPayScraper
import net.ycoo.forum.domain.commerce.BountyAnswerRepository
import net.ycoo.forum.domain.commerce.BountyPayOutcome
import org.jsoup.Jsoup

/**
 * 悬赏最佳答案付费查看的 Discuz 实现。
 *
 * 故意不复用 [net.ycoo.forum.data.remote.action.PayAction]：
 * 那个走的是主题售价（`forum.php?mod=misc&action=pay`），
 * 而这个插件是独立入口 `plugin.php?id=asc_rewardthread_pay:buy`，
 * 参数与返回格式都不同，混用会扣错东西。
 */
class BountyAnswerRepositoryImpl(
    private val client: DiscuzClient,
) : BountyAnswerRepository {

    override suspend fun requirement(tid: Tid): BountyPayRequirement =
        BountyPayScraper.parse(client.getText(threadPage(tid)))

    override suspend fun pay(tid: Tid, pid: String, formHash: String): BountyPayOutcome {
        // 插件用 GET 完成扣费（网页里就是一个普通链接）
        val url = "plugin.php?id=asc_rewardthread_pay:buy" +
            "&formhash=$formHash&act=pay&tid=${tid.value}&pid=$pid&mobile=2"

        // 实测：这个插件**成功和失败都返回 HTTP 200 + 空响应体**，没有任何文字反馈。
        // 所以响应内容完全不能用来判定结果，唯一可靠判据是回读帖子网页看购买链接还在不在。
        val text = runCatching { client.getText(url) }
            .getOrElse { throw AppError.Network(it) }

        // 实测（两笔真实支付）：成功时返回一整个 Discuz 提示页，
        // 正文含「购买成功，请去查看答案」；
        // 参数不合法（tid/act 错）时反而返回 200 + 空响应体。
        // 所以「有成功文案」才算成功，其余一律交给回读网页确认。
        val message = runCatching { Jsoup.parse(text).text() }.getOrDefault(text).trim()

        val succeeded = message.contains("购买成功") || message.contains("已购买") ||
            message.contains("已经购买")

        // 明确的预先失败提示：直接报错
        if (message.contains("星币不足") || message.contains("余额不足") ||
            message.contains("无权") || message.contains("不能")
        ) {
            return BountyPayOutcome.Failed(message)
        }

        // 扣费是真实操作：不信任文案，一律回读网页看购买链接是否消失。
        // 宁可报「无法确认」也不能谎报成功。
        val after = runCatching { requirement(tid) }.getOrNull()
            ?: return BountyPayOutcome.Failed("支付结果无法确认，请下拉刷新查看，勿重复支付")
        if (after.needsPayment) {
            return BountyPayOutcome.Failed(
                if (succeeded) "支付可能未生效，请稍后刷新确认，勿重复支付"
                else if (message.isNotBlank() && !message.contains("购买成功")) message
                else "支付未生效，请稍后刷新确认，勿重复支付",
            )
        }
        // 购买入口已消失 → 确认解锁
        return when {
            succeeded -> BountyPayOutcome.Unlocked
            message.contains("已购买") || message.contains("已经购买") -> BountyPayOutcome.AlreadyOwned
            // 文案没解析到但回读确认已解锁（例如之前就买过）
            else -> BountyPayOutcome.AlreadyOwned
        }
    }

    private fun threadPage(tid: Tid): String =
        "forum.php?mod=viewthread&tid=${tid.value}&mobile=2"
}
