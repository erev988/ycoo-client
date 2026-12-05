package net.ycoo.forum.data.remote.discuz

import net.ycoo.forum.core.error.AppError
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorMapperTest {

    @Test
    fun login_messages_become_unauthenticated() {
        assertTrue(ErrorMapper.fromMessage("to_login") is AppError.Unauthenticated)
        assertTrue(ErrorMapper.fromMessage("login_before_enter_home") is AppError.Unauthenticated)
    }

    @Test
    fun permission_notfound_payment_map_correctly() {
        assertTrue(ErrorMapper.fromMessage("forum_group_noallowed") is AppError.Forbidden)
        assertTrue(ErrorMapper.fromMessage("thread_nonexistence") is AppError.NotFound)
        assertTrue(ErrorMapper.fromMessage("thread_pay_error") is AppError.PaymentRequired)
        assertTrue(ErrorMapper.fromMessage("post_flood_ctrl") is AppError.RateLimited)
    }

    @Test
    fun unknown_message_becomes_protocol() {
        assertTrue(ErrorMapper.fromMessage("something_weird") is AppError.Protocol)
    }

    @Test
    fun io_exceptions_become_typed_network_errors() {
        assertTrue(ErrorMapper.fromThrowable(java.net.UnknownHostException()) is AppError.Network)
        assertTrue(ErrorMapper.fromThrowable(java.net.SocketTimeoutException()) is AppError.Timeout)
    }
}
