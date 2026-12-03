package net.ycoo.forum

import android.app.Application
import net.ycoo.forum.data.Api
import net.ycoo.forum.ui.theme.ThemeController

/**
 * 应用入口：初始化网络层（OkHttp + 持久化 Cookie）与主题偏好（配色/深色模式）。
 */
class YcooApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Api.init(this)
        ThemeController.init(this)
        ThemeController.attach(this)
    }
}
