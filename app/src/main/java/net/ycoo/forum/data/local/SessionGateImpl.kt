package net.ycoo.forum.data.local

import net.ycoo.forum.data.Session
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.domain.identity.SessionGate

/** 会话闸口：读 Session 快照；formhash 缺失时刷新一次。 */
class SessionGateImpl(private val client: DiscuzClient) : SessionGate {
    override val isLoggedIn: Boolean get() = Session.current.loggedIn

    override fun formHash(): String = Session.current.formhash

    override suspend fun ensureFormHash(): String {
        if (Session.current.formhash.isEmpty()) runCatching { client.mobile("forumindex") }
        return Session.current.formhash
    }
}