@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.ui.text.font.FontWeight

import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.components.TagChip
import net.ycoo.forum.ui.components.AppCard
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Session
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.Avatar
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.HtmlContent
import net.ycoo.forum.ui.ListFooter
import net.ycoo.forum.ui.Load
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.OnNearEnd
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.core.model.FavoriteView
import net.ycoo.forum.core.model.MessageView
import net.ycoo.forum.core.model.NoteView
import net.ycoo.forum.core.model.PublicMessageView
import net.ycoo.forum.core.model.ThreadSummary
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.interaction.InteractionRepository
import net.ycoo.forum.domain.library.MyContentRepository
import net.ycoo.forum.ui.ThreadRow
import net.ycoo.forum.ui.decodeHtmlEntities
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.paged
import net.ycoo.forum.ui.relTime
import net.ycoo.forum.ui.components.SkeletonThreadList
import net.ycoo.forum.ui.components.YcooSnackbarHost

sealed interface MyRow {
    val key: String
    data class Thread(val t: ThreadSummary) : MyRow { override val key get() = "t" + t.tid.value }
    data class Fav(val f: FavoriteView) : MyRow { override val key get() = "f" + f.favId }
    data class Note(val n: NoteView) : MyRow { override val key get() = "n" + n.id }
    data class Pm(val p: MessageView) : MyRow { override val key get() = "p" + p.plid + "_" + p.pmid + "_" + p.toUid.value }
    data class Pub(val p: PublicMessageView) : MyRow { override val key get() = "u" + p.id }
}

class MyListVm(
    private val content: MyContentRepository,
    private val interaction: InteractionRepository,
) : ViewModel() {
    var kind = ""; private set
    var toast by mutableStateOf<String?>(null)
    val list = paged<MyRow>({ it.key }) { page ->
        val rows: List<MyRow> = when (kind) {
            "threads" -> content.myThreads(page, false).map { MyRow.Thread(it) }
            "replies" -> content.myThreads(page, true).map { MyRow.Thread(it) }
            "favthreads" -> content.myFavoriteThreads(page).map { MyRow.Fav(it) }
            "favforums" -> if (page == 1) content.myFavoriteForums().map { MyRow.Fav(it) } else emptyList()
            "notes" -> content.notifications(page).map { MyRow.Note(it) }
            "pms" -> content.messages(page).map { MyRow.Pm(it) }
            "public" -> if (page == 1) content.publicMessages().map { MyRow.Pub(it) } else emptyList()
            else -> emptyList()
        }
        rows to rows.isNotEmpty()
    }
    fun start(k: String) { if (kind == k) return; kind = k; list.refresh() }
    fun unfav(f: FavoriteView) = viewModelScope.launch {
        runCatching { interaction.unfavorite(f.favId) }
            .onSuccess { list.removeIf { it is MyRow.Fav && it.f.favId == f.favId }; toast = "已取消收藏" }
            .onFailure { toast = it.friendly() }
    }
}

val myTitles = mapOf(
    "threads" to "我的主题", "replies" to "我的回复", "favthreads" to "收藏的帖子", "favforums" to "收藏的版块",
    "notes" to "提醒", "pms" to "私信", "public" to "公共消息",
)

@Composable
fun MyListScreen(
    nav: NavController,
    kind: String,
    vm: MyListVm = viewModel(key = "my$kind") {
        MyListVm(AppContainer.myContentRepository, AppContainer.interactionRepository)
    },
) {
    LaunchedEffect(kind) { vm.start(kind) }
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
    Scaffold(snackbarHost = { YcooSnackbarHost(snack) }, topBar = { BackBar(nav, myTitles[kind] ?: "") }) { pad ->
        MyListBody(nav, vm, Modifier.padding(pad))
    }
}

@Composable
fun MyListBody(nav: NavController, vm: MyListVm, modifier: Modifier = Modifier) {
    val p = vm.list
    Box(modifier) {
        when {
            !p.loadedOnce -> SkeletonThreadList(4)
            p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() })
            else -> PullToRefreshBox(isRefreshing = p.refreshing, onRefresh = { p.refresh() }) {
                val state = rememberLazyListState()
                state.OnNearEnd { p.loadMore() }
                LazyColumn(state = state, modifier = Modifier.fillMaxSize().background(LocalYcooExtra.current.background), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)) {
                    if (p.items.isEmpty()) item { EmptyBox("这里还没有内容") }
                    items(p.items, key = { it.key }) { row ->
                        when (row) {
                            is MyRow.Thread -> ThreadRow(row.t) { nav.navigate(Routes.thread(row.t.tid.value)) }
                            is MyRow.Fav -> AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { FavRow(row.f, nav) { vm.unfav(row.f) } }
                            is MyRow.Note -> AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) { NoteRow(row.n, nav) }
                            is MyRow.Pm -> AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { PmRow(row.p, nav) }
                            is MyRow.Pub -> AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                                Text(stripHtml(row.p.message), style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(4.dp))
                                Text("${row.p.author} · ${relTime(row.p.dateText.toLongOrNull() ?: 0)}", style = MaterialTheme.typography.labelSmall, color = LocalYcooExtra.current.faint)
                            }
                        }
                    }
                    item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
                }
            }
        }
    }
}

@Composable
private fun FavRow(f: FavoriteView, nav: NavController, onUnfav: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val extra = LocalYcooExtra.current
    Row(
        Modifier.fillMaxWidth()
            .clickable { nav.navigate(if (f.targetType == "fid") Routes.forum(f.targetId) else Routes.thread(f.targetId)) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(decodeHtmlEntities(f.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(
                listOf(f.author, relTime(f.dateText.toLongOrNull() ?: 0)).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall, color = extra.faint,
            )
        }
        IconButton(onClick = { confirm = true }) { Icon(Icons.Default.StarOutline, "取消收藏", tint = MaterialTheme.colorScheme.primary) }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("取消收藏？") },
        text = { Text(decodeHtmlEntities(f.title)) },
        confirmButton = { TextButton(onClick = { confirm = false; onUnfav() }) { Text("取消收藏") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("保留") } },
    )
}

@Composable
private fun NoteRow(n: NoteView, nav: NavController) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (n.isNew) { TagChip("新"); Spacer(Modifier.width(6.dp)) }
            Text(relTime(n.dateText.toLongOrNull() ?: 0), style = MaterialTheme.typography.labelSmall, color = LocalYcooExtra.current.faint)
        }
        Spacer(Modifier.height(4.dp))
        HtmlContent(n.note, onImageClick = { nav.navigate(Routes.image(it)) }, compactImages = true)
    }
}

@Composable
private fun PmRow(p: MessageView, nav: NavController) {
    val other = p.toUid.value.ifEmpty { p.fromUid.value }
    val name = p.toUsername.ifEmpty { p.fromUsername }
    ListItem(
        leadingContent = { Avatar(other, 40.dp, name) },
        headlineContent = { Text(name + if (p.isNew) "  · 新" else "") },
        supportingContent = { Text(stripHtml(p.message), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = { Text(relTime(p.lastDateText.ifEmpty { p.dateText }.toLongOrNull() ?: 0), style = MaterialTheme.typography.labelSmall) },
        modifier = Modifier.clickable { nav.navigate(Routes.pm(other, name)) },
    )
}
