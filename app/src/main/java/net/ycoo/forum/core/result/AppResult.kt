package net.ycoo.forum.core.result

import net.ycoo.forum.core.error.AppError

/** 统一结果载体：成功带值，失败带类型化错误。 */
sealed interface AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>
    data class Err(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.fold(onOk: (T) -> R, onErr: (AppError) -> R): R = when (this) {
    is AppResult.Ok -> onOk(value)
    is AppResult.Err -> onErr(error)
}

fun <T> AppResult<T>.getOrThrow(): T = when (this) {
    is AppResult.Ok -> value
    is AppResult.Err -> throw error
}

/** 把一个可能抛 AppError 的挂起块包成 AppResult；非 AppError 的异常收敛为 Unknown。 */
suspend fun <T> appRun(block: suspend () -> T): AppResult<T> =
    try {
        AppResult.Ok(block())
    } catch (e: AppError) {
        AppResult.Err(e)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (t: Throwable) {
        AppResult.Err(AppError.Unknown(t.message ?: "出了点问题，请重试", t))
    }
