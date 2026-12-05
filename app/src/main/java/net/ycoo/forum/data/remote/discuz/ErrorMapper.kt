package net.ycoo.forum.data.remote.discuz

import net.ycoo.forum.core.error.AppError

/** 把 Discuz 的 messageval 与底层异常翻译成 [AppError]。 */
object ErrorMapper {

    fun fromMessage(messageVal: String): AppError {
        val key = messageVal.substringBefore("//")
        return when (key) {
            "to_login", "login_before_enter_home" -> AppError.Unauthenticated()
            "login_invalid" -> AppError.Protocol("用户名或密码错误")
            "forum_group_noallowed", "group_noallowed", "no_privilege_sendpm", "no_privilege" -> AppError.Forbidden()
            "thread_nonexistence", "forum_nonexistence" -> AppError.NotFound()
            "thread_pay_error" -> AppError.PaymentRequired()
            "post_flood_ctrl" -> AppError.RateLimited()
            else -> AppError.Protocol(text(key))
        }
    }

    fun fromThrowable(t: Throwable): AppError = when (t) {
        is AppError -> t
        is java.net.UnknownHostException -> AppError.Network(t)
        is java.net.SocketTimeoutException -> AppError.Timeout(t)
        is javax.net.ssl.SSLException -> AppError.Network(t)
        else -> AppError.Unknown(t.message ?: "出了点问题，请重试", t)
    }

    private fun text(key: String): String = map[key] ?: "操作失败（$key）"

    private val map = mapOf(
        "parameters_error" to "参数错误",
        "post_sm_isnull" to "内容不能为空",
        "post_subject_isnull" to "标题不能为空",
        "post_message_tooshort" to "内容太短",
        "post_type_isnull" to "请选择主题分类",
        "favorite_repeat" to "已经收藏过了",
        "recommend_duplicate" to "已经评价过了",
    )
}
