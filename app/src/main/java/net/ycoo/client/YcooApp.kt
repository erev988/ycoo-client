package net.ycoo.client

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import net.ycoo.client.data.Api

class YcooApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        Api.init(this)
    }

    // 图片不防盗链（API.md §2.12 实测），共用同一个 OkHttp 即可
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { Api.client })) }
            .build()
}
