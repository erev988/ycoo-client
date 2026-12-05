package net.ycoo.forum.data.remote.github

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.UpdateInfo
import net.ycoo.forum.domain.library.UpdateChecker
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 读 GitHub Release 判断是否有新版本。
 *
 * 只能用公开仓库（无令牌）：这里固定用 erev988/ycoo-client。
 * GitHub 要求请求带 User-Agent，且未带 Accept 时返回的字段也一样，这里显式声明。
 */
class GitHubReleaseClient(
    private val http: OkHttpClient,
    private val repo: String = "erev988/ycoo-client",
) : UpdateChecker {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun latest(): UpdateInfo = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "YcooClient")
            .build()
        val body = try {
            http.newCall(req).execute().use { resp ->
                if (resp.code == 404) throw AppError.NotFound("仓库还没有发布版本")
                if (!resp.isSuccessful) throw AppError.Network()
                resp.body?.string().orEmpty()
            }
        } catch (e: AppError) {
            throw e
        } catch (e: java.net.UnknownHostException) {
            throw AppError.Network(e)
        } catch (e: java.net.SocketTimeoutException) {
            throw AppError.Timeout(e)
        } catch (e: Exception) {
            throw AppError.Network(e)
        }

        val root = runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw AppError.Protocol("检查更新失败", it) }

        val tag = root.str("tag_name").ifBlank { return@withContext throw AppError.Protocol("检查更新失败") }
        val version = tag.removePrefix("v").removePrefix("V")
        val assets = (root["assets"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val apk = assets.firstOrNull { it.str("name").endsWith(".apk", ignoreCase = true) }

        UpdateInfo(
            tag = tag,
            version = version,
            title = root.str("name").ifBlank { tag },
            notes = root.str("body"),
            pageUrl = root.str("html_url").ifBlank { "https://github.com/$repo/releases" },
            apkUrl = apk?.str("browser_download_url")?.takeIf { it.isNotBlank() },
        )
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
}
