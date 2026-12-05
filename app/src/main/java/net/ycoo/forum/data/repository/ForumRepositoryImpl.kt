package net.ycoo.forum.data.repository

import net.ycoo.forum.core.model.CategoryView
import net.ycoo.forum.core.model.Fid
import net.ycoo.forum.core.model.ForumIndexView
import net.ycoo.forum.core.model.ForumPageView
import net.ycoo.forum.core.model.ForumSort
import net.ycoo.forum.core.model.ForumType
import net.ycoo.forum.core.model.Page
import net.ycoo.forum.core.model.hasMorePages
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.dto.CategoryDto
import net.ycoo.forum.data.remote.dto.ForumDto
import net.ycoo.forum.data.remote.dto.GroupPermDto
import net.ycoo.forum.data.remote.dto.ThreadItemDto
import net.ycoo.forum.data.remote.dto.ThreadTypesDto
import net.ycoo.forum.data.remote.mapper.ForumMapper
import net.ycoo.forum.domain.content.BlockPolicy
import net.ycoo.forum.domain.content.ForumRepository
import net.ycoo.forum.domain.identity.SessionGate

/** [ForumRepository] 的 Discuz 实现。组合：DiscuzClient（协议）+ ForumMapper（翻译）+ BlockPolicy（规则）。 */
class ForumRepositoryImpl(
    private val client: DiscuzClient,
    private val blockPolicy: BlockPolicy,
    private val session: SessionGate,
) : ForumRepository {

    private val mapper = ForumMapper(client::abs)

    override suspend fun index(): ForumIndexView {
        val env = client.mobile("forumindex")
        val forums = env.list<ForumDto>("forumlist").associateBy { it.fid }
        val categories = env.list<CategoryDto>("catlist").map { c ->
            CategoryView(
                fid = Fid(c.fid),
                name = c.name,
                forums = c.forums.mapNotNull { fid -> forums[fid]?.let(mapper::forum) },
            )
        }
        return ForumIndexView(categories)
    }

    override suspend fun page(fid: String, page: Int, sort: ForumSort, typeId: String?): ForumPageView {
        val params = LinkedHashMap<String, String>()
        params["fid"] = fid
        params["page"] = page.toString()
        params["tpp"] = "20"
        params.putAll(sort.toParams())
        if (typeId != null) {
            params["filter"] = "typeid"
            params["typeid"] = typeId
        }

        val env = client.mobile("forumdisplay", params)
        val forumDto = env.decode<ForumDto>("forum") ?: ForumDto(fid = fid)
        val curPage = env.str("page")?.toIntOrNull() ?: page
        val perPage = env.str("tpp")?.toIntOrNull() ?: 20

        val rawThreads = env.list<ThreadItemDto>("forum_threadlist")
        val threads = rawThreads
            .filterNot { blockPolicy.blocks(it.subject) }
            .map { mapper.thread(it) }

        val total = forumDto.threads.toIntOrNull() ?: 0
        // 用过滤前的条数判断，否则整页被屏蔽词命中会误判「到底」
        val hasMore = hasMorePages(rawThreads.size, curPage, perPage, total)

        val types = env.decode<ThreadTypesDto>("threadtypes")?.types
            ?.map { (id, name) -> ForumType(id, name) }
            ?: emptyList()
        val canPost = (env.decode<GroupPermDto>("group")?.allowpost ?: "1") != "0"

        return ForumPageView(
            forum = mapper.forum(forumDto),
            threads = Page(threads, curPage, perPage, hasMore),
            subForums = env.list<ForumDto>("sublist").map(mapper::forum),
            types = types,
            canPost = canPost,
        )
    }

    override suspend fun favorite(fid: String) {
        val fh = session.ensureFormHash()
        client.mobile(
            module = "favforum",
            params = mapOf("id" to fid, "favoritesubmit" to "yes", "formhash" to fh),
            post = mapOf("formhash" to fh),
            okMessages = setOf("favorite_do_success"),
        )
    }
}

/** 领域排序 → Discuz 查询参数（transport 细节，不泄漏到 domain/UI）。 */
private fun ForumSort.toParams(): Map<String, String> = when (this) {
    ForumSort.Default -> emptyMap()
    ForumSort.Newest -> mapOf("filter" to "author", "orderby" to "dateline")
    ForumSort.MostReplies -> mapOf("filter" to "reply", "orderby" to "replies")
    ForumSort.MostViews -> mapOf("orderby" to "views")
    ForumSort.Digest -> mapOf("filter" to "digest", "digest" to "1")
}
