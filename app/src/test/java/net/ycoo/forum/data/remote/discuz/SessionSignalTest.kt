package net.ycoo.forum.data.remote.discuz

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 会话快照的回归测试。
 *
 * 背景（线上 bug）：动作类响应（recommend / favthread / sendreply…）只回一个 `Message`，
 * 没有 `Variables.member_uid`。早先无条件用解出的公共字段覆盖会话，
 * DTO 全默认值导致 uid 变成 `"0"` → **点个赞就把自己登出**，
 * 回到「我的」看到未登录界面，得再点一次登录。
 */
class SessionSignalTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    private fun vars(text: String): JsonObject = json.parseToJsonElement(text).jsonObject

    private fun client(onCommon: (Int) -> Unit = {}, onExpired: () -> Unit = {}): DiscuzClient {
        var snapshots = 0
        return DiscuzClient(
            http = OkHttpClient(),
            baseProvider = { "https://src.top" },
            onCommon = { snapshots++; onCommon(snapshots) },
            onSessionExpired = onExpired,
        )
    }

    @Test
    fun response_with_member_uid_updates_session() {
        val seen = ArrayList<Int>()
        client({ seen += it }).parseEnvelope(
            """{"Variables":{"member_uid":"7","member_username":"张三","formhash":"abc"},"Message":{}}"""
        )
        assertEquals(listOf(1), seen)
    }

    @Test
    fun action_response_without_member_uid_does_not_touch_session() {
        var called = 0
        client({ called++ }).parseEnvelope(
            """{"Message":{"messageval":"recommend_succeed","messagestr":"评价成功"}}"""
        )
        assertEquals("动作响应不得刷新会话（否则会被默认值 uid=0 登出）", 0, called)
    }

    @Test
    fun empty_variables_do_not_touch_session() {
        var called = 0
        client({ called++ }).parseEnvelope("""{"Variables":{},"Message":{}}""")
        assertEquals(0, called)
    }

    @Test
    fun auth_failure_message_expires_session() {
        var expired = 0
        val c = client(onExpired = { expired++ })
        // to_login 会先触发「会话失效」回调，随后仍然抛 Unauthenticated
        runCatching {
            c.parseEnvelope("""{"Variables":{},"Message":{"messageval":"to_login","messagestr":"请先登录"}}""")
        }
        assertEquals(1, expired)
    }

    @Test
    fun auth_failure_is_still_thrown_as_app_error() {
        val c = client()
        val e = runCatching {
            c.parseEnvelope("""{"Variables":{},"Message":{"messageval":"to_login"}}""")
        }.exceptionOrNull()
        assertTrue(e is net.ycoo.forum.core.error.AppError.Unauthenticated)
    }

    @Test
    fun signal_predicates() {
        assertTrue(SessionSignal.carriesSession(vars("""{"member_uid":"0"}""")))
        assertFalse(SessionSignal.carriesSession(vars("""{"something":"x"}""")))
        assertTrue(SessionSignal.isAuthFailure("to_login"))
        assertTrue(SessionSignal.isAuthFailure("login_before_enter_home//args"))
        assertFalse(SessionSignal.isAuthFailure("recommend_succeed"))
        assertFalse(SessionSignal.isAuthFailure(null))
    }
}