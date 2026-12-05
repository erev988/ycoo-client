@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Api
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.openExternal
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.Icons

/**
 * 内置网页容器（自动加 mobile=2）。
 * 只在站点没有原生接口时才用它：网页登录、付费购买、充值等。
 * 关闭时把 WebView 的 Cookie 读回 OkHttp 并刷新登录态。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(nav: NavController, url: String, title: String) {
    var progress by remember { mutableIntStateOf(0) }
    var webRef by remember { mutableStateOf<WebView?>(null) }
    val ctx = LocalContext.current

    // 进入前把 OkHttp 的 Cookie 灌进 WebView，保证网页里也是登录态
    remember(url) { Api.cookies.syncAllToWebView() }

    BackHandler(enabled = webRef?.canGoBack() == true) { webRef?.goBack() }

    Scaffold(topBar = {
        BackBar(nav, title.ifBlank { "网页" }, actions = {
            IconButton(onClick = { openExternal(ctx, webRef?.url ?: url) }) {
                Icon(Icons.Default.OpenInBrowser, "在浏览器打开")
            }
        })
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        overScrollMode = View.OVER_SCROLL_NEVER
                        isVerticalScrollBarEnabled = true
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            loadsImagesAutomatically = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            mediaPlaybackRequiresUserGesture = false
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            textZoom = 100
                        }
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, u: String?, favicon: Bitmap?) { progress = 10 }
                            override fun onPageFinished(view: WebView?, u: String?) { progress = 100 }
                            override fun shouldOverrideUrlLoading(view: WebView?, u: String?): Boolean = false
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                // 只有变化 >= 5% 才刷新，避免每 1% 重组造成卡顿
                                if (newProgress >= 100 || newProgress - progress >= 5 || newProgress < progress) progress = newProgress
                            }
                        }
                        loadUrl(url)
                        webRef = this
                    }
                },
                update = { /* 复用同一个实例，不重建 */ },
            )
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            } else {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.surfaceVariant))
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            Api.cookies.importFromWebView()
            CoroutineScope(Dispatchers.IO).launch { runCatching { AppContainer.accountRepository.refreshSession() } }
            webRef?.let { wv ->
                runCatching {
                    (wv.parent as? android.view.ViewGroup)?.removeView(wv)
                    wv.stopLoading()
                    wv.destroy()
                }
            }
        }
    }
}
