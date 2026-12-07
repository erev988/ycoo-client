package net.ycoo.forum.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 底部「首页」双击 → 请求列表回到顶部。 */
object HomeScrollBus {
    private val _requests = MutableStateFlow(0)
    val requests: StateFlow<Int> = _requests

    fun requestTop() { _requests.value += 1 }
}
