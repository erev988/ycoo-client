package net.ycoo.forum.data.remote.discuz

import kotlinx.serialization.json.JsonObject

/**
 * 会话信号判定（纯函数，可单测）。
 *
 * Discuz 不同模块的返回结构差别很大：有的带完整公共字段（member_uid / formhash / …），
 * 有的只回一个 Message（`recommend`、`favthread`、`sendreply` 这类动作响应）。
 *
 * 早先的做法是「解析公共字段，解出来就覆盖会话」。因为 DTO 的字段全有默认值，
 * 解析对任何 JSON 都成功，缺字段时 uid 落到默认值 `"0"`——
 * 于是**点个赞就会把自己登出**，回到「我的」看到的是未登录界面。
 *
 * 现在只在这两种情况下动会话：
 * 1. 响应确实携带会话快照（`Variables` 里有 `member_uid`）→ 覆盖；
 * 2. 响应明确告知登录态失效（`messageval` 为 to_login 等）→ 重置。
 */
internal object SessionSignal {

    private val AUTH_FAILURES = setOf(
        "to_login",
        "login_before_enter_home",
        "login_invalid",
    )

    /** 该响应是否携带会话快照（以 `member_uid` 是否存在为准）。 */
    fun carriesSession(vars: JsonObject): Boolean = vars.containsKey("member_uid")

    /** 该 messageval 是否表示登录态已失效。 */
    fun isAuthFailure(messageVal: String?): Boolean {
        val key = messageVal?.substringBefore("//") ?: return false
        return key in AUTH_FAILURES
    }
}