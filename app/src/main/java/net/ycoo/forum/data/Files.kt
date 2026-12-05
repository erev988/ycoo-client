package net.ycoo.forum.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import net.ycoo.forum.core.model.DownloadItem
import java.io.File

/** 附件下载、保存到「下载」目录、以及一键发送给「阅读」(Legado)。 */
object Files {

    private fun safeName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "attachment" }

    /** 下载到缓存目录，返回文件与建议文件名 */
    suspend fun downloadToCache(ctx: Context, url: String, name: String): File {
        val bytes = Api.getBytes(url)
        val dir = File(ctx.cacheDir, "import").apply { mkdirs() }
        val f = File(dir, safeName(name))
        f.writeBytes(bytes)
        return f
    }

    /** 把已有字节写到缓存目录（供导入用） */
    fun writeCache(ctx: Context, name: String, bytes: ByteArray): File {
        val dir = File(ctx.cacheDir, "import").apply { mkdirs() }
        val f = File(dir, safeName(name))
        f.writeBytes(bytes)
        return f
    }

    /** 保存到系统「下载/源论坛」目录，返回可读路径；失败返回 null */
    fun saveToDownloads(ctx: Context, name: String, bytes: ByteArray): String? {
        val fileName = safeName(name)
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeOf(fileName))
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/源论坛")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                "下载/源论坛/$fileName"
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "源论坛").apply { mkdirs() }
                val f = File(dir, fileName)
                f.writeBytes(bytes)
                f.absolutePath
            }
        }.getOrNull()
    }

    /**
     * 保存字节到系统「下载/源论坛」并返回可打开记录（名称 + content/file uri + 大小）。
     * @param mime 指定 MIME（图片传 image 类型，附件传 null 则按扩展名推断）。
     */
    fun saveBytes(ctx: Context, name: String, bytes: ByteArray, mime: String? = null, subDir: String = "源论坛"): DownloadItem? {
        val fileName = safeName(name)
        val m = mime ?: mimeOf(fileName)
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, m)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + subDir)
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                DownloadItem(fileName, uri.toString(), bytes.size.toLong(), System.currentTimeMillis(),
                    if (m.startsWith("image/")) "image" else "file")
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), subDir).apply { mkdirs() }
                val f = File(dir, fileName)
                f.writeBytes(bytes)
                DownloadItem(fileName, f.absolutePath, bytes.size.toLong(), System.currentTimeMillis(),
                    if (m.startsWith("image/")) "image" else "file")
            }
        }.getOrNull()
    }

    fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "json" -> "application/json"
        "txt" -> "text/plain"
        "zip" -> "application/zip"
        "epub" -> "application/epub+zip"
        else -> "application/octet-stream"
    }

    /** 用系统「打开方式/分享」把文件交给「阅读」(Legado)。返回是否成功拉起。 */
    fun openWithReader(ctx: Context, file: File, title: String = "导入到阅读"): Boolean {
        val uri = runCatching {
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        }.getOrNull() ?: runCatching { Uri.fromFile(file) }.getOrNull() ?: return false
        val mime = mimeOf(file.name)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(view); true }
            .recoverCatching { ctx.startActivity(chooser); true }
            .getOrDefault(false)
    }

    /** 直接尝试 Legado 的 URL scheme 一键导入（附件需公开可下载时有效） */
    fun importByScheme(ctx: Context, url: String, type: String = "bookSource"): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("legado://import/$type?src=${Uri.encode(url)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(intent); true }.getOrDefault(false)
    }
}
