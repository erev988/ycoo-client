@file:OptIn(ExperimentalMaterial3Api::class)
package net.ycoo.client.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import net.ycoo.client.data.Api
import net.ycoo.client.data.Repo
import net.ycoo.client.data.SearchHit
import net.ycoo.client.data.Session
import net.ycoo.client.data.Space

// ---------------- 搜索 ----------------

class SearchVm : ViewModel() {
    var query by mutableStateOf(""); private set
    var kind by mutableStateOf(""); private set
    var total by mutableStateOf<String?>(null); private set
    val result = paged<SearchHit>({ it.tid + "_" + it.pid }) { page ->
        val r = Repo.search(query, page, kind)
        if (page == 1) total = r.total
        r.hits to r.hits.isNotEmpty()
    }
    fun search(q: String, k: String = kind) {
        val t = q.trim(); if (t.isEmpty()) return
        query = t; kind = k; result.refresh()
    }
}

@Composable
fun SearchScreen(nav: NavController, initial: String, initialKind: String = "", vm: SearchVm = viewModel()) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initial.isNotBlank() && vm.query.isEmpty()) vm.search(initial, initialKind) else if (vm.query.isEmpty()) focus.requestFocus() }
    Scaffold(topBar = {
        TopAppBar(
            navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            title = {
                TextField(
                    value = text, onValueChange = { text = it }, singleLine = true,
                    placeholder = { Text("搜索帖子") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.search(text) }),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            },
            actions = { IconButton(onClick = { vm.search(text) }) { Icon(Icons.Default.Search, "搜索") } },
        )
    }) { pad ->
        Column(Modifier.padding(pad)) {
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (kl in listOf("" to "全文", "title" to "标题", "user" to "用户名")) {
                    val k = kl.first; val label = kl.second
                    FilterChip(selected = vm.kind == k, onClick = { vm.search(text, k) }, label = { Text(label) })
                }
            }
            val p = vm.result
            when {
                vm.query.isEmpty() -> EmptyBox("输入关键词搜索全站帖子")
                !p.loadedOnce || (p.loading && p.items.isEmpty()) -> LoadingBox()
                p.firstError != null -> ErrorBox(p.firstError!!, onRetry = { p.refresh() })
                p.items.isEmpty() -> EmptyBox("没有找到相关帖子")
                else -> {
                    val state = rememberLazyListState()
                    state.OnNearEnd { p.loadMore() }
                    LazyColumn(state = state) {
                        vm.total?.let { item { Text("约 $it 条结果", Modifier.padding(16.dp, 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        items(p.items, key = { it.tid + "_" + it.pid }) { h ->
                            Column(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.thread(h.tid, h.pid)) }.padding(16.dp, 12.dp)) {
                                Text(h.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (h.summary.isNotBlank()) Text(h.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(listOf(h.author, h.forum, h.date).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
                    }
                }
            }
        }
    }
}

// ---------------- 用户资料 ----------------

class UserVm : ViewModel() {
    var state by mutableStateOf<Load<Space>>(Load.Loading); private set
    private var uid: String? = null
    fun load(id: String) {
        uid = id; state = Load.Loading
        viewModelScope.launch { state = runCatching { Repo.profile(id) }.fold({ Load.Ok(it) }, { Load.Err(it.friendly()) }) }
    }
}

@Composable
fun UserScreen(nav: NavController, uid: String, vm: UserVm = viewModel(key = "user$uid")) {
    LaunchedEffect(uid) { vm.load(uid) }
    val session by Session.state.collectAsState()
    Scaffold(topBar = {
        TopAppBar(title = { Text("用户资料") }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } })
    }) { pad ->
        Box(Modifier.padding(pad)) {
            when (val s = vm.state) {
                Load.Loading -> LoadingBox()
                is Load.Err -> ErrorBox(s.message, onRetry = { vm.load(uid) })
                is Load.Ok -> ProfileBody(s.data, actions = {
                    if (session.loggedIn && session.uid != uid) {
                        OutlinedButton(onClick = { nav.navigate(Routes.pm(uid, s.data.username)) }) { Text("发私信") }
                    }
                    OutlinedButton(onClick = { nav.navigate(Routes.search(s.data.username, "user")) }) { Text("TA 的帖子") }
                })
            }
        }
    }
}

@Composable
fun ProfileBody(sp: Space, actions: @Composable RowScope.() -> Unit = {}) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(sp.uid, 80.dp)
                Spacer(Modifier.height(12.dp))
                Text(sp.username, style = MaterialTheme.typography.headlineSmall)
                Text(stripHtml(sp.group?.grouptitle.orEmpty()), color = MaterialTheme.colorScheme.primary)
                Text("UID ${sp.uid}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat("积分", sp.credits); Stat("星币", sp.extcredits4); Stat("经验", sp.extcredits2); Stat("贡献", sp.extcredits3)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
        }
        val rows = listOf(
            "主题数" to sp.threads, "帖子数" to sp.posts, "精华" to sp.digestposts,
            "关注 / 粉丝" to "${sp.following} / ${sp.follower}",
            "在线时间" to "${sp.oltime} 小时", "注册时间" to sp.regdate, "最后访问" to sp.lastvisit,
        )
        items(rows) { (k, v) ->
            if (v.isNotBlank()) ListItem(headlineContent = { Text(k) }, trailingContent = { Text(decodeEntities(v)) })
        }
        if (sp.bio.isNotBlank()) item { ListItem(headlineContent = { Text("简介") }, supportingContent = { Text(stripHtml(sp.bio)) }) }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.ifEmpty { "0" }, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------- 看图 ----------------

@Composable
fun ImageScreen(nav: NavController, url: String) {
    val ctx = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val t = rememberTransformableState { z, pan, _ ->
        scale = (scale * z).coerceIn(1f, 6f)
        offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = url, contentDescription = null,
            modifier = Modifier.fillMaxSize().transformable(t)
                .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
        )
        Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
            IconButton(onClick = { openExternal(ctx, url) }) { Icon(Icons.Default.OpenInBrowser, "在浏览器打开", tint = Color.White) }
            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Default.Close, "关闭", tint = Color.White) }
        }
    }
}

