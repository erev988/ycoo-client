package net.ycoo.forum.data.repository

import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.data.remote.action.InteractionActions
import net.ycoo.forum.domain.interaction.ActionResult
import net.ycoo.forum.domain.interaction.InteractionRepository

class InteractionRepositoryImpl(private val actions: InteractionActions) : InteractionRepository {
    override suspend fun like(tid: Tid): ActionResult = actions.like(tid)
    override suspend fun favorite(tid: Tid): ActionResult = actions.favorite(tid)
    override suspend fun unfavorite(favId: String) = actions.unfavorite(favId)
    override suspend fun follow(uid: Uid): ActionResult = actions.follow(uid)
    override suspend fun addFriend(uid: Uid): ActionResult = actions.addFriend(uid)
    override suspend fun block(uid: Uid): ActionResult = actions.block(uid)
}