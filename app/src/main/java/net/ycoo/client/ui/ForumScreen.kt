@file:OptIn(ExperimentalMaterial3Api::class)
package net.ycoo.client.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.client.data.Api
import net.ycoo.client.data.Forum
import net.ycoo.client.data.GroupPerm
import net.ycoo.client.data.Repo
import net.ycoo.client.data.Session
import net.ycoo.client.data.ThreadItem
import net.ycoo.client.data.ThreadSort
import net.ycoo.client.data.ThreadTypes

class ForumVm : ViewModel() {
    var fid = ""; private set
    var forum by mutableStateOf<Forum?>(null); private set
    var subForums by mutableStateOf<List<Forum>>(emptyList()); private set
    var types by mutableStateOf<ThreadTypes?>(null); private set
    var perm by mutableStateOf<GroupPerm?>(null); private set
    var sort by mutableStateOf(ThreadSort.Default); private set
    var typeid by mutableStateOf<String?>(null); private set
    var toast by mutableStateOf<String?>(null)

    val list = paged<ThreadItem>({ it.tid }) { page ->
        val r = Repo.forumDisplay(fid, page, sort, typeid)
        if (page == 1) {
            forum = r.forum; subForums = r.subForums; perm = r.perm
            if (types == null) types = r.types
        }
        // 总页数按 forum.threads ÷ tpp 估算；越界时接口返回第 1 页，靠 Paged 去重兜底
        val total = r.forum.threads.toIntOrNull() ?: 0
        val more = r.threads.isNotEmpty() && page * r.perPage < total
        r.threads to more
    }

    fun start(id: String) {
        if (fid == id) return
        fid = id; list.refresh()
    }

    fun setFilter(s: ThreadSort, t: String?) {
        if (s == sort && t == typeid) return
        sort = s; typeid = t; list.refresh()
    }

    fun favorite() {
        viewModelScope.launch {
            toast = runCatching { Repo.favForum(fid) }.fold({ "已收藏版块" }, { it.friendly() })
        }
    }
}

@Composable
fun ForumScreen(nav: NavController, fid: String, vm: ForumVm = viewModel(key = "forum$fid")) {
    LaunchedEffect(fid) { vm.start(fid) }
    val session by Session.state.collectAsState()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.toast) { vm.toast?.let { snack.showSnackbar(it); vm.toast = null } }
    var menu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val p = vm.list
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(vm.forum?.name ?: "版块") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { nav.navigate(Routes.search()) }) { Icon(Icons.Default.Search, "搜索") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "更多") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (session.loggedIn) DropdownMenuItem(text = { Text("收藏版块") }, onClick = { menu = false; vm.favorite() })
                        DropdownMenuItem(text = { Text("用网页打开") }, onClick = {
                            menu = false; nav.navigate(Routes.web(Api.BASE + "forum.php?mod=forumdisplay&fid=$fid&mobile=2", vm.forum?.name ?: ""))
                        })
                        DropdownMenuItem(text = { Text("用浏览器打开") }, onClick = {
                            menu = false; openExternal(ctx, Api.BASE + "forum-$fid-1.html")
                        })
                    }
                },
            )
        },
        floatingActionButton = {
            // 发帖：登录且本版允许发帖（group.allowpost，API.md §2.5）
            if (session.loggedIn && vm.perm?.allowpost != "0") {
                FloatingActionButton(onClick = { nav.navigate(Routes.post(fid)) }) { Icon(Icons.Default.Edit, "发帖") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            FilterBar(vm)
            when {
                !p.loadedOnce && p.items.isEmpty() -> LoadingBox()
                p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, extra = {
                    TextButton(onClick = { nav.navigate(Routes.web(Api.BASE + "forum.php?mod=forumdisplay&fid=$fid&mobile=2")) }) { Text("用网页打开") }
                })
                else -> PullToRefreshBox(isRefreshing = p.refreshing, onRefresh = { p.refresh() }) {
                    val state = rememberLazyListState()
                    state.OnNearEnd { p.loadMore() }
                    LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
                        if (vm.subForums.isNotEmpty()) {
                            item { Text("子版块", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp)) }
                            items(vm.subForums, key = { "s" + it.fid }) { f -> ForumRow(f) { nav.navigate(Routes.forum(f.fid)) } }
                            item { HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant) }
                        }
                        if (p.items.isEmpty() && !p.loading) item { EmptyBox(if (session.loggedIn) "没有帖子" else "没有帖子，部分版块需要登录才能查看") }
                        items(p.items, key = { it.tid }) { t -> ThreadRow(t) { nav.navigate(Routes.thread(t.tid)) } }
                        item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterBar(vm: ForumVm) {
    val types = vm.types?.types.orEmpty()
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (s in ThreadSort.entries) FilterChip(
                selected = vm.sort == s && vm.typeid == null,
                onClick = { vm.setFilter(s, null) },
                label = { Text(s.label) },
            )
        }
        if (types.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((id, name) in types) FilterChip(
                selected = vm.typeid == id,
                onClick = { vm.setFilter(ThreadSort.Default, if (vm.typeid == id) null else id) },
                label = { Text(stripHtml(name)) },
            )
        }
    }
}
