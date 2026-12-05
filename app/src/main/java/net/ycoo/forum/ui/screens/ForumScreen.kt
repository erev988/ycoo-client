@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.components.SectionHeader
import net.ycoo.forum.ui.components.PillTabs
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import net.ycoo.forum.data.Session
import net.ycoo.forum.core.model.ForumSort
import net.ycoo.forum.core.model.ForumSummary
import net.ycoo.forum.core.model.ForumType
import net.ycoo.forum.core.model.ThreadSummary
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.content.ForumRepository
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
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.components.SkeletonThreadList
import net.ycoo.forum.ui.components.YcooSnackbarHost

class ForumVm(private val repo: ForumRepository) : ViewModel() {
    var fid = ""; private set
    var forum by mutableStateOf<ForumSummary?>(null); private set
    var subForums by mutableStateOf<List<ForumSummary>>(emptyList()); private set
    var types by mutableStateOf<List<ForumType>>(emptyList()); private set
    var canPost by mutableStateOf(false); private set
    var sort by mutableStateOf(ForumSort.Default); private set
    var typeid by mutableStateOf<String?>(null); private set
    var toast by mutableStateOf<String?>(null)

    val list = paged<ThreadSummary>({ it.tid.value }) { page ->
        val r = repo.page(fid, page, sort, typeid)
        if (page == 1) {
            forum = r.forum; subForums = r.subForums; canPost = r.canPost
            if (types.isEmpty()) types = r.types
        }
        r.threads.items to r.threads.hasMore
    }

    fun start(id: String) { if (fid == id) return; fid = id; list.refresh() }
    fun setFilter(s: ForumSort, t: String?) { if (s == sort && t == typeid) return; sort = s; typeid = t; list.refresh() }

    fun favorite() {
        viewModelScope.launch {
            toast = runCatching { repo.favorite(fid) }.fold({ "已收藏版块" }, { it.friendly() })
        }
    }
}

@Composable
fun ForumScreen(
    nav: NavController,
    fid: String,
    vm: ForumVm = viewModel(key = "forum$fid") { ForumVm(AppContainer.forumRepository) },
) {
    LaunchedEffect(fid) { vm.start(fid) }
    val session by Session.state.collectAsState()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.toast) {
        // 展示结束后（或协程被取消时）再清空。
        // 不能先清空：Key 变成 null 会立刻取消本协程，提示就永远显示不出来。
        val msg = vm.toast ?: return@LaunchedEffect
        try {
            snack.showSnackbar(msg)
        } finally {
            // 期间若有新提示覆盖，不要误清掉新的那条
            if (vm.toast == msg) vm.toast = null
        }
    }
    var menu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val p = vm.list
    Scaffold(
        containerColor = LocalYcooExtra.current.background,
        snackbarHost = { YcooSnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(vm.forum?.name ?: "版块", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { nav.navigate(Routes.search()) }) { Icon(Icons.Default.Search, "搜索") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "更多") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (session.loggedIn) DropdownMenuItem(text = { Text("收藏版块") }, onClick = { menu = false; vm.favorite() })
                        DropdownMenuItem(text = { Text("用网页打开") }, onClick = {
                            menu = false; nav.navigate(Routes.web(AppContainer.siteLinks.forumWeb(fid), vm.forum?.name ?: ""))
                        })
                        DropdownMenuItem(text = { Text("用浏览器打开") }, onClick = {
                            menu = false; openExternal(ctx, AppContainer.siteLinks.forumExternal(fid))
                        })
                    }
                },
            )
        },
        floatingActionButton = {
            if (session.loggedIn && vm.canPost) {
                androidx.compose.material3.FloatingActionButton(
                    onClick = { nav.navigate(Routes.post(fid)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) { Icon(Icons.Default.Edit, "发帖") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).background(LocalYcooExtra.current.background)) {
            FilterBar(vm)
            when {
                !p.loadedOnce && p.items.isEmpty() -> SkeletonThreadList(5)
                p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, extra = {
                    TextButton(onClick = { nav.navigate(Routes.web(AppContainer.siteLinks.forumWeb(fid))) }) { Text("用网页打开") }
                })
                else -> PullToRefreshBox(isRefreshing = p.refreshing, onRefresh = { p.refresh() }) {
                    val state = rememberLazyListState()
                    state.OnNearEnd { p.loadMore() }
                    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                        if (vm.subForums.isNotEmpty()) {
                            item { SectionHeader("子版块", modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp)) }
                            items(vm.subForums, key = { "s" + it.fid.value }) { f -> ForumRow(f) { nav.navigate(Routes.forum(f.fid.value, f.name)) } }
                        }
                        if (p.items.isEmpty() && !p.loading) item { EmptyBox(if (session.loggedIn) "没有帖子" else "没有帖子，部分版块需要登录才能查看") }
                        items(p.items, key = { it.tid.value }) { t -> ThreadRow(t) { nav.navigate(Routes.thread(t.tid.value)) } }
                        item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterBar(vm: ForumVm) {
    val sorts = ForumSort.entries
    val sortLabels = sorts.map { it.label }
    val selectedSort = sorts.indexOfFirst { it == vm.sort && vm.typeid == null }
    val types = vm.types
    val typeLabels = listOf("全部") + types.map { stripHtml(it.name) }
    val selectedType = if (vm.typeid == null) 0 else types.indexOfFirst { it.id == vm.typeid } + 1
    Column(Modifier.padding(vertical = 6.dp)) {
        PillTabs(
            items = sortLabels,
            selectedIndex = if (selectedSort < 0) -1 else selectedSort,
            onSelect = { i -> vm.setFilter(sorts[i], null) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        if (types.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            PillTabs(
                items = typeLabels,
                selectedIndex = selectedType,
                onSelect = { i -> vm.setFilter(ForumSort.Default, if (i == 0) null else types[i - 1].id) },
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}
