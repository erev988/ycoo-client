package net.ycoo.forum.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.Repo
import net.ycoo.forum.ui.BackBar

/**
 * 通用网页容器（加 mobile=2 出手机版）。
 * 用途：网页登录/注册兜底、付费帖购买、圈子、勋章等只能用网站原流程的页面。
 * 关闭时把 WebView 的 Cookie 读回 OkHttp 会话，并刷新登录态。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(nav: NavController, url: String, title: String) {
    var progress by remember { mutableStateOf(0) }
    var webRef by remember { mutableStateOf<WebView?>(null) }

    // 进入前把 OkHttp 的 Cookie 灌进 WebView，保证在网页里也是登录状态
    remember(url) { Api.cookies.syncAllToWebView() }

    BackHandler(enabled = webRef?.canGoBack() == true) { webRef?.goBack() }

    Scaffold(topBar = { BackBar(nav, title.ifBlank { "网页" }) }) { pad ->
        AndroidView(
            modifier = Modifier.padding(pad).fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, u: String?, favicon: Bitmap?) { progress = 10 }
                        override fun onPageFinished(view: WebView?, u: String?) { progress = 100 }
                    }
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) { progress = newProgress }
                    }
                    loadUrl(url)
                    webRef = this
                }
            },
        )
        if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.padding(pad).fillMaxSize())
    }

    DisposableEffect(Unit) {
        onDispose {
            // 关键：网页登录成功后 Cookie 在 WebView 里，读回 OkHttp
            Api.cookies.importFromWebView()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { Repo.refreshSession() }
            }
        }
    }
}
