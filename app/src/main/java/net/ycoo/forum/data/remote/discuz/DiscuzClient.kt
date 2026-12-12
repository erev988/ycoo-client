package net.ycoo.forum.data.remote.discuz

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.data.remote.dto.CommonDto
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Discuz 站点协议适配入口（ACL 的外层）。
 *
 * 只负责：拼 URL、发请求、把 {Variables, Message} 信封拆出来、把 HTTP 失败和
 * messageval 翻译成 [AppError]。**不碰任何业务规则**，也不直接解析 DTO——
 * 那是 Api / Scraper / mapper 的事。
 *
 * 迁移期与旧 [net.ycoo.forum.data.Api] 共享同一个 OkHttpClient 与 Cookie，
 * 因此登录态在两条链路间是同一份，可安全并存（strangler）。
 *
 * @param onCommon 每次响应携带的会话公共字段，交给身份上下文统一消费。
 *                 之前这一步藏在 Api.mobile 内部的 Session.update 里，是不可见的副作用。
 */
class DiscuzClient(
    private val http: OkHttpClient,
    private val baseProvider: () -> String,
    private val onCommon: (CommonDto) -> Unit = {},
    /** 服务端明确告知登录态失效时调用（与上一条区分：那条是「刷新」，这条是「清空」）。 */
    private val onSessionExpired: () -> Unit = {},
) {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    val base: String get() = baseProvider()

    /** 相对 URL 补成绝对 URL。 */
    fun abs(url: String): String =
        if (url.startsWith("http")) url
        else base.trimEnd('/') + "/" + url.trimStart('/').removePrefix("./")

    private fun mobileEndpoint(module: String, params: Map<String, String>): String = buildString {
        append(base.trimEnd('/')).append("/api/mobile/index.php?version=4&module=").append(module)
        params.forEach { (k, v) -> append('&').append(enc(k)).append('=').append(enc(v)) }
    }

    suspend fun getText(url: String): String = raw(Request.Builder().url(abs(url)).build())

    /** 带 Cookie 取二进制（附件）。Discuz 对未授权/已删除的附件会返回 HTML 页，由调用方判定。 */
    suspend fun getBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        try {
            http.newCall(Request.Builder().url(abs(url)).build()).execute().use { resp ->
                when {
                    resp.code == 404 -> throw AppError.NotFound("附件不存在或已被删除")
                    resp.code == 403 -> throw AppError.Forbidden()
                    !resp.isSuccessful -> throw AppError.Protocol("下载失败（HTTP ${resp.code}）")
                    else -> resp.body?.bytes() ?: ByteArray(0)
                }
            }
        } catch (e: AppError) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw AppError.Timeout(e)
        } catch (e: UnknownHostException) {
            throw AppError.Network(e)
        } catch (e: IOException) {
            throw AppError.Network(e)
        }
    }

    suspend fun postForm(url: String, form: Map<String, String>): String {
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        return raw(Request.Builder().url(abs(url)).post(body).build())
    }

    /**
     * 带 Referer 的表单提交（网页表单路径）。
     *
     * 有些 Discuz 页面（回复、编辑）会校验来源页，缺 Referer 直接报
     * 「请求中含有非法字符」；这类请求必须像浏览器一样带上来源。
     * 重定向交给 OkHttp 默认策略（POST 302 转 GET，正好落到帖子页）。
     */
    suspend fun postForm(url: String, form: Map<String, String>, referer: String): String {
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        return raw(Request.Builder().url(abs(url)).header("Referer", abs(referer)).post(body).build())
    }

    /** multipart 上传（附件 / 图片）。 */
    suspend fun postMultipart(
        url: String,
        fields: Map<String, String>,
        fileField: String,
        fileName: String,
        mime: String,
        bytes: ByteArray,
    ): String {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM).apply {
            fields.forEach { (k, v) -> addFormDataPart(k, v) }
            addFormDataPart(
                fileField, fileName,
                bytes.toRequestBody(mime.toMediaType()),
            )
        }.build()
        return raw(Request.Builder().url(abs(url)).post(body).build())
    }

    /** 调移动 JSON 接口，返回信封；错误按 [AppError] 抛出。 */
    suspend fun mobile(
        module: String,
        params: Map<String, String> = emptyMap(),
        post: Map<String, String>? = null,
        okMessages: Set<String> = emptySet(),
    ): Envelope {
        val url = mobileEndpoint(module, params)
        val text = if (post == null) getText(url) else postForm(url, post)
        return parseEnvelope(text, okMessages)
    }

    /** 拆信封。internal 以便单测直接喂响应文本（不涉及网络）。 */
    internal fun parseEnvelope(text: String, okMessages: Set<String> = emptySet()): Envelope {
        val trimmed = text.trimStart()
        if (!trimmed.startsWith("{")) {
            throw AppError.Protocol(if (trimmed.isEmpty()) "空响应" else "页面不存在或接口不可用")
        }
        val root = try {
            json.parseToJsonElement(trimmed).jsonObject
        } catch (e: Exception) {
            throw AppError.Protocol("返回数据格式异常", e)
        }
        val vars = root["Variables"] as? JsonObject ?: JsonObject(emptyMap())
        val mv = (root["Message"] as? JsonObject)?.get("messageval")?.let { (it as? JsonPrimitive)?.contentOrNull }

        // 会话快照：只在响应真的带会话字段时覆盖，避免「动作响应把自己登出」。
        // 若响应明确说登录态失效，则重置。
        when {
            SessionSignal.carriesSession(vars) ->
                runCatching { json.decodeFromJsonElement(CommonDto.serializer(), vars) }.getOrNull()?.let(onCommon)
            SessionSignal.isAuthFailure(mv) -> onSessionExpired()
        }

        if (mv != null && mv !in okMessages && !mv.endsWith("_succeed") && !mv.endsWith("_success")) {
            throw ErrorMapper.fromMessage(mv)
        }
        return Envelope(json, vars, mv)
    }

    private suspend fun raw(req: Request): String = withContext(Dispatchers.IO) {
        try {
            http.newCall(req).execute().use { resp ->
                when {
                    resp.code == 404 -> throw AppError.NotFound("帖子不存在或已被删除")
                    resp.code == 403 -> throw AppError.Forbidden()
                    !resp.isSuccessful -> throw AppError.Protocol("网络错误（HTTP ${resp.code}）")
                    else -> resp.body?.string() ?: ""
                }
            }
        } catch (e: AppError) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw AppError.Timeout(e)
        } catch (e: UnknownHostException) {
            throw AppError.Network(e)
        } catch (e: IOException) {
            throw AppError.Network(e)
        }
    }

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}