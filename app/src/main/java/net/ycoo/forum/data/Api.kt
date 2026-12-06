package net.ycoo.forum.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 网络底座：OkHttpClient、持久化 Cookie、当前线路（BASE）、URL 工具。
 *
 * 重构后这里**不再有接口语义**——JSON 接口、HTML 抓取、表单动作分别由
 * data/remote/{mobile,html,action} 负责。剩下的只有「怎么发一个请求」。
 */
object Api {
    const val DEFAULT_BASE = "https://ycoo.net/"

    /** 当前站点域名。运行期可切换镜像线路（同一后端，共享登录会话）。 */
    private val _base = MutableStateFlow(DEFAULT_BASE)

    /** 当前线路，UI 可观察：切换后线路名会自动刷新。 */
    val baseFlow: StateFlow<String> = _base

    var BASE: String
        get() = _base.value
        private set(value) { _base.value = value }

    const val UA = "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Mobile Safari/537.36 YcooClient/0.1"

    lateinit var cookies: PersistentCookieJar
        private set
    lateinit var client: OkHttpClient
        private set
    private lateinit var appCtx: Context

    fun init(context: Context) {
        if (::client.isInitialized) return
        appCtx = context.applicationContext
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

    /** 切换线路域名并持久化。地址末尾统一补 /。 */
    fun switchBase(url: String) {
        val n = if (url.endsWith("/")) url else "$url/"
        BASE = n
        runCatching {
            appCtx.getSharedPreferences("site", Context.MODE_PRIVATE).edit().putString("base", n).apply()
        }
    }

    /** 相对 URL 补成绝对 URL。 */
    fun abs(url: String): String =
        if (url.startsWith("http")) url
        else BASE.trimEnd('/') + "/" + url.trimStart('/').removePrefix("./")

    suspend fun getText(url: String): String = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(abs(url)).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            resp.body?.string() ?: ""
        }
    }

    /** 带 Cookie 取二进制（图片保存等）。 */
    suspend fun getBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(abs(url)).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            resp.body?.bytes() ?: ByteArray(0)
        }
    }

    /** 探测专用客户端：复用同一连接池/Cookie，仅缩短超时。 */
    val probeClient: OkHttpClient by lazy {
        client.newBuilder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }
}