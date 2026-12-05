package net.ycoo.forum.domain.discovery

import kotlinx.coroutines.flow.StateFlow
import net.ycoo.forum.core.model.FeedSource

/**
 * 首页信息源偏好。
 *
 * 空集合 = 全站新帖（沿用抓取导读页）；非空 = 只看这些版块（走 newthreads 接口）。
 * 用 StateFlow 暴露，首页直接观察即可，不需要在页面间传结果。
 */
interface FeedPreference {
    val selected: StateFlow<List<FeedSource>>

    fun setSelected(sources: List<FeedSource>)
}