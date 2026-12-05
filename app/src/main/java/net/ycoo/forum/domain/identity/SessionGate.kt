package net.ycoo.forum.domain.identity

/**
 * 会话闸口：把「登录态 / formhash」这类跨上下文必需品收敛成一个窄接口，
 * 而不是让每个仓库都直接摸全局 Session 单例。
 */
interface SessionGate {
    val isLoggedIn: Boolean

    /** 当前 formhash（可能为空串）。 */
    fun formHash(): String

    /** 取 formhash；为空时刷新一次会话再取。 */
    suspend fun ensureFormHash(): String
}