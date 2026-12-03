@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.Forum
import net.ycoo.forum.data.GroupPerm
import net.ycoo.forum.data.Repo
import net.ycoo.forum.data.Session
import net.ycoo.forum.data.ThreadItem
import net.ycoo.forum.data.ThreadSort
import net.ycoo.forum.data.ThreadTypes
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.ListFooter
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.OnNearEnd
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.ThreadRow
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.openExternal
import net.ycoo.forum.ui.paged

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
        val total = r.forum.threads.toIntOrNull() ?: 0
        val more = r.threads.isNotEmpty() && page * r.perPage < total
        r.threads to more
    }

    fun start(id: String) { if (fid == id) return; fid = id; list.refresh() }
    fun setFilter(s: ThreadSort, t: String?) { if (s == sort && t == typeid) return; sort = s; typeid = t; list.refresh() }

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
            if (session.loggedIn && vm.perm?.allowpost != "0") {
                androidx.compose.material3.FloatingActionButton(onClick = { nav.navigate(Routes.post(fid)) }) {
                    Icon(Icons.Default.Edit, "发帖")
                }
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
                            items(vm.subForums, key = { "s" + it.fid }) { f -> ForumRow(f) { nav.navigate(Routes.forum(f.fid, f.name)) } }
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
        androidx.compose.foundation.layout.Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (s in ThreadSort.entries) FilterChip(
                selected = vm.sort == s && vm.typeid == null,
                onClick = { vm.setFilter(s, null) },
                label = { Text(s.label) },
            )
        }
        if (types.isNotEmpty()) androidx.compose.foundation.layout.Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for ((id, name) in types) FilterChip(
                selected = vm.typeid == id,
                onClick = { vm.setFilter(ThreadSort.Default, if (vm.typeid == id) null else id) },
                label = { Text(stripHtml(name)) },
            )
        }
    }
}
