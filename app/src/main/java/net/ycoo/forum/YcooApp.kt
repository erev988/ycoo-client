package net.ycoo.forum

import android.app.Application
import net.ycoo.forum.data.Api

/**
 * 应用入口：初始化网络层（OkHttp + 持久化 Cookie）。
 * Cookie 从本地读回后，已登录用户下次启动仍是登录态；Session 状态由任意接口返回刷新。
 */
class YcooApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Api.init(this)
    }
}
