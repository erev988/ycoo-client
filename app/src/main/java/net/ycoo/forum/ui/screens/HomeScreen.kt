@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import net.ycoo.forum.core.model.GuideThreadView
import net.ycoo.forum.core.model.RankItemView
import net.ycoo.forum.data.Mirrors
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.core.model.FeedSource
import net.ycoo.forum.domain.discovery.DiscoveryRepository
import net.ycoo.forum.domain.discovery.FeedPreference
import net.ycoo.forum.ui.Avatar
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.ListFooter
import net.ycoo.forum.ui.Load
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.OnNearEnd
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.ThreadCard
import net.ycoo.forum.ui.ThreadImageRow
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.SectionHeader
import net.ycoo.forum.ui.countText
import net.ycoo.forum.ui.decodeHtmlEntities
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.paged
import net.ycoo.forum.ui.relTime
import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.components.SkeletonGuideList
import net.ycoo.forum.ui.components.SkeletonRankCard
import androidx.compose.runtime.collectAsState
import net.ycoo.forum.data.Api
import net.ycoo.forum.ui.HomeScrollBus
import androidx.compose.runtime.LaunchedEffect

class HomeVm(
    private val repo: DiscoveryRepository,
    private val feedPref: FeedPreference,
) : ViewModel() {
    var hot by mutableStateOf<Load<List<RankItemView>>>(Load.Loading); private set

    /** 已选的版块；为空表示全站新帖。 */
    var sources by mutableStateOf(feedPref.selected.value); private set

    val latest = paged<GuideThreadView>({ it.tid.value }) { pageNo ->
        val sel = sources
        val page = if (sel.isEmpty()) {
            repo.guide(pageNo).let { p -> p.copy(items = p.items.filter { it.forum != "灌水区" }) }
        } else {
            repo.forumFeed(sel, pageNo)
        }
        // hasMore 由 data 层按过滤前条数给出，不在这里用 isNotEmpty 推断
        page.items to page.hasMore
    }

    init {
        loadHot()
        latest.refresh()
        // 信息源变更（在「首页信息源」保存后）自动重载，无需页面间传结果
        viewModelScope.launch {
            feedPref.selected.drop(1).collect { now ->
                if (now.map { it.fid } == sources.map { it.fid }) return@collect
                sources = now
                latest.refresh()
            }
        }
    }

    fun refreshAll() { loadHot(); latest.refresh() }

    /** 副标题：当前信息源说明。 */
    fun sourceLabel(): String = when {
        sources.isEmpty() -> "全站新帖"
        sources.size == 1 -> sources.first().name
        sources.size <= 3 -> sources.joinToString(" · ") { it.name }
        else -> "${sources.first().name} 等 ${sources.size} 个版块"
    }

    fun loadHot() {
        hot = Load.Loading
        viewModelScope.launch { hot = runCatching { repo.hotRanking() }.fold({ Load.Ok(it) }, { Load.Err(it.friendly()) }) }
    }
}

@Composable
fun HomeScreen(
    nav: NavController,
    vm: HomeVm = viewModel { HomeVm(AppContainer.discoveryRepository, AppContainer.feedPreference) },
) {
    val extra = LocalYcooExtra.current
    val p = vm.latest
    val state = rememberLazyListState()
    state.OnNearEnd { p.loadMore() }
    var showLines by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 双击底部「首页」→ 列表回到顶部
    val scrollReq by HomeScrollBus.requests.collectAsState()
    // 记录已处理过的请求：切回首页时不因历史请求而误回顶
    var handledReq by remember { androidx.compose.runtime.mutableIntStateOf(scrollReq) }
    LaunchedEffect(scrollReq) {
        if (scrollReq != handledReq) {
            handledReq = scrollReq
            state.animateScrollToItem(0)
        }
    }

    // 顶栏固定，不随列表滚动
    Column(Modifier.fillMaxSize().background(extra.background).statusBarsPadding()) {
    HeroHeader(nav, onLines = { showLines = true })
    PullToRefreshBox(
        isRefreshing = p.refreshing,
        onRefresh = { vm.refreshAll() },
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {

        // 排行榜：竖排列表，最多 10 条，只取标题
        val hotState = vm.hot
        if (hotState is Load.Loading) {
            item(key = "rank_title") {
                SectionHeader("七日排行榜", modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp))
            }
            item(key = "rank_skel") { SkeletonRankCard(6) }
        }
        if (hotState is Load.Ok) {
            val top = hotState.data.take(10)
            if (top.isNotEmpty()) {
                item(key = "rank_title") {
                    SectionHeader("七日排行榜", modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp))
                }
                item(key = "rank_list") {
                    AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                        top.forEachIndexed { i, item ->
                            RankRow(rank = i + 1, title = decodeHtmlEntities(item.title), extra = item.extra) { nav.navigate(Routes.thread(item.tid.value)) }
                            if (i < top.lastIndex) androidx.compose.material3.HorizontalDivider(color = extra.hairline)
                        }
                    }
                }
            }
        }

        item(key = "latest_title") {
            SectionHeader(
                "最新",
                subtitle = vm.sourceLabel(),
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 6.dp),
                trailing = {
                    TextButton(onClick = { nav.navigate("feed") }) { Text("来源") }
                },
            )
        }

        when {
            !p.loadedOnce && p.items.isEmpty() -> item { SkeletonGuideList(4) }
            p.firstError != null && p.items.isEmpty() -> item { ErrorBox(p.firstError!!, onRetry = { p.refresh() }, modifier = Modifier.fillMaxWidth().height(220.dp)) }
            else -> {
                if (p.items.isEmpty()) item { EmptyBox("暂无帖子") }
                items(p.items, key = { it.tid.value }) { g ->
                    GuideCard(g) { nav.navigate(Routes.thread(g.tid.value)) }
                }
                item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
            }
        }
    }
    }
    }

    if (showLines) {
        LineSwitcherSheet(
            onDismiss = { showLines = false },
            onSwitched = { line ->
                showLines = false
                vm.refreshAll()
                scope.launch { runCatching { AppContainer.accountRepository.refreshSession() } }
            },
        )
    }
}

