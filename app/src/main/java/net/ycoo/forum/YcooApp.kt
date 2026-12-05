package net.ycoo.forum

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.Blocklist
import net.ycoo.forum.data.DownloadStore
import net.ycoo.forum.data.History
import net.ycoo.forum.ui.Reactions
import net.ycoo.forum.ui.theme.ThemeController

/**
 * 应用入口：初始化网络层（OkHttp + 持久化 Cookie）、主题偏好、图片加载器。
 * 图片加载器启用 SVG 解码——站点无头像用户会重定向到 noavatar.svg。
 */
class YcooApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        Api.init(this)
        ThemeController.init(this)
        ThemeController.attach(this)
        Reactions.init(this)
        Blocklist.init(this)
        History.init(this)
        DownloadStore.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(SvgDecoder.Factory()) }
        .crossfade(true)
        .memoryCache { MemoryCache.Builder(this).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("image_cache")).build() }
        .build()
}
