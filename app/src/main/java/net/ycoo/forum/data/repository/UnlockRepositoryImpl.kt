package net.ycoo.forum.data.repository

import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.data.remote.action.PayAction
import net.ycoo.forum.domain.commerce.UnlockOutcome
import net.ycoo.forum.domain.commerce.UnlockRepository

class UnlockRepositoryImpl(private val payAction: PayAction) : UnlockRepository {
    override suspend fun purchase(tid: Tid): UnlockOutcome = payAction.buy(tid)
}