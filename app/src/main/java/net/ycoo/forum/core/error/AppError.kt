package net.ycoo.forum.core.error

/**
 * 领域/数据层统一错误。
 *
 * 设计意图：数据层不再抛「中文 message + 不可判定 code」的裸异常，
 * 而是抛可被 UI 分支处理的类型化错误。文案仍在这里给出默认值，
 * 但调用方可以据类型决定行为（登录、充值、重试……），而不是靠字符串匹配。
 */
sealed class AppError(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** 用户可读文案（异常 message 一定非空，这里兜底）。 */
    val userMessage: String get() = message ?: "出了点问题，请重试"

    /** DNS 失败 / 连接被拒 / 断网 */
    class Network(cause: Throwable? = null) : AppError("网络不可用，请检查网络", cause)

    /** 连接或读取超时 */
    class Timeout(cause: Throwable? = null) : AppError("连接超时，请重试", cause)

    /** 未登录或登录态失效（messageval: to_login / login_before_enter_home） */
    class Unauthenticated(message: String = "请先登录") : AppError(message)

    /** 无权限（messageval: forum_group_noallowed 等） */
    class Forbidden(message: String = "没有权限执行该操作") : AppError(message)

    /** 资源不存在（404 / thread_nonexistence） */
    class NotFound(message: String = "内容不存在或已被删除") : AppError(message)

    /** 需要付费（付费主题未购买） */
    class PaymentRequired(val price: Int = 0, message: String = "该主题需要付费") : AppError(message)

    /** 触发风控/限流（messageval: post_flood_ctrl） */
    class RateLimited(message: String = "操作太频繁，请稍后再试") : AppError(message)

    /** 上游返回结构异常（非 JSON、字段突变、解析失败） */
    class Protocol(message: String, cause: Throwable? = null) : AppError(message, cause)

    /** 兜底 */
    class Unknown(message: String = "出了点问题，请重试", cause: Throwable? = null) : AppError(message, cause)
}
