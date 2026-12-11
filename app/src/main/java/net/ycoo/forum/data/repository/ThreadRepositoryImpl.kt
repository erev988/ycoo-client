package net.ycoo.forum.data.repository

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import net.ycoo.forum.core.model.Page
import net.ycoo.forum.core.model.hasMorePages
import net.ycoo.forum.core.model.PostView
import net.ycoo.forum.core.model.ThreadAccess
import net.ycoo.forum.core.model.ThreadInfoView
import net.ycoo.forum.core.model.ThreadPageView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.dto.ThreadInfoDto
import net.ycoo.forum.data.remote.mapper.ThreadMapper
import net.ycoo.forum.domain.content.BlockPolicy
import net.ycoo.forum.domain.content.ThreadRepository
import net.ycoo.forum.domain.library.BrowsingHistory

/**
 * [ThreadRepository] 的 Discuz 实现。
 *
 * 依赖全部出现在构造参数里——包括浏览历史这个副作用，
 * 它不再藏在一行 `runCatching { History.record(...) }` 内部，而是在装配图上可见。
 */
class ThreadRepositoryImpl(
    private val client: DiscuzClient,
    private val blockPolicy: BlockPolicy,
    private val history: BrowsingHistory,
) : ThreadRepository {

    private val mapper = ThreadMapper(client.json, client::abs)

    override suspend fun view(tid: String, page: Int, authorId: String?, reverse: Boolean): ThreadPageView {
        val params = LinkedHashMap<String, String>()
        params["tid"] = tid
        params["page"] = page.toString()
        params["ppp"] = "20"
        if (authorId != null) params["authorid"] = authorId
        if (reverse) params["ordertype"] = "1"

        val env = client.mobile("viewthread", params)
        val info = env.decode<ThreadInfoDto>("thread")?.let(mapper::info) ?: ThreadInfoView(
            tid = Tid(tid), fid = net.ycoo.forum.core.model.Fid(""), subject = "", author = "",
            authorId = net.ycoo.forum.core.model.Uid(""), views = 0, replies = 0, likes = 0,
            favTimes = 0, maxPosition = 1, special = 0, price = 0, closed = false, postTime = 0, timeText = "",
        )

        val rawPosts = (env.vars["postlist"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()

        // 访问状态要先算出来，后面的楼层映射才知道能不能带附件
        val headMessage = rawPosts.firstOrNull()
            ?.get("message")?.let { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
        // netprice（实付金额）只有真付费主题才由服务端返回；悬赏主题缺这个字段。
        // 拿不到 thread 对象时它也理应是 null，判定会因此更保守地落到 Free。
        val netprice = (env.vars["thread"] as? JsonObject)
            ?.get("netprice")?.let { (it as? JsonPrimitive)?.contentOrNull?.toIntOrNull() }
        val access = ThreadAccess.of(
            special = info.special,
            price = info.price,
            netprice = netprice,
            headMessage = headMessage,
        )

        val perPage = env.str("ppp")?.toIntOrNull() ?: 20
        val curPage = env.str("page")?.toIntOrNull() ?: page

        val posts = rawPosts
            .mapNotNull { mapper.post(it, access) }
            // 屏蔽词：楼主层不屏蔽，其余楼层命中就隐藏
            .filter { it.position <= 1 || !blockPolicy.blocks(it.message) }

        val total = info.replies + 1
        // 同样用过滤前的楼层数判断（楼层也会被屏蔽词过滤）
        val hasMore = hasMorePages(rawPosts.size, curPage, perPage, total)

        val reward = (env.vars["special_reward"] as? JsonObject)
            ?.get("rewardprice")?.let { (it as? JsonPrimitive)?.contentOrNull }

        if (page == 1 && info.subject.isNotBlank()) history.record(tid, info.subject)

        return ThreadPageView(
            thread = info,
            posts = Page(posts, curPage, perPage, hasMore),
            reward = reward,
            access = access,
        )
    }
}