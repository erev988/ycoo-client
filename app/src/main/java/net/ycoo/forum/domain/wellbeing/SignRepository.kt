package net.ycoo.forum.domain.wellbeing

import net.ycoo.forum.core.model.RankUserView
import net.ycoo.forum.core.model.SignInfoView
import net.ycoo.forum.core.model.SignRankView

/** 签到与积分排行。 */
interface SignRepository {
    suspend fun info(): SignInfoView

    /** 执行签到，返回服务端提示文案。 */
    suspend fun sign(): String

    /** @param op today / month 等，服务端约定 */
    suspend fun rank(op: String): List<SignRankView>

    suspend fun creditRank(): List<RankUserView>
}