package net.ycoo.client.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SessionState(
    val uid: String = "0",
    val username: String = "",
    val avatar: String = "",
    val groupid: String = "7",
    val formhash: String = "",
    val newPm: Int = 0,
    val newPrompt: Int = 0,
) {
    val loggedIn get() = uid != "0" && uid.isNotEmpty()
}

/** 登录状态。任何一次移动接口返回都会刷新它（API.md §1.2：公共字段）。 */
object Session {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()
    val current get() = _state.value

    fun update(c: Common) {
        _state.value = SessionState(
            uid = c.member_uid.ifEmpty { "0" },
            username = c.member_username,
            avatar = c.member_avatar,
            groupid = c.groupid,
            formhash = c.formhash.ifEmpty { _state.value.formhash },
            newPm = c.notice?.newpm?.toIntSafe() ?: 0,
            newPrompt = c.notice?.newprompt?.toIntSafe() ?: 0,
        )
    }

    fun reset() { _state.value = SessionState() }
}
