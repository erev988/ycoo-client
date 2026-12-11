package net.ycoo.forum.data.remote.html

import net.ycoo.forum.core.model.BountyPayRequirement
import net.ycoo.forum.core.model.Pid

/**
 * 从帖子网页解析悬赏最佳答案的付费要求。
 *
 * 站点插件 `asc_rewardthread_pay` 会输出形如：
 * ```
 * popup.open('您当前有258星币,确认支付嘛','confirm',
 *   'plugin.php?id=asc_rewardthread_pay:buy&formhash=dd656db3&act=pay&tid=181303&pid=3277908')
 * 支付12星币查看答案
 * ```
 * 已支付 / 免费答案时这两个串都不出现，因此「存在购买链接」本身就是未支付判据。
 *
 * 纯函数，不碰网络，便于 fixture 测试。
 */
object BountyPayScraper {

    private val BUY_LINK = Regex(
        """asc_rewardthread_pay:buy&formhash=([0-9a-fA-F]+)&act=pay&tid=\d+&pid=(\d+)""",
    )
    private val PRICE_TEXT = Regex("""支付\s*(\d+)\s*星币""")

    fun parse(html: String): BountyPayRequirement {
        val link = BUY_LINK.find(html)
        // 没有购买链接 = 无需支付（已购买、免费答案或非悬赏帖）
        if (link == null) return BountyPayRequirement(price = null, pid = null, formHash = null)

        val price = PRICE_TEXT.find(html)?.groupValues?.get(1)?.toIntOrNull()
        return BountyPayRequirement(
            price = price,
            pid = Pid(link.groupValues[2]),
            formHash = link.groupValues[1],
        )
    }
}