// ---------------- 网页（兜底） ----------------

/**
 * App 内网页：付费购买、注册、勋章等不做原生的页面。
 * 打开前把 OkHttp 的 Cookie 同步给 WebView；关闭时读回（在网页里登录/付费后状态能带回 App）。
 * 站内帖子、版块、用户链接拦截到原生页面。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(nav: NavController, url: String, title: String) {
    val ctx = LocalContext.current
    var pageTitle by remember { mutableStateOf(title) }
    var progress by remember { mutableIntStateOf(0) }
    var web by remember { mutableStateOf<WebView?>(null) }
    LaunchedEffect(Unit) { Api.cookies.syncAllToWebView() }
    DisposableEffect(Unit) { onDispose { Api.cookies.importFromWebView(); web?.destroy() } }
    BackHandler { if (web?.canGoBack() == true) web?.goBack() else nav.popBackStack() }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(pageTitle.ifBlank { "网页" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Default.Close, "关闭") } },
            actions = { IconButton(onClick = { openExternal(ctx, web?.url ?: url) }) { Icon(Icons.Default.OpenInBrowser, "浏览器打开") } },
        )
    }) { pad ->
        Column(Modifier.padding(pad)) {
            if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = Api.UA
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                        override fun onReceivedTitle(view: WebView, t: String?) { if (!t.isNullOrBlank()) pageTitle = t }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val u = request.url.toString()
                            val r = routeFor(u)
                            if (r != null && request.isForMainFrame && !u.contains("mod=misc")) { nav.navigate(r); return true }
                            if (request.url.scheme !in listOf("http", "https")) { openExternal(ctx, u); return true }
                            return false
                        }
                        override fun onPageStarted(view: WebView, u: String?, favicon: Bitmap?) { progress = 1 }
                        override fun onPageFinished(view: WebView, u: String?) { progress = 100; Api.cookies.importFromWebView() }
                    }
                    loadUrl(url)
                    web = this
                }
            })
        }
    }
}
