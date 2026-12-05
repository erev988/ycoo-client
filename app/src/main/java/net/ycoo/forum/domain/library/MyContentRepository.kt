package net.ycoo.forum.domain.library

import net.ycoo.forum.core.model.FavoriteView
import net.ycoo.forum.core.model.MessageView
import net.ycoo.forum.core.model.NoteView
import net.ycoo.forum.core.model.PublicMessageView
import net.ycoo.forum.core.model.ThreadSummary

/**
 * 我的内容 + 私信（Library / Messaging）。都是 CRUD 型，不做聚合，只做端口隔离。
 */
interface MyContentRepository {
    /** @param replies true 表示「我的回复」，false 表示「我的主题」 */
    suspend fun myThreads(page: Int, replies: Boolean): List<ThreadSummary>

    suspend fun myFavoriteThreads(page: Int): List<FavoriteView>

    suspend fun myFavoriteForums(): List<FavoriteView>

    suspend fun notifications(page: Int): List<NoteView>

    suspend fun messages(page: Int): List<MessageView>

    /** 与某个用户的私信会话。 */
    suspend fun messageThread(uid: String): List<MessageView>

    suspend fun publicMessages(): List<PublicMessageView>

    suspend fun sendMessage(uid: String, text: String)
}