package net.ycoo.forum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.ui.AppRoot
import net.ycoo.forum.ui.theme.YcooTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 冷启动时用已保存的 Cookie 刷新会话快照：
        // 首屏走 HTML 抓取，不带公共字段，不主动刷新的话「我的」会误判为未登录。
        lifecycleScope.launch { runCatching { AppContainer.accountRepository.refreshSession() } }
        setContent {
            YcooTheme {
                AppRoot()
            }
        }
    }
}
