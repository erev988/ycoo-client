package net.ycoo.forum.data.remote.github

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.ycoo.forum.core.error.AppError
import net.ycoo.forum.core.model.UpdateInfo
import net.ycoo.forum.domain.library.UpdateInstaller
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * 应用内更新：把 APK 下载到私有 cache/updates，再用 FileProvider 交给系统安装器。
 *
 * 注意：
 * - 需要清单里的 REQUEST_INSTALL_PACKAGES；Android 8+ 还要求用户允许「安装未知应用」。
 * - 下载完成后先粗略校验是不是 zip/APK（前两个字节 PK），避免把错误页当 APK 安装。
 */
class ApkUpdateInstaller(
    private val context: Context,
    private val http: OkHttpClient,
) : UpdateInstaller {

    override suspend fun downloadAndInstall(info: UpdateInfo, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val url = info.apkUrl?.takeIf { it.isNotBlank() }
                ?: throw AppError.NotFound("该版本没有提供 APK，请到发布页下载")
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            // 清掉上一次的安装包，避免占空间
            dir.listFiles()?.forEach { runCatching { it.delete() } }
            val target = File(dir, "ycoo-forum-${info.version}.apk")

            val req = Request.Builder().url(url).header("User-Agent", "YcooClient").build()
            try {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw AppError.Network()
                    val body = resp.body ?: throw AppError.Protocol("更新下载失败")
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        target.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var read: Long = 0
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                out.write(buf, 0, n)
                                read += n
                                if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            } catch (e: AppError) {
                throw e
            } catch (e: java.net.SocketTimeoutException) {
                throw AppError.Timeout(e)
            } catch (e: java.net.UnknownHostException) {
                throw AppError.Network(e)
            } catch (e: Exception) {
                throw AppError.Network(e)
            }

            if (target.length() <= 0) throw AppError.Protocol("更新下载失败")
            val head = ByteArray(2)
            runCatching { target.inputStream().use { it.read(head) } }
            if (!(head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte())) {
                runCatching { target.delete() }
                throw AppError.Protocol("下载到的不是安装包，请稍后重试")
            }

            install(target)
        }

    private fun install(file: File) {
        val uri: Uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrElse { throw AppError.Unknown("安装包读取失败") }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            // 没开「安装未知应用」：先跳到本应用的授权页，用户回来再点一次下载即可
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            throw AppError.Unknown("请允许「安装未知应用」后重试")
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .getOrElse { throw AppError.Unknown("无法打开系统安装器") }
    }
}