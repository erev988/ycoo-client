@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.data.Api
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ycoo.forum.data.PageRow
import net.ycoo.forum.data.Repo
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.theme.LocalYcooExtra

/** 「我的-更多」里的原生页面：抓取站点对应页面条目，用 Compose 列表渲染（不打开 WebView） */
private val moreMeta = mapOf(
    "medal" to ("勋章中心" to "home.php?mod=medal&mobile=2"),
    "task" to ("任务中心" to "home.php?mod=task&mobile=2"),
    "magic" to ("道具中心" to "home.php?mod=magic&mobile=2"),
    "credit" to ("星币充值" to "home.php?mod=spacecp&ac=plugin&op=credit&id=boan_buycredit:buycredit&mobile=2"),
    "group" to ("兴趣圈" to "group.php?mod=index&mobile=2"),
    "cp" to ("个人设置" to "home.php?mod=spacecp&mobile=2"),
)

@Composable
fun MoreScreen(nav: NavController, kind: String) {
    val meta = moreMeta[kind] ?: ("更多" to "")
    val extra = LocalYcooExtra.current
    var rows by remember(kind) { mutableStateOf<List<PageRow>?>(null) }
    var error by remember(kind) { mutableStateOf<String?>(null) }
    var refreshing by remember(kind) { mutableStateOf(false) }
    var reloadKey by remember(kind) { mutableStateOf(0) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(kind, reloadKey) {
        if (!refreshing) rows = null; error = null
        runCatching { Repo.moreRows(kind) }
            .onSuccess { rows = it }
            .onFailure { error = it.friendly() }
        refreshing = false
    }

    Scaffold(containerColor = extra.background, snackbarHost = { SnackbarHost(snack) }, topBar = { BackBar(nav, meta.first) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(extra.background)) {
            if (kind == "credit") {
                Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Text("星币充值", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("充值套餐与支付在站点内完成（支持微信/支付宝等）。点击下方按钮打开充值页。", style = MaterialTheme.typography.bodyMedium, color = extra.faint)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { nav.navigate(Routes.web(Api.BASE + "home.php?mod=spacecp&ac=plugin&op=credit&id=boan_buycredit:buycredit&mobile=2", "星币充值")) }) {
                            Text("去充值")
                        }
                    }
                }
                return@Scaffold
            }
            when {
                error != null -> ErrorBox(error!!, onRetry = { error = null; rows = null })
                rows == null -> LoadingBox()
                rows!!.isEmpty() -> EmptyBox("暂无内容")
                else -> PullToRefreshBox(isRefreshing = refreshing, onRefresh = { refreshing = true; reloadKey++ }, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(rows!!, key = { it.title }) { r ->
                        val isThread = r.href.contains("thread-")
                        AppCard(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            onClick = if (isThread) ({ nav.navigate(Routes.thread(r.href.substringAfter("thread-").substringBefore("-"))) }) else null,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.Text(r.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (r.href.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Button(onClick = {
                                        scope.launch {
                                            val msg = when {
                                                r.href.startsWith("groupjoin:") -> Repo.joinGroup(r.href.substringAfter("groupjoin:"))
                                                r.href.startsWith("magicbuy:") -> Repo.buyMagic(r.href.substringAfter("magicbuy:"))
                                                else -> Repo.runAction(r.href)
                                            }
                                            snack.showSnackbar(msg)
                                            reloadKey++
                                        }
                                    }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                        Text(if (r.href.startsWith("groupjoin:")) "加入" else if (kind == "task") "领取" else "购买", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            if (r.desc.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(r.desc, style = MaterialTheme.typography.labelSmall, color = extra.faint)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
                }
            }
        }
    }
}