package net.ycoo.forum.data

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

/**
 * 登录状态快照。任何一次接口响应携带的公共字段都会刷新它
 * （由 AppContainer 注入给 DiscuzClient 的 onCommon 回调驱动）。
 */
object Session {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()
    val current get() = _state.value

    fun update(
        uid: String,
        username: String,
        avatar: String,
        groupId: String,
        formHash: String,
        newPm: Int,
        newPrompt: Int,
    ) {
        _state.value = SessionState(
            uid = uid.ifEmpty { "0" },
            username = username,
            avatar = avatar,
            groupid = groupId,
            formhash = formHash.ifEmpty { _state.value.formhash },
            newPm = newPm,
            newPrompt = newPrompt,
        )
    }

    fun reset() { _state.value = SessionState() }
}