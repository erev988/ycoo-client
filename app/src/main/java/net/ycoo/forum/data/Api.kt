package net.ycoo.forum.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String, val code: String? = null) : IOException(message)

/** 网络入口。所有接口细节见 ycoo-api/API.md。 */
object Api {
    const val DEFAULT_BASE = "https://ycoo.net/"

    /** 当前站点域名。可在运行期切换镜像线路（同一后端，共享登录会话）。 */
    @Volatile
    var BASE = DEFAULT_BASE
        private set
    val MOBILE: String get() = BASE + "api/mobile/index.php?version=4&module="
    const val UA = "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Mobile Safari/537.36 YcooClient/0.1"

    lateinit var cookies: PersistentCookieJar
        private set
    lateinit var client: OkHttpClient
        private set
    private lateinit var appCtx: Context

    val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }

    fun init(context: Context) {
        if (::client.isInitialized) return
        appCtx = context.applicationContext
        // 恢复上次选择的线路
        runCatching {
            appCtx.getSharedPreferences("site", Context.MODE_PRIVATE).getString("base", null)?.let {
                if (it.startsWith("http")) BASE = it
            }
        }
        cookies = PersistentCookieJar(context.applicationContext)
        client = OkHttpClient.Builder()
            .cookieJar(cookies)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", UA).build())
            }
            .build()
    }

    private suspend fun exec(req: Request): String = withContext(Dispatchers.IO) {
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) throw ApiException("帖子不存在或已被删除", "404")
            if (!resp.isSuccessful) throw ApiException("网络错误（HTTP ${resp.code}）", resp.code.toString())
            resp.body?.string() ?: ""
        }
    }

    suspend fun getText(url: String): String = exec(Request.Builder().url(abs(url)).build())
    /** 带 Cookie 下载二进制（附件等） */
    suspend fun getBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(abs(url)).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw ApiException("下载失败（HTTP ${resp.code}）", resp.code.toString())
            resp.body?.bytes() ?: ByteArray(0)
        }
    }


    suspend fun postForm(url: String, form: Map<String, String>): String {
        val b = FormBody.Builder()
        form.forEach { (k, v) -> b.add(k, v) }
        return exec(Request.Builder().url(abs(url)).post(b.build()).build())
    }

    suspend fun postMultipart(url: String, fields: Map<String, String>, fileField: String, fileName: String, mime: String, bytes: ByteArray): String {
        val b = MultipartBody.Builder().setType(MultipartBody.FORM)
        fields.forEach { (k, v) -> b.addFormDataPart(k, v) }
        b.addFormDataPart(fileField, fileName, bytes.toRequestBody(mime.toMediaType()))
        return exec(Request.Builder().url(abs(url)).post(b.build()).build())
    }

    /** 切换线路域名并持久化。地址末尾统一补 /。 */
    fun switchBase(url: String) {
        val n = if (url.endsWith("/")) url else "$url/"
        BASE = n
        runCatching {
            appCtx.getSharedPreferences("site", Context.MODE_PRIVATE).edit().putString("base", n).apply()
        }
    }

    fun abs(url: String) = if (url.startsWith("http")) url else BASE + url.removePrefix("/").removePrefix("./")

    /**
     * 调移动接口，返回 Variables。
     * 处理三种情况（API.md §1.3）：返回不是 JSON（如帖子不存在时的 HTML）、带 Message 的错误、正常结果。
     * okMessages 里的 messageval 视为成功。
     */
    suspend fun mobile(
        module: String,
        params: Map<String, String> = emptyMap(),
        post: Map<String, String>? = null,
        okMessages: Set<String> = emptySet(),
    ): MobileResult {
        val query = buildString {
            append(MOBILE).append(module)
            params.forEach { (k, v) -> append('&').append(enc(k)).append('=').append(enc(v)) }
        }
        val text = if (post == null) getText(query) else postForm(query, post)
        val trimmed = text.trimStart()
        if (!trimmed.startsWith("{")) throw ApiException(if (trimmed.isEmpty()) "空响应" else "页面不存在或接口不可用", "nonjson")
        val root = json.parseToJsonElement(trimmed).jsonObject
        val vars = root["Variables"] as? JsonObject ?: JsonObject(emptyMap())
        val msg = root["Message"] as? JsonObject
        val mv = msg?.str("messageval")
        val common = runCatching { json.decodeFromJsonElement(Common.serializer(), vars) }.getOrNull()
        if (common != null) Session.update(common)
        if (mv != null && mv !in okMessages && !mv.endsWith("_succeed") && !mv.endsWith("_success")) {
            throw ApiException(Messages.text(mv), mv)
        }
        return MobileResult(vars, mv)
    }

    fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}

class MobileResult(val vars: JsonObject, val message: String?) {
    inline fun <reified T> decode(): T = Api.json.decodeFromJsonElement(kotlinx.serialization.serializer<T>(), vars)
    /** 列表逐个解析，单条坏数据不影响整页 */
    inline fun <reified T> list(key: String): List<T> {
        val el = vars[key]
        val items = when (el) {
            is kotlinx.serialization.json.JsonArray -> el
            is JsonObject -> el.values.toList()
            else -> return emptyList()
        }
        return items.mapNotNull { runCatching { Api.json.decodeFromJsonElement(kotlinx.serialization.serializer<T>(), it) }.getOrNull() }
    }
    inline fun <reified T> decode(key: String): T? {
        val el: JsonElement = vars[key] ?: return null
        return runCatching { Api.json.decodeFromJsonElement(kotlinx.serialization.serializer<T>(), el) }.getOrNull()
    }
}

/** messageval → 中文提示（API.md §1.4 中实测到的值） */
object Messages {
    private val map = mapOf(
        "login_before_enter_home" to "请先登录",
        "to_login" to "请先登录",
        "forum_nonexistence" to "版块不存在",
        "thread_nonexistence" to "帖子不存在或已被删除",
        "forum_group_noallowed" to "没有权限访问这个圈子",
        "parameters_error" to "参数错误",
        "login_invalid" to "用户名或密码错误",
        "favorite_cannot_favorite" to "无法收藏",
        "favorite_repeat" to "已经收藏过了",
        "thread_pay_error" to "购买失败",
        "no_privilege_sendpm" to "当前用户组没有发私信的权限",
        "recommend_duplicate" to "已经评价过了",
        "recommend_self_disallow" to "不能评价自己的帖子",
        "post_sm_isnull" to "内容不能为空",
        "post_subject_isnull" to "标题不能为空",
        "post_message_tooshort" to "内容太短",
        "post_flood_ctrl" to "发帖太快了，请稍后再试",
        "post_type_isnull" to "请选择主题分类",
    )
    fun text(mv: String): String {
        val k = mv.substringBefore("//")
        return map[k] ?: "操作失败（$k）"
    }
}
