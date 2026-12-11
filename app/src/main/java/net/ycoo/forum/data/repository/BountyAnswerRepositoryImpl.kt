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
        // 插件用 GET 完成扣费（网页里就是一个普通链接），不传就会被当成无效请求
        val url = "plugin.php?id=asc_rewardthread_pay:buy" +
            "&formhash=$formHash&act=pay&tid=${tid.value}&pid=$pid&mobile=2"

        val text = runCatching { client.getText(url) }
            .getOrElse { throw AppError.Network(it) }

        val message = runCatching { Jsoup.parse(text).text() }
            .getOrDefault(text)
            .trim()

        // 服务端只给中文提示，按语义收敛成 sealed，不让调用方解析字符串
        val outcome = when {
            message.contains("已经购买") || message.contains("已购买") ||
                message.contains("已支付") || message.contains("已付费") -> BountyPayOutcome.AlreadyOwned

            message.contains("星币不足") || message.contains("余额不足") -> BountyPayOutcome.Failed(message)

            else -> BountyPayOutcome.Unlocked
        }
        if (outcome is BountyPayOutcome.Failed) return outcome

        // 扣费是真实操作：不信任提示文案，回读网页确认购买入口真的消失了
        val after = runCatching { requirement(tid) }.getOrNull()
        return when {
            after == null -> BountyPayOutcome.Unlocked // 回读失败不谎报失败，让用户下拉刷新核对
            after.needsPayment -> BountyPayOutcome.Failed("支付未生效，请稍后刷新确认，勿重复支付")
            else -> outcome
        }
    }

    private fun threadPage(tid: Tid): String =
        "forum.php?mod=viewthread&tid=${tid.value}&mobile=2"
}
