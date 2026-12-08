package net.ycoo.forum.data.repository

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.LoginResult
import net.ycoo.forum.core.model.PermView
import net.ycoo.forum.core.model.ProfileView
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.dto.GroupPermDto
import net.ycoo.forum.data.remote.dto.SpaceDto
import net.ycoo.forum.data.remote.mapper.AccountMapper
import net.ycoo.forum.domain.identity.AccountRepository
import net.ycoo.forum.domain.identity.SessionGate

class AccountRepositoryImpl(
    private val client: DiscuzClient,
    private val session: SessionGate,
    /** 登出时的本地清理（清 Cookie、重置会话快照）。由装配层提供，保持副作用可见。 */
    private val onLoggedOut: () -> Unit,
    private val mapper: AccountMapper = AccountMapper(),
) : AccountRepository {

    override suspend fun login(username: String, password: String, questionId: String, answer: String): LoginResult {
        val form = mutableMapOf("username" to username, "password" to password)
        if (questionId != "0") {
            form["questionid"] = questionId
            form["answer"] = answer
        }
        val text = client.postForm(
            client.base + "api/mobile/index.php?version=4&module=login&loginsubmit=yes&loginfield=auto",
            form,
        )
        // 登录成功时服务端返回空/non-JSON，只能靠后续 profile 确认
        val t = text.trimStart()
        if (t.startsWith("{")) {
            val root = client.json.parseToJsonElement(t) as? JsonObject
            val mv = (root?.get("Message") as? JsonObject)?.get("messageval")?.let { (it as? JsonPrimitive)?.contentOrNull }
            if (mv != null && !mv.contains("succeed")) throw AppError.Unauthenticated("用户名或密码错误")
        }
        runCatching { client.mobile("profile") }
        if (!session.isLoggedIn) throw AppError.Unauthenticated("登录失败，请检查用户名、密码或安全提问")
        val p = runCatching { profile(null) }.getOrNull()
        return LoginResult(Uid(p?.uid?.value.orEmpty()), p?.username.orEmpty())
    }

    override suspend fun logout() {
        val fh = session.formHash()
        runCatching { client.getText("member.php?mod=logging&action=logout&formhash=$fh&mobile=2") }
        onLoggedOut()
    }

    override suspend fun refreshSession() {
        runCatching { client.mobile("forumindex") }
    }

    override suspend fun profile(uid: String?): ProfileView {
        val params = if (uid != null) mapOf("uid" to uid) else emptyMap()
        val env = client.mobile("profile", params)
        val dto = env.decode<SpaceDto>("space") ?: SpaceDto(uid = uid ?: "")
        return mapper.profile(dto)
    }

    override suspend fun isFollowing(uid: String): Boolean? {
        val html = client.getText("home.php?mod=space&uid=$uid&do=profile&mobile=2")
        val link = Regex("href=\"([^\"]*ac=follow[^\"]*)\"", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.replace("&amp;", "&") ?: return null
        // op=del 表示已经收听，点它是取消；op=add 表示还没收听
        return link.contains("op=del")
    }

    override suspend fun perm(): PermView {
        val env = client.mobile("forumindex")
        val dto = env.decode<GroupPermDto>("group") ?: GroupPermDto()
        return mapper.perm(dto)
    }
}