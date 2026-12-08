package net.ycoo.forum.domain.identity

import net.ycoo.forum.core.model.LoginResult
import net.ycoo.forum.core.model.PermView
import net.ycoo.forum.core.model.ProfileView

/** 账号端口（Identity 上下文）。 */
interface AccountRepository {
    suspend fun login(username: String, password: String, questionId: String, answer: String): LoginResult

    suspend fun logout()

    /** 启动时刷新登录态与会话公共字段。 */
    suspend fun refreshSession()

    /** @param uid 为 null 表示当前登录用户 */
    suspend fun profile(uid: String?): ProfileView

    /** 当前用户组权限。 */
    suspend fun perm(): PermView

    /**
     * 是否已收听（关注）该用户。
     * 移动接口不返回该状态，只能解析资料页里的 `ac=follow&op=add|del` 链接。
     * 站点不支持关注时返回 null。
     */
    suspend fun isFollowing(uid: String): Boolean?
}