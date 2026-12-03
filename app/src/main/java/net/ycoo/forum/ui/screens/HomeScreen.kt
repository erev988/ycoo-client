@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Forum
import net.ycoo.forum.data.HotItem
import net.ycoo.forum.data.Repo
import net.ycoo.forum.data.ThreadItem
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.ListFooter
import net.ycoo.forum.ui.Load
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.OnNearEnd
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.ThreadRow
import net.ycoo.forum.ui.decodeHtmlEntities
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.paged

class HomeVm : ViewModel() {
    var hot by mutableStateOf<Load<List<HotItem>>>(Load.Loading); private set
    var forums by mutableStateOf<Map<String, Forum>>(emptyMap()); private set

    val latest = paged<ThreadItem>({ it.tid }) { page ->
        if (forums.isEmpty()) {
            val idx = Repo.forumIndex()
            forums = idx.forums
        }
        val fids = forums.keys.toList()
        val list = Repo.newThreads(fids, (page - 1) * 20, 20)
        list to list.isNotEmpty()
    }

    init { loadHot(); latest.refresh() }

    fun loadHot() {
        hot = Load.Loading
        viewModelScope.launch { hot = runCatching { Repo.hotList() }.fold({ Load.Ok(it) }, { Load.Err(it.friendly()) }) }
    }
}

@Composable
fun HomeScreen(nav: NavController, vm: HomeVm = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("源论坛") },
                actions = { IconButton(onClick = { nav.navigate(Routes.search()) }) { Icon(Icons.Default.Search, "搜索") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("最新") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("热门") })
            }
            when (tab) {
                0 -> LatestList(nav, vm)
                else -> HotList(nav, vm)
            }
        }
    }
}

@Composable
private fun LatestList(nav: NavController, vm: HomeVm) {
    val p = vm.latest
    when {
        !p.loadedOnce && p.items.isEmpty() -> LoadingBox()
        p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() })
        else -> PullToRefreshBox(isRefreshing = p.refreshing, onRefresh = { p.refresh() }) {
            val state = rememberLazyListState()
            state.OnNearEnd { p.loadMore() }
            LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
                items(p.items, key = { it.tid }) { t ->
                    ThreadRow(t, forumName = vm.forums[t.fid]?.name) { nav.navigate(Routes.thread(t.tid)) }
                }
                item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
            }
        }
    }
}

@Composable
private fun HotList(nav: NavController, vm: HomeVm) {
    when (val h = vm.hot) {
        Load.Loading -> LoadingBox()
        is Load.Err -> ErrorBox(h.message, onRetry = { vm.loadHot() })
        is Load.Ok -> PullToRefreshBox(isRefreshing = false, onRefresh = { vm.loadHot() }) {
            if (h.data.isEmpty()) EmptyBox("暂无热门帖子") else
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(h.data, key = { _, it -> it.tid }) { i, item ->
                        Row(
                            Modifier.fillMaxWidth().clickable { nav.navigate(Routes.thread(item.tid)) }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${i + 1}", modifier = Modifier.width(32.dp), fontWeight = FontWeight.Bold,
                                color = if (i < 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(decodeHtmlEntities(item.title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                            if (item.extra.isNotEmpty()) Text(item.extra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
        }
    }
}
