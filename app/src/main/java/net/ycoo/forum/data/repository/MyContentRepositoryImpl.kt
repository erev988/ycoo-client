package net.ycoo.forum.data.repository

import net.ycoo.forum.core.model.FavoriteView
import net.ycoo.forum.core.model.MessageView
import net.ycoo.forum.core.model.NoteView
import net.ycoo.forum.core.model.PublicMessageView
import net.ycoo.forum.core.model.ThreadSummary
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.dto.FavDto
import net.ycoo.forum.data.remote.dto.NoteDto
import net.ycoo.forum.data.remote.dto.PmDto
import net.ycoo.forum.data.remote.dto.PublicPmDto
import net.ycoo.forum.data.remote.dto.ThreadItemDto
import net.ycoo.forum.data.remote.mapper.AccountMapper
import net.ycoo.forum.data.remote.mapper.ForumMapper
import net.ycoo.forum.domain.content.BlockPolicy
import net.ycoo.forum.domain.identity.SessionGate
import net.ycoo.forum.domain.library.MyContentRepository

class MyContentRepositoryImpl(
    private val client: DiscuzClient,
    private val session: SessionGate,
    private val blockPolicy: BlockPolicy,
) : MyContentRepository {

    private val account = AccountMapper()
    private val forum = ForumMapper(client::abs)

    override suspend fun myThreads(page: Int, replies: Boolean): List<ThreadSummary> {
        val params = mutableMapOf("page" to page.toString())
        if (replies) params["type"] = "reply"
        return client.mobile("mythread", params)
            .list<ThreadItemDto>("data")
            .filterNot { blockPolicy.blocks(it.subject) }
            .map(forum::thread)
    }

    override suspend fun myFavoriteThreads(page: Int): List<FavoriteView> =
        client.mobile("myfavthread", mapOf("page" to page.toString()))
            .list<FavDto>("list").map(account::favorite)

    override suspend fun myFavoriteForums(): List<FavoriteView> =
        client.mobile("myfavforum").list<FavDto>("list").map(account::favorite)

    override suspend fun notifications(page: Int): List<NoteView> =
        client.mobile("mynotelist", mapOf("page" to page.toString()))
            .list<NoteDto>("list").map(account::note)

    override suspend fun messages(page: Int): List<MessageView> =
        client.mobile("mypm", mapOf("page" to page.toString()))
            .list<PmDto>("list").map(account::message)

    override suspend fun messageThread(uid: String): List<MessageView> =
        client.mobile("mypm", mapOf("subop" to "view", "touid" to uid))
            .list<PmDto>("list").map(account::message)

    override suspend fun publicMessages(): List<PublicMessageView> =
        client.mobile("publicpm").list<PublicPmDto>("list").map(account::publicMessage)

    override suspend fun sendMessage(uid: String, text: String) {
        client.mobile(
            module = "sendpm",
            params = mapOf("pmsubmit" to "yes", "touid" to uid),
            post = mapOf("formhash" to session.ensureFormHash(), "message" to text),
            okMessages = setOf("pm_send_succeed"),
        )
    }
}