@Composable
private fun GuideCard(g: GuideThreadView, onClick: () -> Unit) {
    val extra = LocalYcooExtra.current
    AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), onClick = onClick) {
        // 作者行：头像 + 昵称 + 版块 + 时间（与板块卡片一致）
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(g.authorId.value, 24.dp, g.author)
            Spacer(Modifier.width(8.dp))
            Text(
                g.author.ifBlank { "匿名" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (g.forum.isNotBlank()) {
                Text(g.forum, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                Spacer(Modifier.width(8.dp))
            }
            if (g.time.isNotBlank() || g.timeEpoch > 0) Text(relTime(g.timeEpoch, g.time), style = MaterialTheme.typography.labelSmall, color = extra.faint, maxLines = 1)
        }
        Spacer(Modifier.height(7.dp))
        Text(decodeHtmlEntities(g.title), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (g.summary.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(decodeHtmlEntities(g.summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (g.imageUrls.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            ThreadImageRow(g.imageUrls)
        }
        // 元数据：回复 / 浏览
        val meta = buildList {
            if ((g.replies.toIntOrNull() ?: 0) > 0) add("${countText(g.replies)} 回复")
            if ((g.views.toIntOrNull() ?: 0) > 0) add("${countText(g.views)} 浏览")
        }
        Spacer(Modifier.height(9.dp))
        Text(meta.joinToString(" · ").ifEmpty { "暂无回复" }, style = MaterialTheme.typography.labelSmall, color = extra.faint)
    }
}

@Composable
private fun RankRow(rank: Int, title: String, extra: String = "", onClick: () -> Unit) {
    val extra2 = LocalYcooExtra.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(6.dp))
                .background(if (rank <= 3) MaterialTheme.colorScheme.primary else extra2.sunken),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$rank",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (rank <= 3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (extra.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(extra, style = MaterialTheme.typography.labelSmall, color = extra2.faint, maxLines = 1)
        }
    }
}

@Composable
private fun HeroHeader(nav: NavController, onLines: () -> Unit) {
    val extra = LocalYcooExtra.current
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("源论坛", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("书源 · 资源 · 交流", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinePill(onClick = onLines)
        Spacer(Modifier.width(10.dp))
        RoundIconButton(Icons.Outlined.CalendarMonth, "签到") { nav.navigate("sign") }
        Spacer(Modifier.width(10.dp))
        RoundIconButton(Icons.Outlined.Search, "搜索") { nav.navigate(Routes.search()) }
    }
}

/** 右上角线路按钮：显示当前线路名，点击打开切换面板。 */
@Composable
private fun LinePill(onClick: () -> Unit) {
    val extra = LocalYcooExtra.current
    val base by Api.baseFlow.collectAsState()
    val cur = Mirrors.all.firstOrNull { it.url.trimEnd('/') == base.trimEnd('/') }?.name ?: "线路"
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(extra.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.SwapHoriz, "切换线路", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(5.dp))
        Text(cur, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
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
