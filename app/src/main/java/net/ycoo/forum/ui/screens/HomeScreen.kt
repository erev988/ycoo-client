@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import net.ycoo.forum.ui.ThreadCard
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.SectionHeader
import net.ycoo.forum.ui.decodeHtmlEntities
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.paged
import net.ycoo.forum.ui.theme.LocalYcooExtra

class HomeVm : ViewModel() {
    var hot by mutableStateOf<Load<List<HotItem>>>(Load.Loading); private set
    var forums by mutableStateOf<Map<String, Forum>>(emptyMap()); private set

    val latest = paged<ThreadItem>({ it.tid }) { page ->
        if (forums.isEmpty()) {
            val idx = Repo.forumIndex()
            forums = idx.forums
        }
        val fids = forums.keys.filter { it != "140" }.toList() // 屏蔽灌水区(140)，不提供开关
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
    val extra = LocalYcooExtra.current
    val p = vm.latest
    val state = rememberLazyListState()
    state.OnNearEnd { p.loadMore() }

    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize().background(extra.background).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item(key = "hero") { HeroHeader(nav) }

        when (val h = vm.hot) {
            is Load.Ok -> if (h.data.isNotEmpty()) {
                item(key = "hot_title") {
                    SectionHeader("热门", subtitle = "全站正在看", modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp))
                }
                item(key = "hot_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(h.data.take(10), key = { _, it -> it.tid }) { i, item ->
                            HotCard(rank = i + 1, item = item) { nav.navigate(Routes.thread(item.tid)) }
                        }
                    }
                }
            }
            is Load.Err -> { /* 热门失败不阻塞首页 */ }
            Load.Loading -> {}
        }

        item(key = "latest_title") {
            SectionHeader("最新", subtitle = "全站新帖", modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 6.dp))
        }

        when {
            !p.loadedOnce && p.items.isEmpty() -> item { LoadingBox(Modifier.fillMaxWidth().height(200.dp)) }
            p.firstError != null && p.items.isEmpty() -> item { ErrorBox(p.firstError!!, onRetry = { p.refresh() }, modifier = Modifier.fillMaxWidth().height(220.dp)) }
            else -> {
                if (p.items.isEmpty()) item { EmptyBox("暂无帖子") }
                items(p.items, key = { it.tid }) { t ->
                    ThreadCard(t, forumName = vm.forums[t.fid]?.name) { nav.navigate(Routes.thread(t.tid)) }
                }
                item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
            }
        }
    }
}

@Composable
private fun HeroHeader(nav: NavController) {
    val extra = LocalYcooExtra.current
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 22.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("源论坛", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("书源 · 资源 · 交流", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RoundIconButton(Icons.Outlined.CalendarMonth, "签到") { nav.navigate("sign") }
        Spacer(Modifier.width(10.dp))
        RoundIconButton(Icons.Outlined.Search, "搜索") { nav.navigate(Routes.search()) }
    }
}

@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, cd: String, onClick: () -> Unit) {
    val extra = LocalYcooExtra.current
    Box(
        Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(50))
            .background(extra.card)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = cd, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp)) }
}

@Composable
private fun HotCard(rank: Int, item: HotItem, onClick: () -> Unit) {
    val extra = LocalYcooExtra.current
    AppCard(modifier = Modifier.width(200.dp).height(104.dp), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(7.dp))
                    .background(if (rank <= 3) MaterialTheme.colorScheme.primary else extra.sunken),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$rank",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (rank <= 3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.extra.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Whatshot, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                Text(item.extra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            decodeHtmlEntities(item.title),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
